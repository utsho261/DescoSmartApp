package com.example.descosmartapp.service;

import android.content.Context;
import com.example.descosmartapp.db.AppDatabase;
import com.example.descosmartapp.db.DbExecutor;
import com.example.descosmartapp.db.MeterProfile;
import com.example.descosmartapp.model.CustomerResponse;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class MeterRegistration {
    public enum Mode {
        FIRST_METER, ADDITIONAL_METER
    }
    public enum Status {
        SAVED, EXISTING_ACTIVATED, DUPLICATE, NOT_FOUND, NETWORK_ERROR, SAVE_ERROR
    }
    public interface ResultCallback {
        void onResult(Status status, int meterId);
    }

    private MeterRegistration() {}

    public static void register(Context context, String input, String label, Mode mode, ResultCallback callback) {
        Context appContext = context.getApplicationContext();
        DescoService.getInstance().smartFetch(input, new Callback<CustomerResponse>() {
            @Override public void onResponse(Call<CustomerResponse> call, Response<CustomerResponse> response) {
                if (!response.isSuccessful() || response.body() == null || response.body().data == null) {
                    callback.onResult(Status.NOT_FOUND, -1);
                    return;
                }
                save(appContext, response.body().data, label, mode, callback);
            }

            @Override public void onFailure(Call<CustomerResponse> call, Throwable throwable) {
                callback.onResult(Status.NETWORK_ERROR, -1);
            }
        });
    }

    private static void save(Context context, CustomerResponse.Customer customer, String label, Mode mode, ResultCallback callback) {
        DbExecutor.query(() -> {
            AppDatabase db = AppDatabase.getInstance(context);
            MeterProfile existing = db.meterDao().findDuplicate(customer.accountNo, customer.meterNo);
            if (existing != null) {
                if (mode == Mode.FIRST_METER) {
                    db.meterDao().deactivateAll();
                    db.meterDao().activateMeter(existing.id);
                    return new SaveResult(Status.EXISTING_ACTIVATED, existing.id);
                }
                return new SaveResult(Status.DUPLICATE, existing.id);
            }
            MeterProfile meter = new MeterProfile();
            meter.label = label;
            meter.accountNo = customer.accountNo;
            meter.meterNo = customer.meterNo;
            meter.lowBalanceThreshold = 200.0;
            meter.isActive = mode == Mode.FIRST_METER;
            meter.createdAt = System.currentTimeMillis();
            if (mode == Mode.FIRST_METER) {
                db.meterDao().deactivateAll();
            }
            int id = (int) db.meterDao().insert(meter);
            context.getSharedPreferences("balance_alert_state", Context.MODE_PRIVATE).edit().remove("low_" + id).apply();
            if (mode == Mode.ADDITIONAL_METER && db.meterDao().getActiveMeter() == null) {
                db.meterDao().activateMeter(id);
            }
            return new SaveResult(Status.SAVED, id);
        }, result -> callback.onResult(result.status, result.id), error -> callback.onResult(Status.SAVE_ERROR, -1));
    }

    private static final class SaveResult {
        final Status status;
        final int id;
        SaveResult(Status status, int id) {
            this.status = status;
            this.id = id;
        }
    }
}
