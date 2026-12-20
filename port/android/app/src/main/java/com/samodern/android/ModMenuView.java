package com.samodern.android;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class ModMenuView extends FrameLayout {
    private static final int COL_BG = 0xE80F172A;
    private static final int COL_HEADER = 0xF51E293B;
    private static final int COL_CARD = 0xCC1E293B;
    private static final int COL_BORDER = 0xAA475569;
    private static final int COL_ACCENT = 0xFFF59E0B;
    private static final int COL_TEXT = 0xFFF8FAFC;
    private static final int COL_MUTED = 0xFF94A3B8;

    private final TextView floatingPill;
    private final LinearLayout panel;
    private final LinearLayout contentContainer;
    private final Button[] tabButtons = new Button[4];
    private int activeTab = 0;

    private boolean godMode = false;
    private boolean antiWanted = false;
    private int currentHour = 12;

    private float dragStartX, dragStartY;
    private float viewStartX, viewStartY;
    private boolean dragged = false;

    public ModMenuView(Context context) {
        super(context);
        setClickable(false);
        setFocusable(false);

        // Floating collapsed pill: the FPS counter, and the button that opens the panel
        floatingPill = new TextView(context);
        floatingPill.setText("-- FPS");
        floatingPill.setMinWidth(dp(78));
        floatingPill.setTextColor(COL_TEXT);
        floatingPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        floatingPill.setTypeface(Typeface.DEFAULT_BOLD);
        floatingPill.setGravity(Gravity.CENTER);
        floatingPill.setPadding(dp(14), dp(7), dp(14), dp(7));
        floatingPill.setBackground(roundBox(0xD90F172A, COL_ACCENT, dp(16), dp(2)));

        LayoutParams pillLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        pillLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        pillLp.topMargin = dp(10);
        addView(floatingPill, pillLp);

        floatingPill.setOnTouchListener(new OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        dragStartX = e.getRawX();
                        dragStartY = e.getRawY();
                        viewStartX = v.getTranslationX();
                        viewStartY = v.getTranslationY();
                        dragged = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - dragStartX;
                        float dy = e.getRawY() - dragStartY;
                        if (Math.abs(dx) > dp(6) || Math.abs(dy) > dp(6)) {
                            dragged = true;
                            v.setTranslationX(viewStartX + dx);
                            v.setTranslationY(viewStartY + dy);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!dragged) {
                            togglePanel(true);
                        }
                        return true;
                }
                return false;
            }
        });

        // Expanded ImGui-style floating panel
        panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(roundBox(COL_BG, COL_BORDER, dp(12), dp(1)));
        panel.setVisibility(GONE);

        LayoutParams panelLp = new LayoutParams(dp(340), dp(290));
        panelLp.gravity = Gravity.CENTER;
        addView(panel, panelLp);

        // Draggable Title Bar
        LinearLayout titleBar = new LinearLayout(context);
        titleBar.setOrientation(LinearLayout.HORIZONTAL);
        titleBar.setGravity(Gravity.CENTER_VERTICAL);
        titleBar.setPadding(dp(12), dp(8), dp(8), dp(8));
        titleBar.setBackground(roundBox(COL_HEADER, COL_BORDER, dp(12), 0));

        TextView title = new TextView(context);
        title.setText("SA MODERN  •  MOD MENU");
        title.setTextColor(COL_ACCENT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        titleBar.addView(title, titleLp);

        TextView closeBtn = new TextView(context);
        closeBtn.setText("✕");
        closeBtn.setTextColor(COL_TEXT);
        closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setPadding(dp(10), dp(2), dp(10), dp(2));
        closeBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePanel(false);
            }
        });
        titleBar.addView(closeBtn);
        panel.addView(titleBar);

        titleBar.setOnTouchListener(new OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        dragStartX = e.getRawX();
                        dragStartY = e.getRawY();
                        viewStartX = panel.getTranslationX();
                        viewStartY = panel.getTranslationY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        panel.setTranslationX(viewStartX + (e.getRawX() - dragStartX));
                        panel.setTranslationY(viewStartY + (e.getRawY() - dragStartY));
                        return true;
                }
                return false;
            }
        });

        // Tabs
        LinearLayout tabBar = new LinearLayout(context);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setPadding(dp(6), dp(6), dp(6), dp(4));
        String[] tabNames = new String[] { "Teleport", "Kendaraan", "Player", "Game" };
        for (int i = 0; i < tabNames.length; i++) {
            final int idx = i;
            Button b = new Button(context);
            b.setText(tabNames[i]);
            b.setAllCaps(false);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            b.setPadding(dp(4), dp(4), dp(4), dp(4));
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, dp(32), 1f);
            bLp.leftMargin = dp(2);
            bLp.rightMargin = dp(2);
            b.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectTab(idx);
                }
            });
            tabButtons[i] = b;
            tabBar.addView(b, bLp);
        }
        panel.addView(tabBar);

        // Scrollable Content
        ScrollView scroll = new ScrollView(context);
        contentContainer = new LinearLayout(context);
        contentContainer.setOrientation(LinearLayout.VERTICAL);
        contentContainer.setPadding(dp(10), dp(4), dp(10), dp(10));
        scroll.addView(contentContainer);
        panel.addView(scroll, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        selectTab(0);
    }

    private void togglePanel(boolean show) {
        panel.setVisibility(show ? VISIBLE : GONE);
        floatingPill.setVisibility(show ? GONE : VISIBLE);
    }

    private void selectTab(int idx) {
        activeTab = idx;
        for (int i = 0; i < tabButtons.length; i++) {
            boolean active = (i == idx);
            tabButtons[i].setTextColor(active ? 0xFF0F172A : COL_MUTED);
            tabButtons[i].setBackground(roundBox(active ? COL_ACCENT : COL_CARD, active ? COL_ACCENT : COL_BORDER, dp(6), dp(1)));
        }
        contentContainer.removeAllViews();
        switch (idx) {
            case 0: buildTeleportTab(); break;
            case 1: buildVehicleTab(); break;
            case 2: buildPlayerTab(); break;
            case 3: buildGameTab(); break;
        }
    }

    private void buildTeleportTab() {
        addSection("Tujuan Cepat");
        addButton("📍 Ke Waypoint Map", new OnClickListener() {
            @Override public void onClick(View v) {
                safeCall(new Runnable() { @Override public void run() { nativeTeleportWaypoint(); }});
                toast("Teleport ke waypoint...");
            }
        }, true);

        addRowButtons(
            new String[] { "Grove Street", "Bandara LS" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeTeleport(2495.3f, -1688.2f, 14.5f, "Grove Street"); }},
                new Runnable() { @Override public void run() { safeTeleport(1955.6f, -2183.4f, 14.5f, "Bandara LS"); }}
            }
        );
        addRowButtons(
            new String[] { "Gunung Chiliad", "Strip LV" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeTeleport(-2317.8f, -1637.6f, 484.5f, "Gunung Chiliad"); }},
                new Runnable() { @Override public void run() { safeTeleport(2027.8f, 1007.8f, 11.8f, "Strip LV"); }}
            }
        );
        addRowButtons(
            new String[] { "Jembatan SF", "Area 69" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeTeleport(-2656.0f, 1595.0f, 67.5f, "Jembatan SF"); }},
                new Runnable() { @Override public void run() { safeTeleport(213.5f, 1871.0f, 18.5f, "Area 69"); }}
            }
        );
        addButton("Santa Maria Beach", new OnClickListener() {
            @Override public void onClick(View v) {
                safeTeleport(369.9f, -2036.8f, 8.5f, "Santa Maria Beach");
            }
        }, false);
    }

    private void buildVehicleTab() {
        addSection("Modifikasi & Aksi");
        addRowButtons(
            new String[] { "Perbaiki", "Semua Bagus" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeAction(20, "Kendaraan diperbaiki"); }},
                new Runnable() { @Override public void run() { safeAction(24, "Semua mobil bagus"); }}
            }
        );
        addRowButtons(
            new String[] { "Mobil Pink", "Mobil Hitam" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeAction(21, "Mobil Pink"); }},
                new Runnable() { @Override public void run() { safeAction(22, "Mobil Hitam"); }}
            }
        );
        addButton("Ledakkan Semua Mobil", new OnClickListener() {
            @Override public void onClick(View v) { safeAction(23, "Boom!"); }
        }, false);

        addSection("Spawn Kendaraan");
        addRowButtons(
            new String[] { "Infernus", "Sultan" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeSpawn(411, "Infernus"); }},
                new Runnable() { @Override public void run() { safeSpawn(560, "Sultan"); }}
            }
        );
        addRowButtons(
            new String[] { "Elegy", "Bullet" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeSpawn(562, "Elegy"); }},
                new Runnable() { @Override public void run() { safeSpawn(541, "Bullet"); }}
            }
        );
        addRowButtons(
            new String[] { "NRG-500", "Sanchez" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeSpawn(522, "NRG-500"); }},
                new Runnable() { @Override public void run() { safeSpawn(468, "Sanchez"); }}
            }
        );
        addRowButtons(
            new String[] { "Tank Rhino", "Hunter" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeSpawn(432, "Tank Rhino"); }},
                new Runnable() { @Override public void run() { safeSpawn(425, "Hunter"); }}
            }
        );
        addRowButtons(
            new String[] { "Hydra", "Monster" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeSpawn(520, "Hydra"); }},
                new Runnable() { @Override public void run() { safeSpawn(556, "Monster"); }}
            }
        );
        addRowButtons(
            new String[] { "Vortex", "Stunt Plane" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeSpawn(539, "Vortex"); }},
                new Runnable() { @Override public void run() { safeSpawn(513, "Stunt Plane"); }}
            }
        );
    }

    private void buildPlayerTab() {
        addSection("Mode Kebal & Polisi");
        addSwitch("God Mode (Kebal)", godMode, new OnSwitchListener() {
            @Override public void onChanged(boolean on) {
                godMode = on;
                safeCall(new Runnable() { @Override public void run() { nativeSetGodMode(godMode); }});
            }
        });
        addSwitch("Anti-Wanted (Polisi OFF)", antiWanted, new OnSwitchListener() {
            @Override public void onChanged(boolean on) {
                antiWanted = on;
                safeCall(new Runnable() { @Override public void run() { nativeSetAntiWanted(antiWanted); }});
            }
        });

        addSection("Kesehatan & Bintang Wanted");
        addRowButtons(
            new String[] { "Full + $250K", "Darah Penuh" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeAction(1, "Full Health/Armor + $250K"); }},
                new Runnable() { @Override public void run() { safeAction(2, "Darah penuh"); }}
            }
        );
        LinearLayout wRow = new LinearLayout(getContext());
        wRow.setOrientation(LinearLayout.HORIZONTAL);
        int[] stars = new int[] { 0, 1, 2, 4, 6 };
        for (int i = 0; i < stars.length; i++) {
            final int s = stars[i];
            Button b = makeSmallButton(s + "★", false);
            b.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) {
                    safeCall(new Runnable() { @Override public void run() { nativeSetWanted(s); }});
                    toast("Wanted: " + s + "★");
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(32), 1f);
            lp.leftMargin = dp(2);
            lp.rightMargin = dp(2);
            wRow.addView(b, lp);
        }
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(4);
        contentContainer.addView(wRow, rowLp);

        addSection("Senjata, Perlengkapan & Skill");
        addRowButtons(
            new String[] { "Senjata 1", "Senjata 2", "Senjata 3" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeAction(3, "Paket Senjata 1"); }},
                new Runnable() { @Override public void run() { safeAction(4, "Paket Senjata 2"); }},
                new Runnable() { @Override public void run() { safeAction(5, "Paket Senjata 3"); }}
            }
        );
        addRowButtons(
            new String[] { "Jetpack", "Parasut" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeAction(7, "Jetpack!"); }},
                new Runnable() { @Override public void run() { safeAction(6, "Parasut!"); }}
            }
        );
        addRowButtons(
            new String[] { "Stamina Max", "Skill Senjata" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeAction(8, "Stamina Max"); }},
                new Runnable() { @Override public void run() { safeAction(9, "Skill Senjata Max"); }}
            }
        );
        addRowButtons(
            new String[] { "Skill Mobil", "Otot Max" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeAction(10, "Skill Mobil Max"); }},
                new Runnable() { @Override public void run() { safeAction(11, "Otot Max"); }}
            }
        );
        addRowButtons(
            new String[] { "Gemuk", "Kurus" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeAction(12, "Gemuk"); }},
                new Runnable() { @Override public void run() { safeAction(13, "Kurus"); }}
            }
        );
    }

    private void buildGameTab() {
        addSection("Jam Game");
        final TextView hourLabel = new TextView(getContext());
        hourLabel.setText(String.format("Jam: %02d:00", currentHour));
        hourLabel.setTextColor(COL_TEXT);
        hourLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        contentContainer.addView(hourLabel);

        SeekBar sb = new SeekBar(getContext());
        sb.setMax(23);
        sb.setProgress(currentHour);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                currentHour = progress;
                hourLabel.setText(String.format("Jam: %02d:00", currentHour));
                if (fromUser) {
                    safeCall(new Runnable() { @Override public void run() { nativeSetHour(currentHour); }});
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        contentContainer.addView(sb);

        addRowButtons(
            new String[] { "Pagi (07)", "Siang (12)", "Malam (00)" },
            new Runnable[] {
                new Runnable() { @Override public void run() { currentHour = 7; safeCall(new Runnable() { @Override public void run() { nativeSetHour(7); }}); hourLabel.setText("Jam: 07:00"); }},
                new Runnable() { @Override public void run() { currentHour = 12; safeCall(new Runnable() { @Override public void run() { nativeSetHour(12); }}); hourLabel.setText("Jam: 12:00"); }},
                new Runnable() { @Override public void run() { currentHour = 0; safeCall(new Runnable() { @Override public void run() { nativeSetHour(0); }}); hourLabel.setText("Jam: 00:00"); }}
            }
        );

        addSection("Cuaca");
        addRowButtons(
            new String[] { "Sangat Cerah", "Cerah" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeWeather(0, "Sangat Cerah"); }},
                new Runnable() { @Override public void run() { safeWeather(1, "Cerah"); }}
            }
        );
        addRowButtons(
            new String[] { "Berawan", "Hujan" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeWeather(2, "Berawan"); }},
                new Runnable() { @Override public void run() { safeWeather(3, "Hujan"); }}
            }
        );
        addRowButtons(
            new String[] { "Kabut", "Badai" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeWeather(4, "Kabut"); }},
                new Runnable() { @Override public void run() { safeWeather(5, "Badai"); }}
            }
        );
        addButton("Badai Pasir", new OnClickListener() {
            @Override public void onClick(View v) { safeWeather(6, "Badai Pasir"); }
        }, false);

        addSection("Cheat Dunia");
        addRowButtons(
            new String[] { "Waktu Cepat", "Waktu Lambat" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeAction(30, "Waktu Cepat"); }},
                new Runnable() { @Override public void run() { safeAction(31, "Waktu Lambat"); }}
            }
        );
        addRowButtons(
            new String[] { "Riot", "Mayhem", "Funhouse" },
            new Runnable[] {
                new Runnable() { @Override public void run() { safeAction(32, "Riot Mode"); }},
                new Runnable() { @Override public void run() { safeAction(33, "Mayhem"); }},
                new Runnable() { @Override public void run() { safeAction(34, "Funhouse"); }}
            }
        );
    }

    private interface OnSwitchListener {
        void onChanged(boolean on);
    }

    private void addSection(String title) {
        TextView tv = new TextView(getContext());
        tv.setText(title.toUpperCase());
        tv.setTextColor(COL_MUTED);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        lp.bottomMargin = dp(3);
        contentContainer.addView(tv, lp);
    }

    private void addSwitch(String label, boolean initial, final OnSwitchListener listener) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), dp(4), dp(8), dp(4));
        row.setBackground(roundBox(COL_CARD, COL_BORDER, dp(6), dp(1)));

        TextView tv = new TextView(getContext());
        tv.setText(label);
        tv.setTextColor(COL_TEXT);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        row.addView(tv, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        Switch sw = new Switch(getContext());
        sw.setChecked(initial);
        sw.setOnCheckedChangeListener((buttonView, isChecked) -> listener.onChanged(isChecked));
        row.addView(sw);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(4);
        contentContainer.addView(row, lp);
    }

    private void addButton(String text, OnClickListener listener, boolean accent) {
        Button b = makeSmallButton(text, accent);
        b.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(34));
        lp.topMargin = dp(4);
        contentContainer.addView(b, lp);
    }

    private void addRowButtons(String[] labels, final Runnable[] actions) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            Button b = makeSmallButton(labels[i], false);
            b.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) { actions[idx].run(); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(32), 1f);
            lp.leftMargin = (i == 0) ? 0 : dp(3);
            lp.rightMargin = (i == labels.length - 1) ? 0 : dp(3);
            row.addView(b, lp);
        }
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dp(4);
        contentContainer.addView(row, rowLp);
    }

    private Button makeSmallButton(String text, boolean accent) {
        Button b = new Button(getContext());
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        b.setTextColor(accent ? 0xFF0F172A : COL_TEXT);
        b.setPadding(dp(4), dp(2), dp(4), dp(2));
        b.setBackground(roundBox(accent ? COL_ACCENT : COL_CARD, accent ? COL_ACCENT : COL_BORDER, dp(6), dp(1)));
        return b;
    }

    private GradientDrawable roundBox(int fill, int stroke, int radius, int strokeW) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radius);
        if (strokeW > 0) d.setStroke(strokeW, stroke);
        return d;
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private final Runnable fpsTick = new Runnable() {
        @Override
        public void run() {
            try {
                float fps = nativeGetFps();
                floatingPill.setText(fps > 0.0f ? String.format(java.util.Locale.US, "%d FPS", Math.round(fps)) : "-- FPS");
            } catch (UnsatisfiedLinkError ignored) {
                floatingPill.setText("-- FPS");
            }
            postDelayed(this, 500);
        }
    };

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        post(fpsTick);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(fpsTick);
        super.onDetachedFromWindow();
    }

    private void toast(String msg) {
        Toast.makeText(getContext(), msg, Toast.LENGTH_SHORT).show();
    }

    private void safeCall(Runnable r) {
        try {
            r.run();
        } catch (UnsatisfiedLinkError ignored) {
            toast("Game belum siap");
        }
    }

    private void safeTeleport(final float x, final float y, final float z, String name) {
        safeCall(new Runnable() { @Override public void run() { nativeTeleport(x, y, z); }});
        toast("Teleport: " + name);
    }

    private void safeSpawn(final int modelId, String name) {
        safeCall(new Runnable() { @Override public void run() { nativeSpawnVehicle(modelId); }});
        toast("Spawn: " + name);
    }

    private void safeAction(final int actionId, String msg) {
        safeCall(new Runnable() { @Override public void run() { nativeAction(actionId); }});
        toast(msg);
    }

    private void safeWeather(final int weatherId, String name) {
        safeCall(new Runnable() { @Override public void run() { nativeSetWeather(weatherId); }});
        toast("Cuaca: " + name);
    }

    private static native float nativeGetFps();
    private static native void nativeTeleport(float x, float y, float z);
    private static native void nativeTeleportWaypoint();
    private static native void nativeSpawnVehicle(int modelId);
    private static native void nativeAction(int actionId);
    private static native void nativeSetGodMode(boolean enabled);
    private static native void nativeSetAntiWanted(boolean enabled);
    private static native void nativeSetWanted(int level);
    private static native void nativeSetWeather(int weatherId);
    private static native void nativeSetHour(int hour);
}
