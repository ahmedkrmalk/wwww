package com.wardiyati.plus;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class ShiftCycleEngine {
    public static final String[] SHIFT_NAMES = {
        "الوردية الصباحية (06:00 - 14:00)",
        "الوردية المسائية (14:00 - 22:00)",
        "الوردية الليلية (22:00 - 06:00)",
        "راحة / إجازة"
    };

    public static final long TWO_HOURS_MS = 2L * 60L * 60L * 1000L;
    public static final long THREE_MINUTES_MS = 3L * 60L * 1000L;

    public static class ScheduledAlarmItem {
        public final int id;
        public final long triggerAtMs;
        public final String title;
        public final String body;

        public ScheduledAlarmItem(int id, long triggerAtMs, String title, String body) {
            this.id = id;
            this.triggerAtMs = triggerAtMs;
            this.title = title;
            this.body = body;
        }
    }

    public static int getShiftIndexForDayOffset(int startShiftIndex, int dayOffset) {
        int idx = (startShiftIndex + dayOffset) % 4;
        if (idx < 0) idx += 4;
        return idx;
    }

    public static long[] getShiftWindowMs(int year, int monthZeroBased, int day, int shiftIndex) {
        if (shiftIndex == 3) return null;

        Calendar startCal = Calendar.getInstance();
        startCal.set(Calendar.YEAR, year);
        startCal.set(Calendar.MONTH, monthZeroBased);
        startCal.set(Calendar.DAY_OF_MONTH, day);
        startCal.set(Calendar.SECOND, 0);
        startCal.set(Calendar.MILLISECOND, 0);

        if (shiftIndex == 0) {
            startCal.set(Calendar.HOUR_OF_DAY, 6);
            startCal.set(Calendar.MINUTE, 0);
        } else if (shiftIndex == 1) {
            startCal.set(Calendar.HOUR_OF_DAY, 14);
            startCal.set(Calendar.MINUTE, 0);
        } else {
            startCal.set(Calendar.HOUR_OF_DAY, 22);
            startCal.set(Calendar.MINUTE, 0);
        }

        long startMs = startCal.getTimeInMillis();
        long endMs = startMs + (8L * 60L * 60L * 1000L);
        return new long[]{startMs, endMs};
    }

    public static List<ScheduledAlarmItem> buildUpcomingShiftAlarms(
            int startYear, int startMonthZeroBased, int startDay, int startShiftIndex, long nowMs) {
        List<ScheduledAlarmItem> list = new ArrayList<>();

        Calendar anchor = Calendar.getInstance();
        anchor.set(Calendar.YEAR, startYear);
        anchor.set(Calendar.MONTH, startMonthZeroBased);
        anchor.set(Calendar.DAY_OF_MONTH, startDay);
        anchor.set(Calendar.HOUR_OF_DAY, 0);
        anchor.set(Calendar.MINUTE, 0);
        anchor.set(Calendar.SECOND, 0);
        anchor.set(Calendar.MILLISECOND, 0);

        int idCounter = 1000;
        for (int offset = -1; offset <= 14; offset++) {
            Calendar dCal = (Calendar) anchor.clone();
            dCal.add(Calendar.DAY_OF_MONTH, offset);

            int sIdx = getShiftIndexForDayOffset(startShiftIndex, offset);
            long[] win = getShiftWindowMs(
                    dCal.get(Calendar.YEAR),
                    dCal.get(Calendar.MONTH),
                    dCal.get(Calendar.DAY_OF_MONTH),
                    sIdx
            );
            if (win == null) continue;

            long startMs = win[0];
            long endMs = win[1];
            String shortName = (sIdx == 0) ? "الصباحية" : ((sIdx == 1) ? "المسائية" : "الليلية");

            long beforeStart2h = startMs - TWO_HOURS_MS;
            if (beforeStart2h > nowMs) {
                list.add(new ScheduledAlarmItem(
                        idCounter++,
                        beforeStart2h,
                        "الورديات بلس",
                        "باقي ساعتين على بدء الوردية " + shortName
                ));
            }

            long beforeEnd3m = endMs - THREE_MINUTES_MS;
            if (beforeEnd3m > nowMs) {
                list.add(new ScheduledAlarmItem(
                        idCounter++,
                        beforeEnd3m,
                        "الورديات بلس",
                        "باقي 3 دقائق على انتهاء الوردية " + shortName
                ));
            }
        }
        return list;
    }
}
