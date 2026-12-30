package com.amlich.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

/**
 * Minimal SharedPreferences wrapper for theme preference.
 * Defaults to system dark/light mode until the user explicitly toggles it.
 */
public final class Prefs {
    private static final String FILE = "amlich_prefs";
    private static final String KEY_DARK_MODE = "dark_mode";
    private static final String KEY_LAST_UPDATE_CHECK = "last_update_check_ms";
    private static final String KEY_SKIPPED_TAG = "skipped_update_tag";
    private static final long UPDATE_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L;

    private Prefs() {
    }

    public static boolean isDarkMode(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE);
        if (sp.contains(KEY_DARK_MODE)) {
            return sp.getBoolean(KEY_DARK_MODE, true);
        }
        int uiMode = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        // Default to true black dark mode if system mode is dark or undefined
        return uiMode != Configuration.UI_MODE_NIGHT_NO;
    }

    public static void setDarkMode(Context ctx, boolean dark) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_DARK_MODE, dark)
                .apply();
    }

    public static boolean shouldAutoCheckUpdate(Context ctx) {
        long last = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
                .getLong(KEY_LAST_UPDATE_CHECK, 0L);
        return (System.currentTimeMillis() - last) >= UPDATE_CHECK_INTERVAL_MS;
    }

    public static void markUpdateChecked(Context ctx) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LAST_UPDATE_CHECK, System.currentTimeMillis())
                .apply();
    }

    public static String getSkippedVersion(Context ctx) {
        return ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
                .getString(KEY_SKIPPED_TAG, "");
    }

    public static void setSkippedVersion(Context ctx, String tag) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SKIPPED_TAG, tag == null ? "" : tag)
                .apply();
    }
}
