package com.samodern.android;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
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
import java.io.File;
import java.io.FileReader;
import java.io.IOException;

public class LaunchActivity extends Activity {
    private static final String DATA_DIR = "/sdcard/GTASA-PC";
    private static final String LOG_FILE_NAME = "sa_modern.log";
    private static final int REQ_STORAGE_LEGACY = 1001;

    private static final int COLOR_BG_TOP = Color.parseColor("#0A0D12");
    private static final int COLOR_BG_BOTTOM = Color.parseColor("#141C27");
    private static final int COLOR_CARD = Color.parseColor("#1A222E");
    private static final int COLOR_CARD_BORDER = Color.parseColor("#2A3546");
    private static final int COLOR_ACCENT = Color.parseColor("#F59E0B");
    private static final int COLOR_ACCENT_DARK = Color.parseColor("#11161E");
    private static final int COLOR_OK = Color.parseColor("#22C55E");
    private static final int COLOR_WARN = Color.parseColor("#EF4444");
    private static final int COLOR_TEXT = Color.parseColor("#F1F5F9");
    private static final int COLOR_MUTED = Color.parseColor("#94A3B8");

    private TextView permBadge;
    private TextView dataBadge;
    private TextView logBadge;
    private TextView statusHint;
    private Button primaryBtn;
    private Button logBtn;
    private File logFile;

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
        logFile = new File(DATA_DIR, LOG_FILE_NAME);
        setContentView(buildUI());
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
        root.setPadding(dp(28), dp(20), dp(28), dp(20));

        GradientDrawable bg = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { COLOR_BG_TOP, COLOR_BG_BOTTOM }
        );
        root.setBackground(bg);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.HORIZONTAL);
        container.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams containerParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        container.setLayoutParams(containerParams);

        // Left column: Branding + CTA
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setPadding(0, 0, dp(24), 0);
        LinearLayout.LayoutParams leftParams = new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.05f
        );
        left.setLayoutParams(leftParams);

        TextView pill = new TextView(this);
        pill.setText("ANDROID ARM64 • GLES2");
        pill.setTextColor(COLOR_ACCENT);
        pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        pill.setTypeface(Typeface.DEFAULT_BOLD);
        pill.setPadding(dp(12), dp(5), dp(12), dp(5));
        pill.setBackground(roundedRect(Color.parseColor("#2B2110"), COLOR_ACCENT, dp(16), dp(1)));
        LinearLayout.LayoutParams pillParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        pillParams.bottomMargin = dp(12);
        left.addView(pill, pillParams);

        TextView title = new TextView(this);
        title.setText("SA MODERN");
        title.setTextColor(COLOR_TEXT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 36);
        title.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        title.setLetterSpacing(0.05f);
        left.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("San Andreas Modern Port • Kontrol Sentuh Virtual");
        subtitle.setTextColor(COLOR_MUTED);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        subParams.topMargin = dp(4);
        subParams.bottomMargin = dp(18);
        left.addView(subtitle, subParams);

        primaryBtn = new Button(this);
        primaryBtn.setAllCaps(true);
        primaryBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        primaryBtn.setTypeface(Typeface.DEFAULT_BOLD);
        primaryBtn.setTextColor(COLOR_ACCENT_DARK);
        primaryBtn.setBackground(roundedRect(COLOR_ACCENT, COLOR_ACCENT, dp(12), 0));
        primaryBtn.setPadding(dp(24), dp(12), dp(24), dp(12));
        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(48)
        );
        left.addView(primaryBtn, btnParams);

        statusHint = new TextView(this);
        statusHint.setTextColor(COLOR_MUTED);
        statusHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        hintParams.topMargin = dp(10);
        left.addView(statusHint, hintParams);

        // Right column: Status card
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        card.setBackground(roundedRect(COLOR_CARD, COLOR_CARD_BORDER, dp(16), dp(1)));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f
        );
        card.setLayoutParams(cardParams);

        TextView cardTitle = new TextView(this);
        cardTitle.setText("STATUS SISTEM");
        cardTitle.setTextColor(COLOR_MUTED);
        cardTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        cardTitle.setTypeface(Typeface.DEFAULT_BOLD);
        cardTitle.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams ctParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        ctParams.bottomMargin = dp(10);
        card.addView(cardTitle, ctParams);

        permBadge = addStatusRow(card, "Izin File (All Files)", "Cek...");
        dataBadge = addStatusRow(card, "Data GTA SA PC", "Cek...");
        logBadge = addStatusRow(card, "Log File", "sa_modern.log");

        LinearLayout footerRow = new LinearLayout(this);
        footerRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams frParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        frParams.topMargin = dp(12);
        card.addView(footerRow, frParams);

        logBtn = new Button(this);
        logBtn.setText("Lihat Log");
        logBtn.setAllCaps(false);
        logBtn.setTextColor(COLOR_TEXT);
        logBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        logBtn.setBackground(roundedRect(Color.parseColor("#243041"), COLOR_CARD_BORDER, dp(10), dp(1)));
        logBtn.setOnClickListener(v -> showLogDialog());
        LinearLayout.LayoutParams logBtnParams = new LinearLayout.LayoutParams(
            0, dp(40), 1.0f
        );
        logBtnParams.rightMargin = dp(8);
        footerRow.addView(logBtn, logBtnParams);

        Button exitBtn = new Button(this);
        exitBtn.setText("Keluar");
        exitBtn.setAllCaps(false);
        exitBtn.setTextColor(COLOR_MUTED);
        exitBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        exitBtn.setBackground(roundedRect(Color.TRANSPARENT, COLOR_CARD_BORDER, dp(10), dp(1)));
        exitBtn.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams exitBtnParams = new LinearLayout.LayoutParams(
            0, dp(40), 0.7f
        );
        footerRow.addView(exitBtn, exitBtnParams);

        container.addView(left);
        container.addView(card);
        root.addView(container);

        return root;
    }

    private TextView addStatusRow(LinearLayout parent, String label, String initialBadge) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        rowParams.bottomMargin = dp(10);

        TextView name = new TextView(this);
        name.setText(label);
        name.setTextColor(COLOR_TEXT);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f
        );
        row.addView(name, nameParams);

        TextView badge = new TextView(this);
        badge.setText(initialBadge);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setPadding(dp(10), dp(4), dp(10), dp(4));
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

    private void launchGame() {
        try {
            File userDir = getExternalFilesDir(null);
            if (userDir == null) {
                userDir = getFilesDir();
            }
            if (!userDir.exists()) {
                userDir.mkdirs();
            }
            File activeLog = resolveLogFile();
            Os.setenv("GTASA_DATA", DATA_DIR, true);
            Os.setenv("GTASA_USER_DIR", userDir.getAbsolutePath(), true);
            Os.setenv("GTASA_LOG_FILE", activeLog.getAbsolutePath(), true);
            Os.setenv("GTASA_PORT_SELECT", "skip", true);
        } catch (ErrnoException e) {
            Toast.makeText(this, "Gagal set env: " + e.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }
        startActivity(new Intent(this, MainActivity.class));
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
        // Batasi tampilan terakhir agar dialog tetap ringan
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
