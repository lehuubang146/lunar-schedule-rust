package com.amlich.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Restores note alarms, midnight widget rollovers, and refreshes widget content after reboot/date changes.
 */
public final class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        ReminderScheduler.rescheduleAll(ctx);
        LunarWidgetProvider.updateAll(ctx);
    }
}
