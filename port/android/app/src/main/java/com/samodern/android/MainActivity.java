package com.samodern.android;

import android.os.Bundle;
import android.view.ViewGroup;

import org.libsdl.app.SDLActivity;

public class MainActivity extends SDLActivity {
    private TouchOverlayView touchOverlay;
    private ModMenuView modMenuOverlay;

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
            ViewGroup.LayoutParams lp = new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            );
            touchOverlay = new TouchOverlayView(this);
            mLayout.addView(touchOverlay, lp);
            touchOverlay.setLibrariesReady(true);

            modMenuOverlay = new ModMenuView(this);
            mLayout.addView(modMenuOverlay, lp);
        }
    }
}
