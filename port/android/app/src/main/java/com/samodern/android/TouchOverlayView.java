package com.samodern.android;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import java.util.HashMap;
import java.util.Map;

public class TouchOverlayView extends View {
    private static final int MAX_CONTROLS = 16;
    private static final int STRIDE = 8;

    private final float[] data = new float[MAX_CONTROLS * STRIDE];
    private final String[] labels = new String[MAX_CONTROLS];
    private final Map<String, Bitmap> icons = new HashMap<>();

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPressedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePressedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint bitmapPressedPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint iconStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    private Bitmap stickRing;
    private Bitmap stickNub;
    private boolean librariesReady = false;
    private float stickVisualAlpha = 0.28f;

    public TouchOverlayView(Context context) {
        super(context);
        setWillNotDraw(false);
        setClickable(false);
        setFocusable(false);

        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(Color.argb(90, 10, 14, 22));

        fillPressedPaint.setStyle(Paint.Style.FILL);
        fillPressedPaint.setColor(Color.argb(145, 245, 158, 11));

        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setColor(Color.argb(145, 226, 232, 240));
        strokePaint.setStrokeWidth(2.6f);

        strokePressedPaint.setStyle(Paint.Style.STROKE);
        strokePressedPaint.setColor(Color.argb(245, 251, 191, 36));
        strokePressedPaint.setStrokeWidth(4.0f);

        glowPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setColor(Color.argb(90, 251, 191, 36));
        glowPaint.setStrokeWidth(8f);

        bitmapPaint.setAlpha(228);
        bitmapPressedPaint.setAlpha(255);
        bitmapPressedPaint.setColorFilter(
            new PorterDuffColorFilter(Color.argb(255, 254, 240, 138), PorterDuff.Mode.SRC_ATOP));

        iconStrokePaint.setStyle(Paint.Style.STROKE);
        iconStrokePaint.setStrokeCap(Paint.Cap.ROUND);
        iconStrokePaint.setStrokeJoin(Paint.Join.ROUND);

        iconFillPaint.setStyle(Paint.Style.FILL);

        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.CENTER);

        loadIcons(context);
    }

    private void loadIcons(Context context) {
        loadIcon(context, "FIRE", R.drawable.ctrl_fire);
        loadIcon(context, "RUN", R.drawable.ctrl_run);
        loadIcon(context, "ENTER", R.drawable.ctrl_enter);
        loadIcon(context, "VIEW", R.drawable.ctrl_cam);
        loadIcon(context, "R1", R.drawable.ctrl_lockon);
        loadIcon(context, "L1", R.drawable.ctrl_horn);
        loadIcon(context, "R2", R.drawable.ctrl_gas);
        loadIcon(context, "L2", R.drawable.ctrl_brake);
        loadIcon(context, "CROUCH", R.drawable.ctrl_crouch);
        loadIcon(context, "PUNCH", R.drawable.ctrl_punch);
        loadIcon(context, "NITRO", R.drawable.ctrl_nitro);
        loadIcon(context, "SWAP", R.drawable.ctrl_swapgun);
        loadIcon(context, "HANDBRAKE", R.drawable.ctrl_handbrake);
        loadIcon(context, "SWIM", R.drawable.ctrl_swim);
        loadIcon(context, "DIVE", R.drawable.ctrl_dive);
        loadIcon(context, "W_BRASSKNUCKLE", R.drawable.ctrl_w_brassknuckle);
        loadIcon(context, "W_GOLFCLUB", R.drawable.ctrl_w_golfclub);
        loadIcon(context, "W_NIGHTSTICK", R.drawable.ctrl_w_nightstick);
        loadIcon(context, "W_KNIFE", R.drawable.ctrl_w_knife);
        loadIcon(context, "W_BAT", R.drawable.ctrl_w_bat);
        loadIcon(context, "W_SHOVEL", R.drawable.ctrl_w_shovel);
        loadIcon(context, "W_POOLCUE", R.drawable.ctrl_w_poolcue);
        loadIcon(context, "W_KATANA", R.drawable.ctrl_w_katana);
        loadIcon(context, "W_CHAINSAW", R.drawable.ctrl_w_chainsaw);
        loadIcon(context, "W_DILDO1", R.drawable.ctrl_w_dildo1);
        loadIcon(context, "W_DILDO2", R.drawable.ctrl_w_dildo2);
        loadIcon(context, "W_FLOWERS", R.drawable.ctrl_w_flowers);
        loadIcon(context, "W_CANE", R.drawable.ctrl_w_cane);
        loadIcon(context, "W_THROW", R.drawable.ctrl_w_throw);
        loadIcon(context, "W_TEARGAS", R.drawable.ctrl_w_teargas);
        loadIcon(context, "W_ROCKETS", R.drawable.ctrl_w_rockets);
        loadIcon(context, "W_FLAMETHROWER", R.drawable.ctrl_w_flamethrower);
        loadIcon(context, "W_BOMB", R.drawable.ctrl_w_bomb);
        loadIcon(context, "W_DETONATOR", R.drawable.ctrl_w_detonator);
        loadIcon(context, "W_SPRAYCAN", R.drawable.ctrl_w_spraycan);
        loadIcon(context, "W_EXTINGUISHER", R.drawable.ctrl_w_extinguisher);
        loadIcon(context, "W_CAMERA", R.drawable.ctrl_w_camera);
        loadIcon(context, "W_GOGGLES", R.drawable.ctrl_w_goggles);
        loadIcon(context, "W_PARACHUTE", R.drawable.ctrl_w_parachute);
        stickRing = decodeSafe(context, R.drawable.ctrl_stick_ring);
        stickNub = decodeSafe(context, R.drawable.ctrl_stick_nub);
    }

    private void loadIcon(Context context, String key, int resId) {
        Bitmap bmp = decodeSafe(context, resId);
        if (bmp != null) {
            icons.put(key, bmp);
        }
    }

    private Bitmap decodeSafe(Context context, int resId) {
        try {
            return BitmapFactory.decodeResource(context.getResources(), resId);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public void setLibrariesReady(boolean ready) {
        this.librariesReady = ready;
        postInvalidateOnAnimation();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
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
        float targetAlpha = pressed ? 1.0f : 0.24f;
        stickVisualAlpha += (targetAlpha - stickVisualAlpha) * (pressed ? 0.45f : 0.14f);
        int baseAlpha = Math.max(0, Math.min(255, Math.round(stickVisualAlpha * 240f)));
        int fillAlpha = Math.max(0, Math.min(255, Math.round(stickVisualAlpha * 90f)));

        if (pressed) {
            canvas.drawCircle(cx, cy, r + 2f, glowPaint);
        }
        int prevFill = fillPaint.getAlpha();
        fillPaint.setAlpha(fillAlpha);
        canvas.drawCircle(cx, cy, r, fillPaint);
        fillPaint.setAlpha(prevFill);

        Paint p = pressed ? bitmapPressedPaint : bitmapPaint;
        int prevBmpAlpha = p.getAlpha();
        p.setAlpha(baseAlpha);

        if (stickRing != null) {
            rect.set(cx - r * 0.96f, cy - r * 0.96f, cx + r * 0.96f, cy + r * 0.96f);
            canvas.drawBitmap(stickRing, null, rect, p);
        } else {
            canvas.drawCircle(cx, cy, r, pressed ? strokePressedPaint : strokePaint);
        }

        float kx = cx + knobX * r * 0.62f;
        float ky = cy + knobY * r * 0.62f;
        float kr = r * 0.34f;
        if (stickNub != null) {
            rect.set(kx - kr, ky - kr, kx + kr, ky + kr);
            canvas.drawBitmap(stickNub, null, rect, p);
        } else {
            canvas.drawCircle(kx, ky, kr, pressed ? fillPressedPaint : fillPaint);
            canvas.drawCircle(kx, ky, kr, pressed ? strokePressedPaint : strokePaint);
        }
        p.setAlpha(prevBmpAlpha);
    }

    private void drawButton(Canvas canvas, float cx, float cy, float r, boolean pressed, String label) {
        if (pressed) {
            canvas.drawCircle(cx, cy, r + 2f, glowPaint);
        }
        canvas.drawCircle(cx, cy, r, pressed ? fillPressedPaint : fillPaint);
        canvas.drawCircle(cx, cy, r, pressed ? strokePressedPaint : strokePaint);

        if (label == null) {
            return;
        }

        Bitmap sprite = icons.get(label);
        if (sprite != null) {
            float ir = r * 0.92f;
            rect.set(cx - ir, cy - ir, cx + ir, cy + ir);
            canvas.drawBitmap(sprite, null, rect, pressed ? bitmapPressedPaint : bitmapPaint);
            return;
        }

        int fg = pressed ? Color.argb(255, 17, 22, 30) : Color.argb(245, 248, 250, 252);
        int accent = pressed ? Color.argb(255, 17, 22, 30) : Color.argb(255, 251, 191, 36);
        float sw = Math.max(2.8f, r * 0.088f);
        iconStrokePaint.setColor(fg);
        iconFillPaint.setColor(fg);
        iconStrokePaint.setStrokeWidth(sw);
        textPaint.setColor(fg);

        if ("JUMP".equals(label)) {
            drawJumpIcon(canvas, cx, cy, r, fg, accent, sw);
        } else if ("MENU".equals(label)) {
            float hw = r * 0.34f;
            float dy = r * 0.24f;
            iconStrokePaint.setStrokeWidth(sw * 1.15f);
            canvas.drawLine(cx - hw, cy - dy, cx + hw, cy - dy, iconStrokePaint);
            canvas.drawLine(cx - hw, cy, cx + hw * 0.65f, cy, iconStrokePaint);
            canvas.drawLine(cx - hw, cy + dy, cx + hw, cy + dy, iconStrokePaint);
        } else {
            textPaint.setTextSize(r * 0.44f);
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            float baseline = cy - (fm.ascent + fm.descent) * 0.5f;
            canvas.drawText(label, cx, baseline, textPaint);
        }
    }

    private void drawJumpIcon(Canvas canvas, float cx, float cy, float r, int fg, int accent, float sw) {
        iconFillPaint.setColor(fg);
        canvas.drawCircle(cx + r * 0.08f, cy - r * 0.34f, r * 0.125f, iconFillPaint);

        iconStrokePaint.setColor(fg);
        iconStrokePaint.setStrokeWidth(sw * 1.15f);
        canvas.drawLine(cx + r * 0.04f, cy - r * 0.18f, cx - r * 0.08f, cy + r * 0.09f, iconStrokePaint);
        path.reset();
        path.moveTo(cx - r * 0.26f, cy - r * 0.10f);
        path.lineTo(cx - r * 0.01f, cy - r * 0.16f);
        path.lineTo(cx + r * 0.28f, cy - r * 0.28f);
        canvas.drawPath(path, iconStrokePaint);
        path.reset();
        path.moveTo(cx - r * 0.08f, cy + r * 0.09f);
        path.lineTo(cx + r * 0.18f, cy + r * 0.08f);
        path.lineTo(cx + r * 0.22f, cy + r * 0.30f);
        path.moveTo(cx - r * 0.08f, cy + r * 0.09f);
        path.lineTo(cx - r * 0.28f, cy + r * 0.24f);
        path.lineTo(cx - r * 0.20f, cy + r * 0.38f);
        canvas.drawPath(path, iconStrokePaint);

        iconStrokePaint.setColor(accent);
        iconStrokePaint.setStrokeWidth(sw * 0.72f);
        canvas.drawLine(cx - r * 0.34f, cy + r * 0.44f, cx + r * 0.34f, cy + r * 0.44f, iconStrokePaint);
    }

    private void drawCutsceneSkipPill(Canvas canvas, int w, int h) {
        float cx = w - 0.16f * h;
        float cy = h - 0.12f * h;
        float hw = 0.115f * h;
        float hh = 0.056f * h;

        rect.set(cx - hw, cy - hh, cx + hw, cy + hh);
        fillPaint.setColor(Color.argb(185, 15, 23, 42));
        canvas.drawRoundRect(rect, hh, hh, fillPaint);

        strokePaint.setColor(Color.argb(235, 245, 158, 11));
        strokePaint.setStrokeWidth(Math.max(3f, h * 0.0045f));
        canvas.drawRoundRect(rect, hh, hh, strokePaint);

        textPaint.setColor(Color.argb(245, 248, 250, 252));
        textPaint.setTextSize(hh * 0.72f);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float baseline = cy - (fm.ascent + fm.descent) * 0.5f;
        canvas.drawText("SKIP", cx - hw * 0.18f, baseline, textPaint);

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
        float cx = 0.15f * h;
        float cy = 0.095f * h;
        float hw = 0.12f * h;
        float hh = 0.052f * h;

        rect.set(cx - hw, cy - hh, cx + hw, cy + hh);
        fillPaint.setColor(Color.argb(190, 15, 23, 42));
        canvas.drawRoundRect(rect, hh, hh, fillPaint);

        strokePaint.setColor(Color.argb(225, 241, 245, 249));
        strokePaint.setStrokeWidth(Math.max(2.5f, h * 0.004f));
        canvas.drawRoundRect(rect, hh, hh, strokePaint);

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

        textPaint.setColor(Color.argb(245, 248, 250, 252));
        textPaint.setTextSize(hh * 0.62f);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float baseline = cy - (fm.ascent + fm.descent) * 0.5f;
        canvas.drawText("RESUME", cx + hw * 0.16f, baseline, textPaint);
        restoreDefaultPaints();
    }

    private void drawMapZoomHint(Canvas canvas, int w, int h) {
        float cx = w - 0.27f * h;
        float cy = 0.095f * h;
        float hw = 0.24f * h;
        float hh = 0.038f * h;

        rect.set(cx - hw, cy - hh, cx + hw, cy + hh);
        fillPaint.setColor(Color.argb(185, 15, 23, 42));
        canvas.drawRoundRect(rect, hh, hh, fillPaint);

        strokePaint.setColor(Color.argb(120, 245, 158, 11));
        strokePaint.setStrokeWidth(2f);
        canvas.drawRoundRect(rect, hh, hh, strokePaint);

        textPaint.setColor(Color.argb(235, 241, 245, 249));
        textPaint.setTextSize(hh * 0.72f);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float baseline = cy - (fm.ascent + fm.descent) * 0.5f;
        canvas.drawText("Tap: Tandai • Cubit: Zoom", cx, baseline, textPaint);
        restoreDefaultPaints();
    }

    private void restoreDefaultPaints() {
        fillPaint.setColor(Color.argb(90, 10, 14, 22));
        strokePaint.setColor(Color.argb(145, 226, 232, 240));
        strokePaint.setStrokeWidth(2.6f);
    }

    private static native boolean nativeIsGameplay();
    private static native boolean nativeIsCutscene();
    private static native boolean nativeIsMapOpen();
    private static native int nativeGetControls(float[] outFloats, String[] outLabels);
}
