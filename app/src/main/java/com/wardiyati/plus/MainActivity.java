package com.wardiyati.plus;

import android.Manifest;
import android.app.AlarmManager;
import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {
    private SharedPreferences prefs;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    private TextView tvCurrentClock;
    private LinearLayout layoutActiveAlert;
    private TextView tvAlertTitle;
    private TextView tvAlertBody;
    private Button btnStopAlarm;

    private TextView tvShiftStatusBadge;
    private TextView tvShiftMainTitle;
    private TextView tvShiftDetails;
    private TextView tvNextScheduledAlert;

    private Spinner spTodayShift;
    private Button btnPickStartDate;
    private Button btnSaveCycle;

    private SeekBar seekBreakMinutes;
    private TextView tvSelectedBreakMinutes;
    private TextView tvBreakCountdown;
    private Button btnMinusMinute;
    private Button btnPlusMinute;
    private Button btnStartBreak;
    private Button btnCancelBreak;

    private int selectedYear;
    private int selectedMonth;
    private int selectedDay;
    private int selectedBreakMinutes = 15;

    private final Runnable tickerRunnable = new Runnable() {
        @Override
        public void run() {
            refreshLiveStatus();
            uiHandler.postDelayed(this, 1000L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = getSharedPreferences(AlarmScheduler.PREFS_NAME, Context.MODE_PRIVATE);
        AlarmAlertService.ensureChannel(this);

        bindViews();
        initCycleInputs();
        initBreakControls();
        requestEssentialPermissions();
        refreshLiveStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        uiHandler.removeCallbacks(tickerRunnable);
        uiHandler.post(tickerRunnable);
        AlarmScheduler.syncShiftAlarms(this);
    }

    @Override
    protected void onPause() {
        super.onPause();
        uiHandler.removeCallbacks(tickerRunnable);
    }

    private void bindViews() {
        tvCurrentClock = findViewById(R.id.tvCurrentClock);
        layoutActiveAlert = findViewById(R.id.layoutActiveAlert);
        tvAlertTitle = findViewById(R.id.tvAlertTitle);
        tvAlertBody = findViewById(R.id.tvAlertBody);
        btnStopAlarm = findViewById(R.id.btnStopAlarm);

        tvShiftStatusBadge = findViewById(R.id.tvShiftStatusBadge);
        tvShiftMainTitle = findViewById(R.id.tvShiftMainTitle);
        tvShiftDetails = findViewById(R.id.tvShiftDetails);
        tvNextScheduledAlert = findViewById(R.id.tvNextScheduledAlert);

        spTodayShift = findViewById(R.id.spTodayShift);
        btnPickStartDate = findViewById(R.id.btnPickStartDate);
        btnSaveCycle = findViewById(R.id.btnSaveCycle);

        seekBreakMinutes = findViewById(R.id.seekBreakMinutes);
        tvSelectedBreakMinutes = findViewById(R.id.tvSelectedBreakMinutes);
        tvBreakCountdown = findViewById(R.id.tvBreakCountdown);
        btnMinusMinute = findViewById(R.id.btnMinusMinute);
        btnPlusMinute = findViewById(R.id.btnPlusMinute);
        btnStartBreak = findViewById(R.id.btnStartBreak);
        btnCancelBreak = findViewById(R.id.btnCancelBreak);

        Button btnPermissions = findViewById(R.id.btnPermissions);
        Button btnTestAlert = findViewById(R.id.btnTestAlert);

        btnPermissions.setOnClickListener(v -> requestEssentialPermissions());
        btnStopAlarm.setOnClickListener(v -> {
            AlarmAlertService.stopActiveAlarm(MainActivity.this);
            refreshLiveStatus();
        });

        btnTestAlert.setOnClickListener(v -> {
            Intent testIntent = new Intent(MainActivity.this, AlarmAlertService.class);
            testIntent.putExtra("id", 9999);
            testIntent.putExtra("title", "اختبار الورديات بلس");
            testIntent.putExtra("body", "نغمة مرتفعة وهزاز مستمر حتى الإيقاف أو مرور دقيقتين");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(testIntent);
            } else {
                startService(testIntent);
            }
            refreshLiveStatus();
        });
    }

    private void initCycleInputs() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                ShiftCycleEngine.SHIFT_NAMES
        );
        spTodayShift.setAdapter(adapter);

        Calendar nowCal = Calendar.getInstance();
        selectedYear = prefs.getInt("cycle_year", nowCal.get(Calendar.YEAR));
        selectedMonth = prefs.getInt("cycle_month", nowCal.get(Calendar.MONTH));
        selectedDay = prefs.getInt("cycle_day", nowCal.get(Calendar.DAY_OF_MONTH));
        int savedShift = prefs.getInt("cycle_shift_idx", 0);
        spTodayShift.setSelection(Math.max(0, Math.min(3, savedShift)));

        updateDateButtonLabel();

        btnPickStartDate.setOnClickListener(v -> {
            DatePickerDialog dpd = new DatePickerDialog(
                    MainActivity.this,
                    (view, year, month, dayOfMonth) -> {
                        selectedYear = year;
                        selectedMonth = month;
                        selectedDay = dayOfMonth;
                        updateDateButtonLabel();
                    },
                    selectedYear,
                    selectedMonth,
                    selectedDay
            );
            dpd.show();
        });

        btnSaveCycle.setOnClickListener(v -> {
            int chosenShift = spTodayShift.getSelectedItemPosition();
            prefs.edit()
                    .putBoolean("cycle_configured", true)
                    .putInt("cycle_year", selectedYear)
                    .putInt("cycle_month", selectedMonth)
                    .putInt("cycle_day", selectedDay)
                    .putInt("cycle_shift_idx", chosenShift)
                    .apply();

            AlarmScheduler.syncShiftAlarms(MainActivity.this);
            Toast.makeText(MainActivity.this, "تم بدء الحساب وجدولة التنبيهات بنجاح", Toast.LENGTH_SHORT).show();
            refreshLiveStatus();
        });
    }

    private void updateDateButtonLabel() {
        Calendar c = Calendar.getInstance();
        c.set(selectedYear, selectedMonth, selectedDay);
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        btnPickStartDate.setText(sdf.format(c.getTime()));
    }

    private void initBreakControls() {
        selectedBreakMinutes = prefs.getInt("break_minutes", 15);
        if (selectedBreakMinutes < 1) selectedBreakMinutes = 1;
        if (selectedBreakMinutes > 120) selectedBreakMinutes = 120;

        seekBreakMinutes.setMax(119);
        setBreakMinutesValue(selectedBreakMinutes);

        seekBreakMinutes.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int mins = progress + 1;
                selectedBreakMinutes = mins;
                tvSelectedBreakMinutes.setText(mins + " دقيقة");
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                prefs.edit().putInt("break_minutes", selectedBreakMinutes).apply();
            }
        });

        btnMinusMinute.setOnClickListener(v -> {
            setBreakMinutesValue(selectedBreakMinutes - 1);
            prefs.edit().putInt("break_minutes", selectedBreakMinutes).apply();
        });

        btnPlusMinute.setOnClickListener(v -> {
            setBreakMinutesValue(selectedBreakMinutes + 1);
            prefs.edit().putInt("break_minutes", selectedBreakMinutes).apply();
        });

        btnStartBreak.setOnClickListener(v -> {
            long endMs = System.currentTimeMillis() + (selectedBreakMinutes * 60L * 1000L);
            prefs.edit()
                    .putInt("break_minutes", selectedBreakMinutes)
                    .putLong("break_end_ms", endMs)
                    .apply();
            AlarmScheduler.scheduleBreakAlarms(MainActivity.this, endMs, selectedBreakMinutes);
            Toast.makeText(MainActivity.this, "بدأ البريك (" + selectedBreakMinutes + " دقيقة)", Toast.LENGTH_SHORT).show();
            refreshLiveStatus();
        });

        btnCancelBreak.setOnClickListener(v -> {
            prefs.edit().putLong("break_end_ms", 0L).apply();
            AlarmScheduler.cancelBreakAlarms(MainActivity.this);
            Toast.makeText(MainActivity.this, "تم إلغاء البريك", Toast.LENGTH_SHORT).show();
            refreshLiveStatus();
        });
    }

    private void setBreakMinutesValue(int mins) {
        if (mins < 1) mins = 1;
        if (mins > 120) mins = 120;
        selectedBreakMinutes = mins;
        seekBreakMinutes.setProgress(mins - 1);
        tvSelectedBreakMinutes.setText(mins + " دقيقة");
    }

    private void refreshLiveStatus() {
        long now = System.currentTimeMillis();
        SimpleDateFormat timeFmt = new SimpleDateFormat("hh:mm:ss a", Locale.getDefault());
        tvCurrentClock.setText(timeFmt.format(new Date(now)));

        boolean ringing = prefs.getBoolean("alert_ringing", false);
        if (ringing) {
            layoutActiveAlert.setVisibility(View.VISIBLE);
            tvAlertTitle.setText(prefs.getString("alert_title", "تنبيه نشط!"));
            tvAlertBody.setText(prefs.getString("alert_body", "نغمة مرتفعة وهزاز مستمر"));
        } else {
            layoutActiveAlert.setVisibility(View.GONE);
        }

        if (!prefs.getBoolean("cycle_configured", false)) {
            tvShiftStatusBadge.setText("بانتظار التفعيل");
            tvShiftMainTitle.setText("لم يتم تحديد بداية الدورة بعد");
            tvShiftDetails.setText("اختار بداية الدورة أو شغال إيه النهارده ليبدأ الحساب");
            tvNextScheduledAlert.setText("التنبيه القادم: --");
        } else {
            int y = prefs.getInt("cycle_year", 2026);
            int m = prefs.getInt("cycle_month", 11);
            int d = prefs.getInt("cycle_day", 4);
            int sIdx = prefs.getInt("cycle_shift_idx", 0);

            Calendar anchor = Calendar.getInstance();
            anchor.set(y, m, d, 0, 0, 0);
            anchor.set(Calendar.MILLISECOND, 0);

            Calendar todayCal = Calendar.getInstance();
            todayCal.set(Calendar.HOUR_OF_DAY, 0);
            todayCal.set(Calendar.MINUTE, 0);
            todayCal.set(Calendar.SECOND, 0);
            todayCal.set(Calendar.MILLISECOND, 0);

            long diffDays = Math.round((todayCal.getTimeInMillis() - anchor.getTimeInMillis()) / 86400000.0);
            int todayShiftIdx = ShiftCycleEngine.getShiftIndexForDayOffset(sIdx, (int) diffDays);

            tvShiftStatusBadge.setText("الدورة مفعلة");
            tvShiftMainTitle.setText(ShiftCycleEngine.SHIFT_NAMES[todayShiftIdx]);

            long[] win = ShiftCycleEngine.getShiftWindowMs(
                    todayCal.get(Calendar.YEAR),
                    todayCal.get(Calendar.MONTH),
                    todayCal.get(Calendar.DAY_OF_MONTH),
                    todayShiftIdx
            );
            if (win == null) {
                tvShiftDetails.setText("اليوم راحة / إجازة حسب الدورة المحددة");
            } else {
                long remMs = win[1] - now;
                if (now < win[0]) {
                    tvShiftDetails.setText("لم تبدأ وردية اليوم بعد — تبدأ الساعة 06:00 / 14:00 / 22:00");
                } else if (remMs > 0) {
                    long totalSecs = remMs / 1000L;
                    long hrs = totalSecs / 3600L;
                    long mins = (totalSecs % 3600L) / 60L;
                    long secs = totalSecs % 60L;
                    tvShiftDetails.setText(String.format(Locale.US, "متبقي على نهاية الوردية: %02d:%02d:%02d", hrs, mins, secs));
                } else {
                    tvShiftDetails.setText("انتهت وردية اليوم المسجلة");
                }
            }

            java.util.List<ShiftCycleEngine.ScheduledAlarmItem> upcoming =
                    ShiftCycleEngine.buildUpcomingShiftAlarms(y, m, d, sIdx, now);
            if (upcoming.isEmpty()) {
                tvNextScheduledAlert.setText("التنبيه القادم: لا توجد تنبيهات مجدولة");
            } else {
                ShiftCycleEngine.ScheduledAlarmItem next = upcoming.get(0);
                SimpleDateFormat dtFmt = new SimpleDateFormat("yyyy-MM-dd hh:mm a", Locale.getDefault());
                tvNextScheduledAlert.setText("التنبيه القادم: " + next.body + " (" + dtFmt.format(new Date(next.triggerAtMs)) + ")");
            }
        }

        long breakEndMs = prefs.getLong("break_end_ms", 0L);
        if (breakEndMs > now) {
            long remSec = (breakEndMs - now) / 1000L;
            long mm = remSec / 60L;
            long ss = remSec % 60L;
            tvBreakCountdown.setText(String.format(Locale.US, "متبقي في البريك: %02d:%02d", mm, ss));
        } else {
            if (breakEndMs > 0L) {
                prefs.edit().putLong("break_end_ms", 0L).apply();
            }
            tvBreakCountdown.setText("البريك غير نشط");
        }
    }

    private void requestEssentialPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS}, 201);
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            if (am != null && !am.canScheduleExactAlarms()) {
                try {
                    Intent i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
                    i.setData(Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                } catch (Exception ignored) {}
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) {
                    Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                    i.setData(Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                }
            } catch (Exception ignored) {}
        }
    }
}
