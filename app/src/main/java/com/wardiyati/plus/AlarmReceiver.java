package com.wardiyati.plus;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        AlarmAlertService.ensureChannel(context);

        int id = intent != null ? intent.getIntExtra("id", 5001) : 5001;
        String title = (intent != null && intent.getStringExtra("title") != null)
                ? intent.getStringExtra("title") : "الورديات بلس";
        String body = (intent != null && intent.getStringExtra("body") != null)
                ? intent.getStringExtra("body") : "تنبيه الوردية";

        Intent svcIntent = new Intent(context, AlarmAlertService.class);
        svcIntent.putExtra("id", id);
        svcIntent.putExtra("title", title);
        svcIntent.putExtra("body", body);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                context.startForegroundService(svcIntent);
            } catch (Exception e) {
                context.startService(svcIntent);
            }
        } else {
            context.startService(svcIntent);
        }

        Intent ringActivity = new Intent(context, AlarmRingActivity.class);
        ringActivity.putExtra("title", title);
        ringActivity.putExtra("body", body);
        ringActivity.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        try {
            context.startActivity(ringActivity);
        } catch (Exception ignored) {}

        AlarmScheduler.syncShiftAlarms(context);
    }
}
