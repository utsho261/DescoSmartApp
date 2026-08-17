package com.example.descosmartapp.ui;

import android.content.Intent;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import com.example.descosmartapp.R;
import com.example.descosmartapp.db.AppDatabase;
import com.example.descosmartapp.db.DbExecutor;
import com.example.descosmartapp.db.MeterProfile;
import com.example.descosmartapp.utils.UiInsets;
import com.example.descosmartapp.worker.WorkScheduler;

public class SplashActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);
        UiInsets.applySystemBars(this);
        DbExecutor.query(() -> {
            AppDatabase db = AppDatabase.getInstance(this);
            MeterProfile active = db.meterDao().getActiveMeter();
            if (active == null) {
                MeterProfile first = db.meterDao().getFirstMeter();
                if (first != null) {
                    db.meterDao().activateMeter(first.id);
                    active = first;
                }
            }
            return active;
        }, active -> {
            if (isFinishing()) {
                return;
            }
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                Intent intent;
                if (active == null) {
                    WorkScheduler.cancelAll(this);
                    intent = new Intent(this, LoginActivity.class);
                } else {
                    WorkScheduler.scheduleAll(this);
                    intent = new Intent(this, MainActivity.class);
                }
                startActivity(intent);
                finish();
            }, 1200); // 1.2 second delay to show the branding
        });
    }
}
