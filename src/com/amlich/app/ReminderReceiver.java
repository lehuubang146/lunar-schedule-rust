package com.amlich.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.amlich.core.LunarCalendar;
import com.amlich.core.LunarDate;
import com.amlich.core.NoteValidation;

/**
 * Displays a clean monochrome notification when a scheduled note's date & time arrives.
 */
public final class ReminderReceiver extends BroadcastReceiver {
    public static final String CHANNEL_ID = "amlich_reminders";

    @Override
    public void onReceive(Context ctx, Intent intent) {
        long noteId = intent.getLongExtra(ReminderScheduler.EXTRA_NOTE_ID, -1L);
        if (noteId <= 0) {
            return;
        }
        NoteItem note = NotesDb.get(ctx).getById(noteId);
        if (note == null || note.done || !note.remindEnabled) {
            return;
        }

        ensureChannel(ctx);
        int[] dmy = NoteValidation.parseDateKey(note.dateKey);
        LunarDate ld = LunarCalendar.getLunarDate(dmy[0], dmy[1], dmy[2]);
        String subtitle = dmy[0] + "/" + dmy[1] + " (ÂL " + ld.lunarDay + "/" + ld.lunarMonth
                + (ld.leapMonth ? "N" : "") + ")";

        Intent openIntent = new Intent(ctx, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        openIntent.putExtra(ReminderScheduler.EXTRA_DATE_KEY, note.dateKey);
        PendingIntent contentIntent = PendingIntent.getActivity(
                ctx,
                (int) (noteId & 0x3FFFFFFF),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(ctx, CHANNEL_ID)
                : new Notification.Builder(ctx);

        builder.setSmallIcon(R.drawable.ic_notify)
                .setColor(0xFF000000)
                .setContentTitle(note.title)
                .setContentText(subtitle)
                .setContentIntent(contentIntent)
                .setAutoCancel(true);

        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.notify((int) (noteId & 0x3FFFFFFF), builder.build());
        }
        LunarWidgetProvider.updateAll(ctx);
    }

    public static void ensureChannel(Context ctx) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null || nm.getNotificationChannel(CHANNEL_ID) != null) {
                return;
            }
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    "Nhắc việc Âm Lịch",
                    NotificationManager.IMPORTANCE_HIGH
            );
            ch.setDescription("Thông báo ghi chú và việc cần làm khi tới ngày");
            nm.createNotificationChannel(ch);
        }
    }
}
