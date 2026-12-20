package com.samodern.android;

import android.os.Bundle;
import android.view.ViewGroup;

import org.libsdl.app.SDLActivity;

public class MainActivity extends SDLActivity {
    private TouchOverlayView touchOverlay;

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
        if (mLayout != null) {
            touchOverlay = new TouchOverlayView(this);
            ViewGroup.LayoutParams lp = new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            );
            mLayout.addView(touchOverlay, lp);
            touchOverlay.setLibrariesReady(true);
        }
    }
}
