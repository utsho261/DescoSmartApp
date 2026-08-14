package com.example.descosmartapp.worker;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import com.example.descosmartapp.db.AppDatabase;
import com.example.descosmartapp.db.MeterProfile;
import com.example.descosmartapp.model.BalanceResponse;
import com.example.descosmartapp.service.DescoService;
import java.util.List;
import java.util.Locale;

public class BalanceCheckWorker extends Worker {
    private static final String TAG = "BalanceCheckWorker";
    private static final String ALERT_STATE = "balance_alert_state";

    public BalanceCheckWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    // DESIGN PATTERN: TEMPLATE METHOD (WorkManager job lifecycle)
    // Why: Worker/WorkManager controls when the job runs and calls this overridden doWork() hook for the task-specific algorithm.
    @NonNull @Override public Result doWork() {
        getApplicationContext().getSharedPreferences(ALERT_STATE, android.content.Context.MODE_PRIVATE).edit().clear().apply();
        boolean scheduleNext = false;
        try {
            List<MeterProfile> meters = AppDatabase.getInstance(getApplicationContext()).meterDao().getAllMeters();
            if (meters == null || meters.isEmpty()) {
                WorkScheduler.cancelAll(getApplicationContext());
                return Result.success();
            }
            scheduleNext = true;
            for (MeterProfile meter : meters) {
                if (isStopped()) {
                    Log.w(TAG, "Worker stopped by system before finishing all meters");
                    break;
                }
                try {
                    checkMeter(meter);
                } catch (Exception e) {
                    Log.e(TAG, "Error checking meter: " + meter.accountNo, e);
                }
            }
            return Result.success();
        } catch (Exception error) {
            Log.e(TAG, "Worker failed", error);
            return Result.retry();
        } finally {
            if (scheduleNext && !isStopped()) {
                WorkScheduler.scheduleNextFromWorker(getApplicationContext());
            }
        }
    }

    private void checkMeter(MeterProfile meter) {
        if (meter == null || meter.accountNo == null || meter.accountNo.trim().isEmpty()) {
            return;
        }
        BalanceResponse.Balance balanceData = DescoService.getInstance().fetchBalanceBlocking(meter.accountNo.trim());
        if (balanceData == null) {
            Log.w(TAG, "No balance data for meter id=" + meter.id);
            return;
        }
        boolean low = DescoService.showAlert(balanceData.balance, meter.lowBalanceThreshold);
        SharedPreferences preferences = getApplicationContext().getSharedPreferences(ALERT_STATE, Context.MODE_PRIVATE);
        String stateKey = "low_" + meter.id;
        boolean wasLow = preferences.getBoolean(stateKey, false);
        if (!low) {
            if (wasLow) {
                preferences.edit().putBoolean(stateKey, false).apply();
            }
            return;
        }
        if (wasLow) {
            return;
        }
        String label = meter.label == null || meter.label.trim().isEmpty() ? "DESCO Meter" : meter.label.trim();
        String title = "Low balance: " + label;
        String message = String.format(Locale.ENGLISH, "Current balance: BDT %.2f\nAlert limit: BDT %.2f\nRecharge soon if needed.", balanceData.balance, meter.lowBalanceThreshold);
        DescoService.sendLowBalanceAlert(getApplicationContext(), title, message, "low_balance_" + meter.id);
        preferences.edit().putBoolean(stateKey, true).apply();
    }
}
