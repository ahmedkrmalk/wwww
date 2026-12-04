package com.wardiyati.plus;

import android.os.Build;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

public class AlarmRingActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                            | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            );
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        setContentView(R.layout.activity_alarm_ring);

        String title = getIntent().getStringExtra("title");
        String body = getIntent().getStringExtra("body");

        TextView tvTitle = findViewById(R.id.tvRingTitle);
        TextView tvBody = findViewById(R.id.tvRingBody);
        Button btnStop = findViewById(R.id.btnDismissRing);

        if (title != null && !title.isEmpty()) tvTitle.setText(title);
        if (body != null && !body.isEmpty()) tvBody.setText(body);

        btnStop.setOnClickListener(v -> {
            AlarmAlertService.stopActiveAlarm(AlarmRingActivity.this);
            finish();
        });
    }
}
