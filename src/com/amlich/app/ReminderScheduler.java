package com.amlich.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.amlich.core.NoteValidation;

import java.util.Calendar;
import java.util.List;

/**
 * Schedules local alarms for note reminders and midnight widget rollovers.
 * Falls back gracefully to inexact alarms when exact alarm permission is denied on API 31+.
 */
public final class ReminderScheduler {
    public static final String EXTRA_NOTE_ID = "extra_note_id";
    public static final String EXTRA_DATE_KEY = "extra_date_key";
    public static final String ACTION_WIDGET_REFRESH = "com.amlich.app.ACTION_WIDGET_REFRESH";

    private static final int MIDNIGHT_REQ_CODE = 0x70000001;

    private ReminderScheduler() {
    }

    public static void scheduleNote(Context ctx, NoteItem note) {
        if (note == null || note.done || !note.remindEnabled) {
            if (note != null) {
                cancelNote(ctx, note.id);
            }
            return;
        }
        long triggerAt = computeTriggerMillis(note.dateKey, note.remindHour, note.remindMinute);
        if (triggerAt <= System.currentTimeMillis()) {
            // Already past; do not fire a stale alarm retroactively.
            return;
        }
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return;
        }
        PendingIntent pi = notePendingIntent(ctx, note.id, note.dateKey);
        scheduleRtcWakeup(am, triggerAt, pi);
    }

    public static void cancelNote(Context ctx, long noteId) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return;
        }
        Intent intent = new Intent(ctx, ReminderReceiver.class);
        int flags = PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getBroadcast(ctx, requestCodeForNote(noteId), intent, flags);
        if (pi != null) {
            am.cancel(pi);
            pi.cancel();
        }
    }

    public static void rescheduleAll(Context ctx) {
        List<NoteItem> pending = NotesDb.get(ctx).getAllPendingReminders();
        for (int i = 0; i < pending.size(); i++) {
            scheduleNote(ctx, pending.get(i));
        }
        scheduleMidnightWidgetUpdate(ctx);
    }

    public static void scheduleMidnightWidgetUpdate(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return;
        }
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, 1);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 5);
        cal.set(Calendar.MILLISECOND, 0);

        Intent intent = new Intent(ctx, LunarWidgetProvider.class);
        intent.setAction(ACTION_WIDGET_REFRESH);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getBroadcast(ctx, MIDNIGHT_REQ_CODE, intent, flags);
        scheduleRtcWakeup(am, cal.getTimeInMillis(), pi);
    }

    private static void scheduleRtcWakeup(AlarmManager am, long triggerAt, PendingIntent pi) {
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
                    return;
                }
            } catch (SecurityException ignored) {
                // Fall through to inexact idle-safe alarm.
            }
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
        } else if (Build.VERSION.SDK_INT >= 23) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
        } else {
            am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi);
        }
    }

    private static PendingIntent notePendingIntent(Context ctx, long noteId, String dateKey) {
        Intent intent = new Intent(ctx, ReminderReceiver.class);
        intent.putExtra(EXTRA_NOTE_ID, noteId);
        intent.putExtra(EXTRA_DATE_KEY, dateKey);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(ctx, requestCodeForNote(noteId), intent, flags);
    }

    private static int requestCodeForNote(long noteId) {
        return (int) (noteId & 0x3FFFFFFF);
    }

    private static long computeTriggerMillis(String dateKey, int hour, int minute) {
        int[] dmy = NoteValidation.parseDateKey(dateKey);
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.YEAR, dmy[2]);
        cal.set(Calendar.MONTH, dmy[1] - 1);
        cal.set(Calendar.DAY_OF_MONTH, dmy[0]);
        cal.set(Calendar.HOUR_OF_DAY, hour);
        cal.set(Calendar.MINUTE, minute);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }
}
