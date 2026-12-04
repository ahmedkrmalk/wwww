package com.wardiyati.plus;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.List;

public class AlarmScheduler {
    public static final String PREFS_NAME = "wardiyati_plus_prefs";
    public static final String KEY_SCHEDULED_JSON = "scheduled_alarms_json";

    public static final int BREAK_WARN_3M_ID = 9101;
    public static final int BREAK_END_ID = 9102;

    public static void syncShiftAlarms(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        cancelPreviousShiftAlarms(context, prefs);

        if (!prefs.getBoolean("cycle_configured", false)) {
            prefs.edit().putString(KEY_SCHEDULED_JSON, "[]").apply();
            return;
        }

        int y = prefs.getInt("cycle_year", 2026);
        int m = prefs.getInt("cycle_month", 11);
        int d = prefs.getInt("cycle_day", 4);
        int sIdx = prefs.getInt("cycle_shift_idx", 0);

        long now = System.currentTimeMillis();
        List<ShiftCycleEngine.ScheduledAlarmItem> items =
                ShiftCycleEngine.buildUpcomingShiftAlarms(y, m, d, sIdx, now);

        JSONArray arr = new JSONArray();
        for (ShiftCycleEngine.ScheduledAlarmItem item : items) {
            scheduleExactAlarm(context, item.id, item.triggerAtMs, item.title, item.body);
            try {
                JSONObject obj = new JSONObject();
                obj.put("id", item.id);
                obj.put("time", item.triggerAtMs);
                obj.put("title", item.title);
                obj.put("body", item.body);
                arr.put(obj);
            } catch (Exception ignored) {}
        }

        prefs.edit().putString(KEY_SCHEDULED_JSON, arr.toString()).apply();
    }

    public static void scheduleBreakAlarms(Context context, long breakEndMs, int minutes) {
        cancelBreakAlarms(context);
        long now = System.currentTimeMillis();

        long warnAt = breakEndMs - ShiftCycleEngine.THREE_MINUTES_MS;
        if (warnAt > now) {
            scheduleExactAlarm(
                    context,
                    BREAK_WARN_3M_ID,
                    warnAt,
                    "الورديات بلس - البريك",
                    "باقي 3 دقائق على انتهاء البريك"
            );
        }

        if (breakEndMs > now) {
            scheduleExactAlarm(
                    context,
                    BREAK_END_ID,
                    breakEndMs,
                    "الورديات بلس - انتهى البريك",
                    "انتهت مدة البريك المحددة (" + minutes + " دقيقة)"
            );
        }
    }

    public static void cancelBreakAlarms(Context context) {
        cancelAlarmById(context, BREAK_WARN_3M_ID);
        cancelAlarmById(context, BREAK_END_ID);
    }

    private static void cancelPreviousShiftAlarms(Context context, SharedPreferences prefs) {
        try {
            String raw = prefs.getString(KEY_SCHEDULED_JSON, "[]");
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                cancelAlarmById(context, obj.getInt("id"));
            }
        } catch (Exception ignored) {}
    }

    public static void cancelAlarmById(Context context, int id) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent intent = new Intent(context, AlarmReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(
                context, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        am.cancel(pi);
    }

    public static void scheduleExactAlarm(Context context, int id, long triggerAtMs, String title, String body) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        Intent intent = new Intent(context, AlarmReceiver.class);
        intent.putExtra("id", id);
        intent.putExtra("title", title);
        intent.putExtra("body", body);

        PendingIntent pi = PendingIntent.getBroadcast(
                context, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent showIntent = new Intent(context, MainActivity.class);
        showIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent showPi = PendingIntent.getActivity(
                context, id + 60000, showIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                AlarmManager.AlarmClockInfo info = new AlarmManager.AlarmClockInfo(triggerAtMs, showPi);
                am.setAlarmClock(info, pi);
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi);
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, triggerAtMs, pi);
            }
        } catch (SecurityException se) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi);
            } else {
                am.set(AlarmManager.RTC_WAKEUP, triggerAtMs, pi);
            }
        }
    }
}
