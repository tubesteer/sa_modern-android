package com.samodern.android;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.system.ErrnoException;
import android.system.Os;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class LaunchActivity extends Activity {
    private static final String DATA_DIR = "/sdcard/GTASA-PC";
    private static final String LOG_FILE_NAME = "sa_modern.log";
    private static final String PREFS_NAME = "sa_modern_prefs";
    private static final String PREF_RENDERER = "renderer";
    private static final String PREF_RESOLUTION = "resolution";
    private static final String PREF_SHOW_FPS = "show_fps";
    private static final int REQ_STORAGE_LEGACY = 1001;

    private static final String[][] RES_PRESETS = new String[][] {
        { "native", "Native" },
        { "1920x1080x32", "1080p" },
        { "1280x720x32", "720p" },
        { "960x540x32", "540p" }
    };

    private static final int COLOR_BG_TOP = Color.parseColor("#0A0D12");
    private static final int COLOR_BG_BOTTOM = Color.parseColor("#141C27");
    private static final int COLOR_CARD = Color.parseColor("#1A222E");
    private static final int COLOR_CARD_BORDER = Color.parseColor("#2A3546");
    private static final int COLOR_ACCENT = Color.parseColor("#F59E0B");
    private static final int COLOR_ACCENT_DARK = Color.parseColor("#11161E");
    private static final int COLOR_ACCENT_BG = Color.parseColor("#2B2110");
    private static final int COLOR_OK = Color.parseColor("#22C55E");
    private static final int COLOR_WARN = Color.parseColor("#EF4444");
    private static final int COLOR_TEXT = Color.parseColor("#F1F5F9");
    private static final int COLOR_MUTED = Color.parseColor("#94A3B8");
    private static final int COLOR_BTN_IDLE = Color.parseColor("#243041");

    private TextView headerPill;
    private TextView permBadge;
    private TextView dataBadge;
    private TextView logBadge;
    private TextView statusHint;
    private Button primaryBtn;
    private Button logBtn;
    private Button glesBtn;
    private Button vulkanBtn;
    private Button fpsToggleBtn;
    private final List<Button> resButtons = new ArrayList<>();

    private SharedPreferences prefs;
    private String selectedRenderer;
    private String selectedResolution;
    private boolean showFps;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN
        );
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            getWindow().getAttributes().layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        selectedRenderer = prefs.getString(PREF_RENDERER, "gles2");
        if (!"vulkan".equals(selectedRenderer) && !"gles2".equals(selectedRenderer)) {
            selectedRenderer = "gles2";
        }
        selectedResolution = prefs.getString(PREF_RESOLUTION, "native");
        showFps = prefs.getBoolean(PREF_SHOW_FPS, false);

        setContentView(buildUI());
        refreshOptionButtons();
        refreshState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshState();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_STORAGE_LEGACY) {
            refreshState();
        }
    }

    private View buildUI() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(24), dp(14), dp(24), dp(14));
        root.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { COLOR_BG_TOP, COLOR_BG_BOTTOM }
        ));

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.HORIZONTAL);
        container.setGravity(Gravity.CENTER_VERTICAL);
        container.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ));

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setPadding(0, 0, dp(22), 0);
        left.setLayoutParams(new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.95f
        ));

        headerPill = new TextView(this);
        headerPill.setTextColor(COLOR_ACCENT);
        headerPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        headerPill.setTypeface(Typeface.DEFAULT_BOLD);
        headerPill.setPadding(dp(12), dp(5), dp(12), dp(5));
        headerPill.setBackground(roundedRect(COLOR_ACCENT_BG, COLOR_ACCENT, dp(16), dp(1)));
        LinearLayout.LayoutParams pillParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        pillParams.bottomMargin = dp(10);
        left.addView(headerPill, pillParams);

        TextView title = new TextView(this);
        title.setText("SA MODERN");
        title.setTextColor(COLOR_TEXT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 34);
        title.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        title.setLetterSpacing(0.05f);
        left.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("San Andreas Modern Port • Kontrol Sentuh Virtual");
        subtitle.setTextColor(COLOR_MUTED);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        subParams.topMargin = dp(4);
        subParams.bottomMargin = dp(16);
        left.addView(subtitle, subParams);

        primaryBtn = new Button(this);
        primaryBtn.setAllCaps(true);
        primaryBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        primaryBtn.setTypeface(Typeface.DEFAULT_BOLD);
        primaryBtn.setTextColor(COLOR_ACCENT_DARK);
        primaryBtn.setBackground(roundedRect(COLOR_ACCENT, COLOR_ACCENT, dp(12), 0));
        primaryBtn.setPadding(dp(24), dp(10), dp(24), dp(10));
        left.addView(primaryBtn, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(46)
        ));

        statusHint = new TextView(this);
        statusHint.setTextColor(COLOR_MUTED);
        statusHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        hintParams.topMargin = dp(8);
        left.addView(statusHint, hintParams);

        ScrollView cardScroll = new ScrollView(this);
        cardScroll.setLayoutParams(new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.15f
        ));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(roundedRect(COLOR_CARD, COLOR_CARD_BORDER, dp(16), dp(1)));

        card.addView(sectionLabel("STATUS SISTEM"));
        permBadge = addStatusRow(card, "Izin File (All Files)", "Cek...");
        dataBadge = addStatusRow(card, "Data GTA SA PC", "Cek...");
        logBadge = addStatusRow(card, "Log File", "sa_modern.log");

        View divider = new View(this);
        divider.setBackgroundColor(COLOR_CARD_BORDER);
        LinearLayout.LayoutParams divParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(1)
        );
        divParams.topMargin = dp(4);
        divParams.bottomMargin = dp(10);
        card.addView(divider, divParams);

        card.addView(sectionLabel("PENGATURAN GRAFIS"));

        LinearLayout gpuRow = new LinearLayout(this);
        gpuRow.setOrientation(LinearLayout.HORIZONTAL);
        gpuRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams gpuRowParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        gpuRowParams.bottomMargin = dp(8);

        TextView gpuLabel = new TextView(this);
        gpuLabel.setText("Driver GPU");
        gpuLabel.setTextColor(COLOR_TEXT);
        gpuLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        gpuRow.addView(gpuLabel, new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.85f
        ));

        LinearLayout gpuBtns = new LinearLayout(this);
        gpuBtns.setOrientation(LinearLayout.HORIZONTAL);
        glesBtn = makeChipButton("OpenGL ES");
        glesBtn.setOnClickListener(v -> {
            selectedRenderer = "gles2";
            prefs.edit().putString(PREF_RENDERER, selectedRenderer).apply();
            refreshOptionButtons();
        });
        LinearLayout.LayoutParams chipLeft = new LinearLayout.LayoutParams(0, dp(32), 1.0f);
        chipLeft.rightMargin = dp(6);
        gpuBtns.addView(glesBtn, chipLeft);

        vulkanBtn = makeChipButton("Vulkan");
        vulkanBtn.setOnClickListener(v -> {
            selectedRenderer = "vulkan";
            prefs.edit().putString(PREF_RENDERER, selectedRenderer).apply();
            refreshOptionButtons();
        });
        gpuBtns.addView(vulkanBtn, new LinearLayout.LayoutParams(0, dp(32), 1.0f));
        gpuRow.addView(gpuBtns, new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.35f
        ));
        card.addView(gpuRow, gpuRowParams);

        LinearLayout resRow = new LinearLayout(this);
        resRow.setOrientation(LinearLayout.HORIZONTAL);
        resRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams resRowParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        resRowParams.bottomMargin = dp(8);

        TextView resLabel = new TextView(this);
        resLabel.setText("Resolusi");
        resLabel.setTextColor(COLOR_TEXT);
        resLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        resRow.addView(resLabel, new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.85f
        ));

        LinearLayout resBtns = new LinearLayout(this);
        resBtns.setOrientation(LinearLayout.HORIZONTAL);
        resButtons.clear();
        for (int i = 0; i < RES_PRESETS.length; i++) {
            final String value = RES_PRESETS[i][0];
            Button btn = makeChipButton(RES_PRESETS[i][1]);
            btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            btn.setOnClickListener(v -> {
                selectedResolution = value;
                prefs.edit().putString(PREF_RESOLUTION, selectedResolution).apply();
                refreshOptionButtons();
            });
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0, dp(32), 1.0f);
            if (i < RES_PRESETS.length - 1) {
                rp.rightMargin = dp(4);
            }
            resBtns.addView(btn, rp);
            resButtons.add(btn);
        }
        resRow.addView(resBtns, new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.35f
        ));
        card.addView(resRow, resRowParams);

        LinearLayout fpsRow = new LinearLayout(this);
        fpsRow.setOrientation(LinearLayout.HORIZONTAL);
        fpsRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams fpsRowParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        fpsRowParams.bottomMargin = dp(12);

        TextView fpsLabel = new TextView(this);
        fpsLabel.setText("Overlay FPS");
        fpsLabel.setTextColor(COLOR_TEXT);
        fpsLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        fpsRow.addView(fpsLabel, new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f
        ));

        fpsToggleBtn = makeChipButton("NONAKTIF");
        fpsToggleBtn.setOnClickListener(v -> {
            showFps = !showFps;
            prefs.edit().putBoolean(PREF_SHOW_FPS, showFps).apply();
            refreshOptionButtons();
        });
        fpsRow.addView(fpsToggleBtn, new LinearLayout.LayoutParams(dp(110), dp(32)));
        card.addView(fpsRow, fpsRowParams);

        LinearLayout footerRow = new LinearLayout(this);
        footerRow.setOrientation(LinearLayout.HORIZONTAL);

        logBtn = new Button(this);
        logBtn.setText("Lihat Log");
        logBtn.setAllCaps(false);
        logBtn.setTextColor(COLOR_TEXT);
        logBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        logBtn.setBackground(roundedRect(COLOR_BTN_IDLE, COLOR_CARD_BORDER, dp(10), dp(1)));
        logBtn.setOnClickListener(v -> showLogDialog());
        LinearLayout.LayoutParams logBtnParams = new LinearLayout.LayoutParams(0, dp(38), 1.0f);
        logBtnParams.rightMargin = dp(8);
        footerRow.addView(logBtn, logBtnParams);

        Button exitBtn = new Button(this);
        exitBtn.setText("Keluar");
        exitBtn.setAllCaps(false);
        exitBtn.setTextColor(COLOR_MUTED);
        exitBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        exitBtn.setBackground(roundedRect(Color.TRANSPARENT, COLOR_CARD_BORDER, dp(10), dp(1)));
        exitBtn.setOnClickListener(v -> finish());
        footerRow.addView(exitBtn, new LinearLayout.LayoutParams(0, dp(38), 0.7f));
        card.addView(footerRow);

        cardScroll.addView(card);
        container.addView(left);
        container.addView(cardScroll);
        root.addView(container);

        return root;
    }

    private TextView sectionLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(COLOR_MUTED);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.bottomMargin = dp(8);
        tv.setLayoutParams(lp);
        return tv;
    }

    private Button makeChipButton(String text) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setPadding(dp(4), 0, dp(4), 0);
        btn.setMinHeight(0);
        btn.setMinimumHeight(0);
        btn.setMinWidth(0);
        btn.setMinimumWidth(0);
        return btn;
    }

    private void styleChip(Button btn, boolean active) {
        if (active) {
            btn.setTextColor(COLOR_ACCENT_DARK);
            btn.setBackground(roundedRect(COLOR_ACCENT, COLOR_ACCENT, dp(8), dp(1)));
        } else {
            btn.setTextColor(COLOR_TEXT);
            btn.setBackground(roundedRect(COLOR_BTN_IDLE, COLOR_CARD_BORDER, dp(8), dp(1)));
        }
    }

    private void refreshOptionButtons() {
        boolean isVulkan = "vulkan".equals(selectedRenderer);
        headerPill.setText(isVulkan ? "ANDROID ARM64 • VULKAN" : "ANDROID ARM64 • GLES2");
        styleChip(glesBtn, !isVulkan);
        styleChip(vulkanBtn, isVulkan);

        for (int i = 0; i < RES_PRESETS.length && i < resButtons.size(); i++) {
            styleChip(resButtons.get(i), RES_PRESETS[i][0].equals(selectedResolution));
        }

        fpsToggleBtn.setText(showFps ? "AKTIF" : "NONAKTIF");
        styleChip(fpsToggleBtn, showFps);
    }

    private TextView addStatusRow(LinearLayout parent, String label, String initialBadge) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        rowParams.bottomMargin = dp(7);

        TextView name = new TextView(this);
        name.setText(label);
        name.setTextColor(COLOR_TEXT);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        row.addView(name, new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f
        ));

        TextView badge = new TextView(this);
        badge.setText(initialBadge);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setPadding(dp(9), dp(3), dp(9), dp(3));
        row.addView(badge);

        parent.addView(row, rowParams);
        return badge;
    }

    private void setBadge(TextView badge, String text, boolean ok) {
        badge.setText(text);
        if (ok) {
            badge.setTextColor(COLOR_OK);
            badge.setBackground(roundedRect(Color.parseColor("#11291B"), COLOR_OK, dp(12), dp(1)));
        } else {
            badge.setTextColor(COLOR_WARN);
            badge.setBackground(roundedRect(Color.parseColor("#2E1416"), COLOR_WARN, dp(12), dp(1)));
        }
    }

    private void refreshState() {
        boolean hasPerm = hasStoragePermission();
        boolean hasData = hasPerm && checkGameDataPresent();
        File activeLog = resolveLogFile();
        boolean hasLog = activeLog != null && activeLog.isFile() && activeLog.length() > 0;

        setBadge(permBadge, hasPerm ? "SIAP" : "PERLU IZIN", hasPerm);
        setBadge(dataBadge, hasData ? "LENGKAP" : "BELUM ADA", hasData);
        setBadge(logBadge, hasLog ? (activeLog.length() / 1024 + " KB") : "KOSONG", hasLog);
        logBtn.setEnabled(hasLog);
        logBtn.setAlpha(hasLog ? 1.0f : 0.45f);

        if (!hasPerm) {
            primaryBtn.setText("IZINKAN AKSES FILE");
            primaryBtn.setOnClickListener(v -> requestStoragePermission());
            statusHint.setText("Aktifkan All Files Access agar game dapat membaca " + DATA_DIR);
        } else if (!hasData) {
            primaryBtn.setText("CEK ULANG DATA");
            primaryBtn.setOnClickListener(v -> refreshState());
            statusHint.setText("Pastikan models/gta3.img & data/gta.dat ada di " + DATA_DIR);
        } else {
            primaryBtn.setText("MAIN SEKARANG");
            primaryBtn.setOnClickListener(v -> launchGame());
            statusHint.setText("Data siap. Log otomatis disimpan ke " + activeLog.getAbsolutePath());
        }
    }

    private File resolveLogFile() {
        if (hasStoragePermission()) {
            File dir = new File(DATA_DIR);
            if (dir.isDirectory()) {
                return new File(dir, LOG_FILE_NAME);
            }
        }
        File userDir = getExternalFilesDir(null);
        if (userDir == null) {
            userDir = getFilesDir();
        }
        return new File(userDir, LOG_FILE_NAME);
    }

    private void writeIniResolution(File userDir, String resolution) {
        if ("native".equals(resolution)) {
            return;
        }
        File iniFile = new File(userDir, "sa.ini");
        List<String> lines = new ArrayList<>();
        if (iniFile.isFile()) {
            try (BufferedReader br = new BufferedReader(new FileReader(iniFile))) {
                String line;
                while ((line = br.readLine()) != null) {
                    lines.add(line);
                }
            } catch (IOException ignored) {
                return;
            }
        }

        List<String> out = new ArrayList<>();
        boolean inDisplay = false;
        boolean sawDisplay = false;
        boolean wroteRes = false;

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                if (inDisplay && !wroteRes) {
                    out.add("Resolution=" + resolution);
                    wroteRes = true;
                }
                inDisplay = "[Display]".equalsIgnoreCase(trimmed);
                if (inDisplay) {
                    sawDisplay = true;
                }
                out.add(line);
            } else if (inDisplay && trimmed.regionMatches(true, 0, "Resolution=", 0, 11)) {
                out.add("Resolution=" + resolution);
                wroteRes = true;
            } else {
                out.add(line);
            }
        }
        if (inDisplay && !wroteRes) {
            out.add("Resolution=" + resolution);
        } else if (!sawDisplay) {
            if (!out.isEmpty() && !out.get(out.size() - 1).trim().isEmpty()) {
                out.add("");
            }
            out.add("[Display]");
            out.add("Resolution=" + resolution);
        }

        try (BufferedWriter bw = new BufferedWriter(new FileWriter(iniFile, false))) {
            for (String line : out) {
                bw.write(line);
                bw.newLine();
            }
        } catch (IOException ignored) {
        }
    }

    private void launchGame() {
        try {
            File userDir = getExternalFilesDir(null);
            if (userDir == null) {
                userDir = getFilesDir();
            }
            if (!userDir.exists()) {
                userDir.mkdirs();
            }
            writeIniResolution(userDir, selectedResolution);

            File activeLog = resolveLogFile();
            Os.setenv("GTASA_DATA", DATA_DIR, true);
            Os.setenv("GTASA_USER_DIR", userDir.getAbsolutePath(), true);
            Os.setenv("GTASA_LOG_FILE", activeLog.getAbsolutePath(), true);
            Os.setenv("GTASA_PORT_SELECT", "skip", true);
            Os.setenv("GTASA_RENDERER", selectedRenderer, true);
            Os.setenv("GTASA_ANDROID_RES", selectedResolution, true);
        } catch (ErrnoException e) {
            Toast.makeText(this, "Gagal set env: " + e.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra("show_fps", showFps);
        intent.putExtra("renderer", selectedRenderer);
        intent.putExtra("resolution", selectedResolution);
        startActivity(intent);
        finish();
    }

    private void showLogDialog() {
        File activeLog = resolveLogFile();
        if (activeLog == null || !activeLog.isFile()) {
            Toast.makeText(this, "Belum ada file log.", Toast.LENGTH_SHORT).show();
            return;
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new FileReader(activeLog))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
        } catch (IOException e) {
            sb.append("Gagal membaca log: ").append(e.getMessage());
        }
        String text = sb.toString();
        if (text.length() > 16000) {
            text = "... (dipotong, tampilkan akhir log) ...\n\n" + text.substring(text.length() - 16000);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COLOR_BG_TOP);
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(COLOR_TEXT);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setPadding(dp(16), dp(16), dp(16), dp(16));
        scroll.addView(tv);

        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(activeLog.getName())
            .setView(scroll)
            .setPositiveButton("Tutup", null)
            .show();
    }

    private boolean hasStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        }
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } else {
            requestPermissions(new String[] {
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            }, REQ_STORAGE_LEGACY);
        }
    }

    private boolean checkGameDataPresent() {
        File gta3Img = new File(DATA_DIR, "models/gta3.img");
        File gtaDat = new File(DATA_DIR, "data/gta.dat");
        return gta3Img.isFile() && gtaDat.isFile();
    }

    private GradientDrawable roundedRect(int fill, int stroke, int radius, int strokeWidth) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radius);
        if (strokeWidth > 0) {
            d.setStroke(strokeWidth, stroke);
        }
        return d;
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()
        );
    }
}
