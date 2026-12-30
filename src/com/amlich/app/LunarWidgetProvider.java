package com.amlich.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;

import com.amlich.core.LunarCalendar;
import com.amlich.core.LunarDate;
import com.amlich.core.NoteValidation;
import com.amlich.core.ThemePalette;

import java.util.Calendar;

/**
 * Swiss-Zen monochrome home screen widget synced with the app's true-black (#000000)
 * or paper-white (#FFFFFF) theme and daily notes.
 */
public final class LunarWidgetProvider extends AppWidgetProvider {

    @Override
    public void onEnabled(Context ctx) {
        super.onEnabled(ctx);
        updateAll(ctx);
        ReminderScheduler.scheduleMidnightWidgetUpdate(ctx);
    }

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] appWidgetIds) {
        for (int i = 0; i < appWidgetIds.length; i++) {
            updateOne(ctx, mgr, appWidgetIds[i]);
        }
        ReminderScheduler.scheduleMidnightWidgetUpdate(ctx);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        if (intent != null && ReminderScheduler.ACTION_WIDGET_REFRESH.equals(intent.getAction())) {
            updateAll(ctx);
            ReminderScheduler.scheduleMidnightWidgetUpdate(ctx);
        }
    }

    public static void updateAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        ComponentName cn = new ComponentName(ctx, LunarWidgetProvider.class);
        int[] ids = mgr.getAppWidgetIds(cn);
        for (int i = 0; i < ids.length; i++) {
            updateOne(ctx, mgr, ids[i]);
        }
    }

    private static void updateOne(Context ctx, AppWidgetManager mgr, int appWidgetId) {
        Calendar now = Calendar.getInstance();
        int dd = now.get(Calendar.DAY_OF_MONTH);
        int mm = now.get(Calendar.MONTH) + 1;
        int yy = now.get(Calendar.YEAR);
        LunarDate ld = LunarCalendar.getLunarDate(dd, mm, yy);
        String todayKey = NoteValidation.formatDateKey(dd, mm, yy);

        boolean dark = Prefs.isDarkMode(ctx);
        ThemePalette p = ThemePalette.of(dark);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_lunar);
        rv.setInt(R.id.widget_root, "setBackgroundResource",
                dark ? R.drawable.widget_bg_dark : R.drawable.widget_bg_light);

        rv.setTextViewText(R.id.widget_solar_day, dd < 10 ? "0" + dd : String.valueOf(dd));
        rv.setTextColor(R.id.widget_solar_day, p.textPrimary);

        rv.setTextViewText(R.id.widget_weekday, ld.weekdayName());
        rv.setTextColor(R.id.widget_weekday, p.textSecondary);

        rv.setTextViewText(R.id.widget_solar_month, "Tháng " + mm + ", " + yy);
        rv.setTextColor(R.id.widget_solar_month, p.textMuted);

        rv.setInt(R.id.widget_divider, "setBackgroundColor", p.border);

        String lunarText = ld.lunarDay + " tháng " + ld.lunarMonth
                + (ld.leapMonth ? " nhuận" : "") + " âm";
        rv.setTextViewText(R.id.widget_lunar, lunarText);
        rv.setTextColor(R.id.widget_lunar, p.textPrimary);

        String canChiText = LunarCalendar.getYearCanChi(ld.lunarYear)
                + ", ngày " + LunarCalendar.getDayCanChi(ld.jd);
        rv.setTextViewText(R.id.widget_canchi, canChiText);
        rv.setTextColor(R.id.widget_canchi, p.textSecondary);

        if (ld.isMung1() || ld.isRam()) {
            rv.setViewVisibility(R.id.widget_badge, View.VISIBLE);
            rv.setTextViewText(R.id.widget_badge, ld.isMung1() ? "Mùng 1" : "Rằm");
            rv.setInt(R.id.widget_badge, "setBackgroundColor", p.accentBg);
            rv.setTextColor(R.id.widget_badge, p.accentText);
        } else {
            rv.setViewVisibility(R.id.widget_badge, View.GONE);
        }

        NotesDb db = NotesDb.get(ctx);
        int pendingCount = db.countPendingForDate(todayKey);
        if (pendingCount > 0) {
            String first = db.getFirstPendingTitleForDate(todayKey);
            String label = pendingCount == 1
                    ? first
                    : first + " (+" + (pendingCount - 1) + ")";
            rv.setViewVisibility(R.id.widget_note, View.VISIBLE);
            rv.setTextViewText(R.id.widget_note, label);
            rv.setTextColor(R.id.widget_note, p.textPrimary);
        } else {
            rv.setViewVisibility(R.id.widget_note, View.GONE);
        }

        Intent open = new Intent(ctx, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        open.putExtra(ReminderScheduler.EXTRA_DATE_KEY, todayKey);
        PendingIntent pi = PendingIntent.getActivity(
                ctx,
                appWidgetId,
                open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        rv.setOnClickPendingIntent(R.id.widget_root, pi);

        mgr.updateAppWidget(appWidgetId, rv);
    }
}
