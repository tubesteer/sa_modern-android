package com.samodern.android;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.libsdl.app.SDLActivity;

public class MainActivity extends SDLActivity {
    private TouchOverlayView touchOverlay;
    private ModMenuView modMenuOverlay;
    private TextView fpsView;
    private boolean showFpsOverlay;
    private boolean fpsRunning;
    private long lastSampleNs;
    private int frameCount;

    private final Choreographer.FrameCallback fpsCallback = new Choreographer.FrameCallback() {
        @Override
        public void doFrame(long frameTimeNanos) {
            if (!fpsRunning || fpsView == null) {
                return;
            }
            if (lastSampleNs == 0L) {
                lastSampleNs = frameTimeNanos;
            }
            frameCount++;
            long elapsedNs = frameTimeNanos - lastSampleNs;
            if (elapsedNs >= 500_000_000L) {
                int fps = Math.round((frameCount * 1_000_000_000f) / elapsedNs);
                fpsView.setText(fps + " FPS");
                frameCount = 0;
                lastSampleNs = frameTimeNanos;
            }
            Choreographer.getInstance().postFrameCallback(this);
        }
    };

    @Override
    protected String[] getLibraries() {
        return new String[] {
            "SDL2",
            "main"
        };
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        showFpsOverlay = getIntent() != null && getIntent().getBooleanExtra("show_fps", false);
        if (mLayout != null) {
            ViewGroup.LayoutParams lp = new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            );
            touchOverlay = new TouchOverlayView(this);
            mLayout.addView(touchOverlay, lp);
            touchOverlay.setLibrariesReady(true);

            modMenuOverlay = new ModMenuView(this);
            mLayout.addView(modMenuOverlay, lp);

            if (showFpsOverlay) {
                addFpsOverlay();
            }
        }
    }

    private void addFpsOverlay() {
        fpsView = new TextView(this);
        fpsView.setText("-- FPS");
        fpsView.setTextColor(Color.parseColor("#F59E0B"));
        fpsView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        fpsView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        fpsView.setPadding(dp(10), dp(4), dp(10), dp(4));
        fpsView.setClickable(false);
        fpsView.setFocusable(false);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#B011161E"));
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), Color.parseColor("#F59E0B"));
        fpsView.setBackground(bg);

        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        fp.gravity = Gravity.TOP | Gravity.START;
        fp.leftMargin = dp(14);
        fp.topMargin = dp(10);
        mLayout.addView(fpsView, fp);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (showFpsOverlay && fpsView != null && !fpsRunning) {
            fpsRunning = true;
            lastSampleNs = 0L;
            frameCount = 0;
            Choreographer.getInstance().postFrameCallback(fpsCallback);
        }
    }

    @Override
    protected void onPause() {
        fpsRunning = false;
        Choreographer.getInstance().removeFrameCallback(fpsCallback);
        super.onPause();
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()
        );
    }
}
