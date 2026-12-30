package com.amlich.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.amlich.core.ThemePalette;
import com.amlich.core.UpdateLogic;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Lightweight zero-dependency GitHub Releases updater.
 * Checks /releases/latest on a background thread (auto-throttled to 24h) and
 * downloads + launches Android's native Package Installer in-place.
 */
public final class UpdateChecker {
    private static final int CONNECT_TIMEOUT_MS = 6000;
    private static final int READ_TIMEOUT_MS = 10000;
    private static final int MAX_REDIRECTS = 5;
    private static volatile boolean checkInFlight = false;

    public interface Callback {
        void onResult(UpdateLogic.ReleaseInfo availableUpdate, String errorMessage);
    }

    private UpdateChecker() {
    }

    public static String getCurrentVersion(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return pi.versionName != null ? pi.versionName : "0.0.0";
        } catch (Exception e) {
            return "0.0.0";
        }
    }

    public static void checkAsync(Context ctx, boolean force, Callback cb) {
        if (!force && !Prefs.shouldAutoCheckUpdate(ctx)) {
            return;
        }
        if (checkInFlight) {
            return;
        }
        checkInFlight = true;
        final Context appCtx = ctx.getApplicationContext();
        final String currentVersion = getCurrentVersion(appCtx);
        final Handler main = new Handler(Looper.getMainLooper());

        new Thread(() -> {
            UpdateLogic.ReleaseInfo found = null;
            String err = null;
            try {
                String json = fetchText(UpdateLogic.LATEST_RELEASE_API);
                Prefs.markUpdateChecked(appCtx);
                UpdateLogic.ReleaseInfo info = UpdateLogic.parseLatestReleaseJson(json);
                if (info != null && UpdateLogic.isNewerVersion(info.tagName, currentVersion)) {
                    found = info;
                }
            } catch (Exception e) {
                err = e.getMessage() != null ? e.getMessage() : "Lỗi kết nối";
            } finally {
                checkInFlight = false;
            }
            final UpdateLogic.ReleaseInfo finalFound = found;
            final String finalErr = err;
            main.post(() -> cb.onResult(finalFound, finalErr));
        }, "amlich-update-check").start();
    }

    public static void showUpdateDialog(Activity activity, UpdateLogic.ReleaseInfo info, boolean darkMode) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        ThemePalette p = ThemePalette.of(darkMode);
        int dialogTheme = darkMode
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;

        String sizeStr = UpdateLogic.formatSize(info.apkSize);
        StringBuilder msg = new StringBuilder();
        msg.append("Phiên bản mới: ").append(info.tagName);
        if (!sizeStr.isEmpty()) {
            msg.append(" (").append(sizeStr).append(")");
        }
        msg.append("\nHiện tại: v").append(getCurrentVersion(activity));
        if (!info.notes.isEmpty()) {
            String trimmed = info.notes.trim();
            if (trimmed.length() > 600) {
                trimmed = trimmed.substring(0, 600) + "…";
            }
            msg.append("\n\n").append(trimmed);
        }

        AlertDialog dialog = new AlertDialog.Builder(activity, dialogTheme)
                .setTitle("Có bản cập nhật mới")
                .setMessage(msg.toString())
                .setPositiveButton("Cập nhật ngay", (d, w) -> downloadAndInstall(activity, info, darkMode))
                .setNegativeButton("Để sau", (d, w) -> Prefs.setSkippedVersion(activity, info.tagName))
                .create();
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().getDecorView().setBackgroundColor(p.surface);
        }
    }

    public static void downloadAndInstall(Activity activity, UpdateLogic.ReleaseInfo info, boolean darkMode) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        if (Build.VERSION.SDK_INT >= 26 && !activity.getPackageManager().canRequestPackageInstalls()) {
            int dialogTheme = darkMode
                    ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                    : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
            new AlertDialog.Builder(activity, dialogTheme)
                    .setTitle("Cấp quyền cài đặt")
                    .setMessage("Android cần bạn bật quyền \"Cho phép từ nguồn này\" cho Âm Lịch để tự cập nhật trực tiếp trong app.")
                    .setPositiveButton("Mở cài đặt", (d, w) -> {
                        Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
                        intent.setData(Uri.parse("package:" + activity.getPackageName()));
                        activity.startActivity(intent);
                    })
                    .setNegativeButton("Đóng", null)
                    .show();
            return;
        }

        ThemePalette p = ThemePalette.of(darkMode);
        int dialogTheme = darkMode
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        float density = activity.getResources().getDisplayMetrics().density;
        int pad = Math.round(18 * density);

        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad, pad, pad);

        TextView tvStatus = new TextView(activity);
        tvStatus.setText("Đang tải " + info.tagName + "…");
        tvStatus.setTextColor(p.textPrimary);
        tvStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        box.addView(tvStatus);

        ProgressBar bar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setIndeterminate(info.apkSize <= 0);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        barLp.topMargin = Math.round(12 * density);
        box.addView(bar, barLp);

        AlertDialog progressDlg = new AlertDialog.Builder(activity, dialogTheme)
                .setTitle("Đang cập nhật")
                .setView(box)
                .setCancelable(false)
                .create();
        progressDlg.show();

        final Context appCtx = activity.getApplicationContext();
        final Handler main = new Handler(Looper.getMainLooper());

        new Thread(() -> {
            File target = ApkFileProvider.getUpdateFile(appCtx);
            HttpURLConnection conn = null;
            try {
                if (target.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    target.delete();
                }
                conn = openWithRedirects(info.apkUrl, "application/octet-stream");
                long total = conn.getContentLengthLong();
                if (total <= 0) {
                    total = info.apkSize;
                }
                final long expectedTotal = total;

                try (InputStream in = new BufferedInputStream(conn.getInputStream());
                     FileOutputStream out = new FileOutputStream(target)) {
                    byte[] buf = new byte[8192];
                    long readTotal = 0;
                    int lastPct = -1;
                    int n;
                    while ((n = in.read(buf)) >= 0) {
                        out.write(buf, 0, n);
                        readTotal += n;
                        if (expectedTotal > 0) {
                            int pct = (int) Math.min(100L, (readTotal * 100L) / expectedTotal);
                            if (pct != lastPct) {
                                lastPct = pct;
                                final int fpct = pct;
                                final String detail = UpdateLogic.formatSize(readTotal)
                                        + " / " + UpdateLogic.formatSize(expectedTotal);
                                main.post(() -> {
                                    bar.setIndeterminate(false);
                                    bar.setProgress(fpct);
                                    tvStatus.setText("Đang tải " + fpct + "% (" + detail + ")");
                                });
                            }
                        }
                    }
                    out.flush();
                }
                if (target.length() <= 0 || (info.apkSize > 0 && target.length() != info.apkSize)) {
                    throw new IOException("Tệp tải về chưa đầy đủ");
                }
                main.post(() -> {
                    dismissSafely(progressDlg);
                    launchInstaller(activity);
                });
            } catch (Exception e) {
                if (target.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    target.delete();
                }
                final String msg = e.getMessage() != null ? e.getMessage() : "Tải cập nhật thất bại";
                main.post(() -> {
                    dismissSafely(progressDlg);
                    if (!activity.isFinishing() && !activity.isDestroyed()) {
                        Toast.makeText(activity, "Lỗi cập nhật: " + msg, Toast.LENGTH_LONG).show();
                    }
                });
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        }, "amlich-apk-download").start();
    }

    private static void launchInstaller(Activity activity) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(ApkFileProvider.UPDATE_URI, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            activity.startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(activity, "Không mở được trình cài đặt APK", Toast.LENGTH_LONG).show();
        }
    }

    private static void dismissSafely(AlertDialog dlg) {
        try {
            if (dlg != null && dlg.isShowing()) {
                dlg.dismiss();
            }
        } catch (Exception ignored) {
        }
    }

    private static String fetchText(String urlStr) throws IOException {
        HttpURLConnection conn = openWithRedirects(urlStr, "application/vnd.github+json");
        try (InputStream in = conn.getInputStream();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) >= 0) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            conn.disconnect();
        }
    }

    private static HttpURLConnection openWithRedirects(String initialUrl, String accept) throws IOException {
        String current = initialUrl;
        for (int i = 0; i <= MAX_REDIRECTS; i++) {
            URL url = new URL(current);
            if (!"https".equalsIgnoreCase(url.getProtocol())) {
                throw new IOException("Chỉ cho phép tải qua HTTPS");
            }
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestProperty("Accept", accept);
            conn.setRequestProperty("User-Agent", "AmLich-Android-Updater");
            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_MOVED_PERM
                    || code == HttpURLConnection.HTTP_MOVED_TEMP
                    || code == HttpURLConnection.HTTP_SEE_OTHER
                    || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null || loc.isEmpty()) {
                    throw new IOException("Redirect thiếu Location");
                }
                current = new URL(url, loc).toString();
                continue;
            }
            if (code < 200 || code >= 300) {
                conn.disconnect();
                throw new IOException("HTTP " + code);
            }
            return conn;
        }
        throw new IOException("Quá nhiều lần chuyển hướng");
    }
}
