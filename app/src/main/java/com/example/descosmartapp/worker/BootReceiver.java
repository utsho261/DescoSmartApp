package com.example.descosmartapp.worker;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import com.example.descosmartapp.db.AppDatabase;
import com.example.descosmartapp.db.DbExecutor;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (action == null || (!Intent.ACTION_BOOT_COMPLETED.equals(action) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action) && !"android.intent.action.QUICKBOOT_POWERON".equals(action))) {
            return;
        }
        PendingResult pendingResult = goAsync();
        Context appContext = context.getApplicationContext();
        DbExecutor.run(() -> {
            try {
                if (AppDatabase.getInstance(appContext).meterDao().getCount() > 0) {
                    WorkScheduler.scheduleNextFromWorker(appContext);
                } else {
                    WorkScheduler.cancelAll(appContext);
                }
            } finally {
                pendingResult.finish();
            }
        });
    }
}
