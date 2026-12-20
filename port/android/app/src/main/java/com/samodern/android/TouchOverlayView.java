package com.samodern.android;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

public class TouchOverlayView extends View {
    private static final int MAX_CONTROLS = 16;
    private static final int STRIDE = 8; // kind, anchorRight, x, y, r, pressed, knobX, knobY

    private final float[] data = new float[MAX_CONTROLS * STRIDE];
    private final String[] labels = new String[MAX_CONTROLS];

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPressedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePressedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knobFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knobStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    private boolean librariesReady = false;

    public TouchOverlayView(Context context) {
        super(context);
        setWillNotDraw(false);
        setClickable(false);
        setFocusable(false);

        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(Color.argb(82, 12, 18, 26));

        fillPressedPaint.setStyle(Paint.Style.FILL);
        fillPressedPaint.setColor(Color.argb(135, 245, 158, 11));

        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setColor(Color.argb(165, 241, 245, 249));
        strokePaint.setStrokeWidth(3f);

        strokePressedPaint.setStyle(Paint.Style.STROKE);
        strokePressedPaint.setColor(Color.argb(245, 251, 191, 36));
        strokePressedPaint.setStrokeWidth(4.5f);

        tickPaint.setStyle(Paint.Style.STROKE);
        tickPaint.setColor(Color.argb(80, 241, 245, 249));
        tickPaint.setStrokeWidth(2f);
        tickPaint.setStrokeCap(Paint.Cap.ROUND);

        knobFillPaint.setStyle(Paint.Style.FILL);
        knobFillPaint.setColor(Color.argb(130, 241, 245, 249));

        knobStrokePaint.setStyle(Paint.Style.STROKE);
        knobStrokePaint.setColor(Color.argb(220, 255, 255, 255));
        knobStrokePaint.setStrokeWidth(3f);

        iconStrokePaint.setStyle(Paint.Style.STROKE);
        iconStrokePaint.setStrokeCap(Paint.Cap.ROUND);
        iconStrokePaint.setStrokeJoin(Paint.Join.ROUND);

        iconFillPaint.setStyle(Paint.Style.FILL);

        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
        textPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setLibrariesReady(boolean ready) {
        this.librariesReady = ready;
        postInvalidateOnAnimation();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        // Draw-only overlay: all touch events pass straight to SDLActivity / touch_android.cpp
        return false;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!librariesReady) {
            postInvalidateDelayed(250);
            return;
        }

        boolean inGameplay;
        boolean inCutscene;
        boolean inMap;
        try {
            inGameplay = nativeIsGameplay();
            inCutscene = nativeIsCutscene();
            inMap = nativeIsMapOpen();
        } catch (UnsatisfiedLinkError ignored) {
            postInvalidateDelayed(250);
            return;
        }

        int w = getWidth();
        int h = getHeight();

        if (inCutscene) {
            drawCutsceneSkipPill(canvas, w, h);
            postInvalidateOnAnimation();
            return;
        }

        if (inMap) {
            drawMapBackPill(canvas, w, h);
            drawMapZoomHint(canvas, w, h);
            postInvalidateOnAnimation();
            return;
        }

        if (inGameplay) {
            int count = nativeGetControls(data, labels);
            for (int i = 0; i < count; i++) {
                int b = i * STRIDE;
                int kind = (int) data[b + 0];
                boolean anchorRight = data[b + 1] > 0.5f;
                float x = data[b + 2];
                float y = data[b + 3];
                float r = data[b + 4];
                boolean pressed = data[b + 5] > 0.5f;
                float knobX = data[b + 6];
                float knobY = data[b + 7];

                float cx = anchorRight ? (w - x * h) : (x * h);
                float cy = h - y * h;
                float radius = r * h;

                if (kind == 0) {
                    drawStick(canvas, cx, cy, radius, pressed, knobX, knobY);
                } else {
                    drawButton(canvas, cx, cy, radius, pressed, labels[i]);
                }
            }
            postInvalidateOnAnimation();
        } else {
            postInvalidateDelayed(120);
        }
    }

    private void drawStick(Canvas canvas, float cx, float cy, float r, boolean pressed, float knobX, float knobY) {
        // Outer base
        canvas.drawCircle(cx, cy, r, fillPaint);
        canvas.drawCircle(cx, cy, r, pressed ? strokePressedPaint : strokePaint);

        // Inner guide ring + subtle cardinal ticks
        canvas.drawCircle(cx, cy, r * 0.52f, tickPaint);
        float tIn = r * 0.72f;
        float tOut = r * 0.88f;
        canvas.drawLine(cx, cy - tOut, cx, cy - tIn, tickPaint);
        canvas.drawLine(cx, cy + tIn, cx, cy + tOut, tickPaint);
        canvas.drawLine(cx - tOut, cy, cx - tIn, cy, tickPaint);
        canvas.drawLine(cx + tIn, cy, cx + tOut, cy, tickPaint);

        // Movable thumb knob
        float kx = cx + knobX * r * 0.62f;
        float ky = cy + knobY * r * 0.62f;
        float kr = r * 0.34f;
        canvas.drawCircle(kx, ky, kr, pressed ? fillPressedPaint : knobFillPaint);
        canvas.drawCircle(kx, ky, kr, pressed ? strokePressedPaint : knobStrokePaint);
        canvas.drawCircle(kx, ky, kr * 0.35f, tickPaint);
    }

    private void drawButton(Canvas canvas, float cx, float cy, float r, boolean pressed, String label) {
        canvas.drawCircle(cx, cy, r, pressed ? fillPressedPaint : fillPaint);
        canvas.drawCircle(cx, cy, r, pressed ? strokePressedPaint : strokePaint);

        int fg = pressed ? Color.argb(255, 17, 22, 30) : Color.argb(235, 241, 245, 249);
        iconStrokePaint.setColor(fg);
        iconFillPaint.setColor(fg);
        iconStrokePaint.setStrokeWidth(Math.max(3f, r * 0.095f));
        textPaint.setColor(fg);

        if (label == null) {
            return;
        }

        if ("FIRE".equals(label)) {
            // Crosshair reticle
            float ring = r * 0.38f;
            canvas.drawCircle(cx, cy, ring, iconStrokePaint);
            canvas.drawCircle(cx, cy, r * 0.09f, iconFillPaint);
            float inner = r * 0.24f;
            float outer = r * 0.56f;
            canvas.drawLine(cx, cy - outer, cx, cy - inner, iconStrokePaint);
            canvas.drawLine(cx, cy + inner, cx, cy + outer, iconStrokePaint);
            canvas.drawLine(cx - outer, cy, cx - inner, cy, iconStrokePaint);
            canvas.drawLine(cx + inner, cy, cx + outer, cy, iconStrokePaint);
        } else if ("JUMP".equals(label)) {
            // Upward jump arrow with ground bar
            path.reset();
            path.moveTo(cx - r * 0.30f, cy - r * 0.02f);
            path.lineTo(cx, cy - r * 0.36f);
            path.lineTo(cx + r * 0.30f, cy - r * 0.02f);
            canvas.drawPath(path, iconStrokePaint);
            canvas.drawLine(cx, cy - r * 0.34f, cx, cy + r * 0.24f, iconStrokePaint);
            canvas.drawLine(cx - r * 0.30f, cy + r * 0.36f, cx + r * 0.30f, cy + r * 0.36f, iconStrokePaint);
        } else if ("RUN".equals(label)) {
            // Double forward sprint chevrons
            float h = r * 0.28f;
            path.reset();
            path.moveTo(cx - r * 0.34f, cy - h);
            path.lineTo(cx - r * 0.06f, cy);
            path.lineTo(cx - r * 0.34f, cy + h);
            path.moveTo(cx + r * 0.02f, cy - h);
            path.lineTo(cx + r * 0.30f, cy);
            path.lineTo(cx + r * 0.02f, cy + h);
            canvas.drawPath(path, iconStrokePaint);
        } else if ("ENTER".equals(label)) {
            // Door frame + enter arrow
            rect.set(cx - r * 0.34f, cy - r * 0.36f, cx + r * 0.16f, cy + r * 0.36f);
            path.reset();
            path.moveTo(rect.left + r * 0.12f, rect.top);
            path.lineTo(rect.right, rect.top);
            path.lineTo(rect.right, rect.bottom);
            path.lineTo(rect.left + r * 0.12f, rect.bottom);
            canvas.drawPath(path, iconStrokePaint);
            // Arrow pointing right into door
            canvas.drawLine(cx - r * 0.42f, cy, cx + r * 0.02f, cy, iconStrokePaint);
            path.reset();
            path.moveTo(cx - r * 0.16f, cy - r * 0.18f);
            path.lineTo(cx + r * 0.04f, cy);
            path.lineTo(cx - r * 0.16f, cy + r * 0.18f);
            canvas.drawPath(path, iconStrokePaint);
        } else if ("MENU".equals(label)) {
            // Modern pause/menu bars
            float hw = r * 0.34f;
            float dy = r * 0.24f;
            canvas.drawLine(cx - hw, cy - dy, cx + hw, cy - dy, iconStrokePaint);
            canvas.drawLine(cx - hw, cy, cx + hw, cy, iconStrokePaint);
            canvas.drawLine(cx - hw, cy + dy, cx + hw, cy + dy, iconStrokePaint);
        } else if ("VIEW".equals(label)) {
            // Camera icon
            rect.set(cx - r * 0.38f, cy - r * 0.18f, cx + r * 0.38f, cy + r * 0.30f);
            canvas.drawRoundRect(rect, r * 0.10f, r * 0.10f, iconStrokePaint);
            path.reset();
            path.moveTo(cx - r * 0.18f, cy - r * 0.18f);
            path.lineTo(cx - r * 0.10f, cy - r * 0.32f);
            path.lineTo(cx + r * 0.10f, cy - r * 0.32f);
            path.lineTo(cx + r * 0.18f, cy - r * 0.18f);
            canvas.drawPath(path, iconStrokePaint);
            canvas.drawCircle(cx, cy + r * 0.06f, r * 0.15f, iconStrokePaint);
        } else if ("R1".equals(label)) {
            // Lock-on / handbrake icon: 4 corner focus brackets + center dot
            float o = r * 0.36f;
            float s = r * 0.16f;
            path.reset();
            // top-left
            path.moveTo(cx - o, cy - o + s); path.lineTo(cx - o, cy - o); path.lineTo(cx - o + s, cy - o);
            // top-right
            path.moveTo(cx + o - s, cy - o); path.lineTo(cx + o, cy - o); path.lineTo(cx + o, cy - o + s);
            // bottom-left
            path.moveTo(cx - o, cy + o - s); path.lineTo(cx - o, cy + o); path.lineTo(cx - o + s, cy + o);
            // bottom-right
            path.moveTo(cx + o - s, cy + o); path.lineTo(cx + o, cy + o); path.lineTo(cx + o, cy + o - s);
            canvas.drawPath(path, iconStrokePaint);
            canvas.drawCircle(cx, cy, r * 0.10f, iconFillPaint);
        } else if ("L1".equals(label)) {
            // Secondary action / horn / speaker icon
            path.reset();
            path.moveTo(cx - r * 0.34f, cy - r * 0.12f);
            path.lineTo(cx - r * 0.16f, cy - r * 0.12f);
            path.lineTo(cx + r * 0.08f, cy - r * 0.32f);
            path.lineTo(cx + r * 0.08f, cy + r * 0.32f);
            path.lineTo(cx - r * 0.16f, cy + r * 0.12f);
            path.lineTo(cx - r * 0.34f, cy + r * 0.12f);
            path.close();
            canvas.drawPath(path, iconStrokePaint);
            // Sound wave arcs
            rect.set(cx + r * 0.04f, cy - r * 0.20f, cx + r * 0.28f, cy + r * 0.20f);
            canvas.drawArc(rect, -55, 110, false, iconStrokePaint);
            rect.set(cx + r * 0.02f, cy - r * 0.34f, cx + r * 0.44f, cy + r * 0.34f);
            canvas.drawArc(rect, -50, 100, false, iconStrokePaint);
        } else if ("R2".equals(label)) {
            // Gas / accelerate pedal icon with upward chevron
            rect.set(cx - r * 0.28f, cy - r * 0.36f, cx + r * 0.28f, cy + r * 0.36f);
            canvas.drawRoundRect(rect, r * 0.10f, r * 0.10f, iconStrokePaint);
            path.reset();
            path.moveTo(cx - r * 0.14f, cy - r * 0.06f);
            path.lineTo(cx, cy - r * 0.22f);
            path.lineTo(cx + r * 0.14f, cy - r * 0.06f);
            canvas.drawPath(path, iconStrokePaint);
            canvas.drawLine(cx - r * 0.14f, cy + r * 0.10f, cx + r * 0.14f, cy + r * 0.10f, iconStrokePaint);
            canvas.drawLine(cx - r * 0.14f, cy + r * 0.22f, cx + r * 0.14f, cy + r * 0.22f, iconStrokePaint);
        } else if ("L2".equals(label)) {
            // Brake / reverse pedal icon with downward chevron
            rect.set(cx - r * 0.30f, cy - r * 0.26f, cx + r * 0.30f, cy + r * 0.30f);
            canvas.drawRoundRect(rect, r * 0.10f, r * 0.10f, iconStrokePaint);
            path.reset();
            path.moveTo(cx - r * 0.14f, cy - r * 0.02f);
            path.lineTo(cx, cy + r * 0.14f);
            path.lineTo(cx + r * 0.14f, cy - r * 0.02f);
            canvas.drawPath(path, iconStrokePaint);
            canvas.drawLine(cx - r * 0.16f, cy - r * 0.14f, cx + r * 0.16f, cy - r * 0.14f, iconStrokePaint);
        } else {
            textPaint.setTextSize(r * 0.50f);
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            float baseline = cy - (fm.ascent + fm.descent) * 0.5f;
            canvas.drawText(label, cx, baseline, textPaint);
        }
    }

    private void drawCutsceneSkipPill(Canvas canvas, int w, int h) {
        // Matches HitCutsceneSkip in touch_android.cpp
        float cx = w - 0.16f * h;
        float cy = h - 0.12f * h;
        float hw = 0.115f * h;
        float hh = 0.056f * h;
        float corner = hh;

        rect.set(cx - hw, cy - hh, cx + hw, cy + hh);
        fillPaint.setColor(Color.argb(175, 15, 23, 42));
        canvas.drawRoundRect(rect, corner, corner, fillPaint);

        strokePaint.setColor(Color.argb(230, 245, 158, 11));
        strokePaint.setStrokeWidth(Math.max(3f, h * 0.0045f));
        canvas.drawRoundRect(rect, corner, corner, strokePaint);

        // Text "SKIP"
        textPaint.setColor(Color.argb(245, 248, 250, 252));
        textPaint.setTextSize(hh * 0.72f);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float baseline = cy - (fm.ascent + fm.descent) * 0.5f;
        canvas.drawText("SKIP", cx - hw * 0.18f, baseline, textPaint);

        // Double-chevron ">>" icon
        iconStrokePaint.setColor(Color.argb(245, 251, 191, 36));
        iconStrokePaint.setStrokeWidth(Math.max(3f, hh * 0.12f));
        float ix = cx + hw * 0.36f;
        float s = hh * 0.28f;
        path.reset();
        path.moveTo(ix - s * 0.9f, cy - s);
        path.lineTo(ix - s * 0.1f, cy);
        path.lineTo(ix - s * 0.9f, cy + s);
        path.moveTo(ix + s * 0.1f, cy - s);
        path.lineTo(ix + s * 0.9f, cy);
        path.lineTo(ix + s * 0.1f, cy + s);
        canvas.drawPath(path, iconStrokePaint);
        restoreDefaultPaints();
    }

    private void drawMapBackPill(Canvas canvas, int w, int h) {
        // Matches HitMapBack in touch_android.cpp
        float cx = 0.15f * h;
        float cy = 0.095f * h;
        float hw = 0.12f * h;
        float hh = 0.052f * h;
        float corner = hh;

        rect.set(cx - hw, cy - hh, cx + hw, cy + hh);
        fillPaint.setColor(Color.argb(185, 15, 23, 42));
        canvas.drawRoundRect(rect, corner, corner, fillPaint);

        strokePaint.setColor(Color.argb(220, 241, 245, 249));
        strokePaint.setStrokeWidth(Math.max(2.5f, h * 0.004f));
        canvas.drawRoundRect(rect, corner, corner, strokePaint);

        // Left arrow icon
        iconStrokePaint.setColor(Color.argb(245, 251, 191, 36));
        iconStrokePaint.setStrokeWidth(Math.max(3f, hh * 0.12f));
        float ax = cx - hw * 0.56f;
        float s = hh * 0.30f;
        path.reset();
        path.moveTo(ax + s, cy);
        path.lineTo(ax - s * 0.7f, cy);
        path.moveTo(ax, cy - s);
        path.lineTo(ax - s * 0.8f, cy);
        path.lineTo(ax, cy + s);
        canvas.drawPath(path, iconStrokePaint);

        // Text "KEMBALI"
        textPaint.setColor(Color.argb(245, 248, 250, 252));
        textPaint.setTextSize(hh * 0.62f);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float baseline = cy - (fm.ascent + fm.descent) * 0.5f;
        canvas.drawText("KEMBALI", cx + hw * 0.16f, baseline, textPaint);
        restoreDefaultPaints();
    }

    private void drawMapZoomHint(Canvas canvas, int w, int h) {
        float cx = w * 0.5f;
        float cy = h - 0.055f * h;
        float hw = 0.21f * h;
        float hh = 0.032f * h;

        rect.set(cx - hw, cy - hh, cx + hw, cy + hh);
        fillPaint.setColor(Color.argb(130, 15, 23, 42));
        canvas.drawRoundRect(rect, hh, hh, fillPaint);

        textPaint.setColor(Color.argb(215, 226, 232, 240));
        textPaint.setTextSize(hh * 0.92f);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float baseline = cy - (fm.ascent + fm.descent) * 0.5f;
        canvas.drawText("Cubitan 2 jari untuk Zoom", cx, baseline, textPaint);
        restoreDefaultPaints();
    }

    private void restoreDefaultPaints() {
        fillPaint.setColor(Color.argb(82, 12, 18, 26));
        strokePaint.setColor(Color.argb(165, 241, 245, 249));
        strokePaint.setStrokeWidth(3f);
    }

    private static native boolean nativeIsGameplay();
    private static native boolean nativeIsCutscene();
    private static native boolean nativeIsMapOpen();
    private static native int nativeGetControls(float[] outFloats, String[] outLabels);
}
