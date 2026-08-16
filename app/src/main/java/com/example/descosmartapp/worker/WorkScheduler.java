package com.example.descosmartapp.worker;

import android.content.Context;
import androidx.work.Constraints;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import com.example.descosmartapp.db.AppDatabase;
import com.example.descosmartapp.db.DbExecutor;
import java.util.Calendar;
import java.util.concurrent.TimeUnit;

public final class WorkScheduler {
    private static final int[][] CHECK_TIMES = {{7, 0}, {10, 0}, {13, 0}, {17, 0}, {21, 0}};
    private static final String UNIQUE_WORK_NAME = "balance_check_chain";
    private static final String WORK_TAG = "balance_check";

    private WorkScheduler() {}

    public static void scheduleAll(Context context) {
        scheduleIfMetersExist(context, ExistingWorkPolicy.KEEP);
    }
    public static void resetSchedule(Context context) {
        scheduleIfMetersExist(context, ExistingWorkPolicy.REPLACE);
    }
    public static void scheduleNextFromWorker(Context context) {
        enqueue(context.getApplicationContext(), ExistingWorkPolicy.REPLACE);
    }

    private static void scheduleIfMetersExist(Context context, ExistingWorkPolicy policy) {
        Context appContext = context.getApplicationContext();
        DbExecutor.<Integer>query(() -> AppDatabase.getInstance(appContext).meterDao().getCount(), count -> {
            if (count != null && count > 0) {
                enqueue(appContext, policy);
            } else {
                cancelAll(appContext);
            }
        });
    }

    private static void enqueue(Context context, ExistingWorkPolicy policy) {
        // DESIGN PATTERN: BUILDER (Step-by-Step Builder)
        // Why: We set up complex background tasks one setting at a time (like requiring internet) before starting them.
        Constraints constraints = new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build();
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(BalanceCheckWorker.class).setConstraints(constraints).setInitialDelay(ScheduleCalculator.nextDelay(Calendar.getInstance(), CHECK_TIMES), TimeUnit.MILLISECONDS).addTag(WORK_TAG).build();
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_WORK_NAME, policy, request);
    }

    public static void cancelAll(Context context) {
        WorkManager.getInstance(context.getApplicationContext()).cancelUniqueWork(UNIQUE_WORK_NAME);
    }
}
