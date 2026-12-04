package com.wardiyati.plus;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent != null ? intent.getAction() : null;
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || "android.intent.action.QUICKBOOT_POWERON".equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            AlarmAlertService.ensureChannel(context);
            AlarmScheduler.syncShiftAlarms(context);

            SharedPreferences prefs = context.getSharedPreferences(AlarmScheduler.PREFS_NAME, Context.MODE_PRIVATE);
            long breakEndMs = prefs.getLong("break_end_ms", 0L);
            int breakMins = prefs.getInt("break_minutes", 15);
            if (breakEndMs > System.currentTimeMillis()) {
                AlarmScheduler.scheduleBreakAlarms(context, breakEndMs, breakMins);
            }
        }
    }
}
