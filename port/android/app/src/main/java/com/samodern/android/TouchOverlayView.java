package com.samodern.android;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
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
    private final Paint knobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private boolean librariesReady = false;

    public TouchOverlayView(Context context) {
        super(context);
        setWillNotDraw(false);
        setClickable(false);
        setFocusable(false);

        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(Color.argb(65, 16, 22, 30));

        fillPressedPaint.setStyle(Paint.Style.FILL);
        fillPressedPaint.setColor(Color.argb(120, 245, 158, 11));

        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setColor(Color.argb(150, 241, 245, 249));
        strokePaint.setStrokeWidth(3f);

        strokePressedPaint.setStyle(Paint.Style.STROKE);
        strokePressedPaint.setColor(Color.argb(230, 245, 158, 11));
        strokePressedPaint.setStrokeWidth(4f);

        knobPaint.setStyle(Paint.Style.FILL);
        knobPaint.setColor(Color.argb(170, 241, 245, 249));

        textPaint.setColor(Color.argb(225, 241, 245, 249));
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
        textPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setLibrariesReady(boolean ready) {
        this.librariesReady = ready;
        postInvalidateOnAnimation();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        // Draw-only overlay: all touch events go straight to SDLActivity / touch_android.cpp
        return false;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!librariesReady) {
            postInvalidateDelayed(250);
            return;
        }

        boolean inGameplay = false;
        try {
            inGameplay = nativeIsGameplay();
        } catch (UnsatisfiedLinkError ignored) {
            postInvalidateDelayed(250);
            return;
        }

        if (inGameplay) {
            int w = getWidth();
            int h = getHeight();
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
                    // Virtual analog stick
                    canvas.drawCircle(cx, cy, radius, fillPaint);
                    canvas.drawCircle(cx, cy, radius, pressed ? strokePressedPaint : strokePaint);
                    float kx = cx + knobX * radius * 0.65f;
                    float ky = cy + knobY * radius * 0.65f;
                    canvas.drawCircle(kx, ky, radius * 0.36f, knobPaint);
                } else {
                    // Virtual button
                    canvas.drawCircle(cx, cy, radius, pressed ? fillPressedPaint : fillPaint);
                    canvas.drawCircle(cx, cy, radius, pressed ? strokePressedPaint : strokePaint);
                    String label = labels[i];
                    if (label != null && !label.isEmpty()) {
                        textPaint.setTextSize(radius * 0.40f);
                        Paint.FontMetrics fm = textPaint.getFontMetrics();
                        float baseline = cy - (fm.ascent + fm.descent) * 0.5f;
                        canvas.drawText(label, cx, baseline, textPaint);
                    }
                }
            }
            postInvalidateOnAnimation();
        } else {
            // In menu / loading / cutscene: poll gently so overlay appears promptly when gameplay starts
            postInvalidateDelayed(120);
        }
    }

    private static native boolean nativeIsGameplay();
    private static native int nativeGetControls(float[] outFloats, String[] outLabels);
}
