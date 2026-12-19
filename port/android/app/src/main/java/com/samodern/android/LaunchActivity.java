package com.samodern.android;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.system.ErrnoException;
import android.system.Os;

import java.io.File;

public class LaunchActivity extends Activity {
    private static final String DATA_DIR = "/sdcard/GTASA-PC";
    private static final int REQ_STORAGE_LEGACY = 1001;
    private boolean launched = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        checkAndLaunch();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!launched) {
            checkAndLaunch();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_STORAGE_LEGACY && !launched) {
            checkAndLaunch();
        }
    }

    private void checkAndLaunch() {
        if (!hasStoragePermission()) {
            requestStoragePermission();
            return;
        }

        if (!checkGameDataPresent()) {
            showMissingDataDialog();
            return;
        }

        try {
            File userDir = getExternalFilesDir(null);
            if (userDir == null) {
                userDir = getFilesDir();
            }
            if (!userDir.exists()) {
                userDir.mkdirs();
            }
            Os.setenv("GTASA_DATA", DATA_DIR, true);
            Os.setenv("GTASA_USER_DIR", userDir.getAbsolutePath(), true);
        } catch (ErrnoException e) {
            showFatalDialog("Env Error", "Gagal mengatur GTASA_DATA / GTASA_USER_DIR: " + e.getMessage());
            return;
        }

        launched = true;
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    private boolean hasStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        }
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            new AlertDialog.Builder(this)
                .setTitle("Izin Akses File Diperlukan")
                .setMessage("Izinkan 'All Files Access' agar game dapat membaca data dari " + DATA_DIR)
                .setCancelable(false)
                .setPositiveButton("Buka Pengaturan", (d, w) -> {
                    Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                    intent.setData(Uri.parse("package:" + getPackageName()));
                    startActivity(intent);
                })
                .setNegativeButton("Keluar", (d, w) -> finish())
                .show();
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

    private void showMissingDataDialog() {
        showFatalDialog(
            "Data Game Tidak Ditemukan",
            "Pastikan file GTA SA PC tersedia di:\n"
                + DATA_DIR + "/models/gta3.img\n"
                + DATA_DIR + "/data/gta.dat"
        );
    }

    private void showFatalDialog(String title, String message) {
        new AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setCancelable(false)
            .setPositiveButton("Keluar", (d, w) -> finish())
            .show();
    }
}
