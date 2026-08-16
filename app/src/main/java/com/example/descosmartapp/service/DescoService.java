package com.example.descosmartapp.service;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.util.Log;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;
import com.example.descosmartapp.R;
import com.example.descosmartapp.api.ApiClient;
import com.example.descosmartapp.api.DescoApi;
import com.example.descosmartapp.model.BalanceResponse;
import com.example.descosmartapp.model.CustomerResponse;
import com.example.descosmartapp.model.MonthlyResponse;
import com.example.descosmartapp.model.RechargeResponse;
import com.example.descosmartapp.ui.MainActivity;
import com.example.descosmartapp.utils.Constants;
import com.example.descosmartapp.utils.DateRanges;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

// DESIGN PATTERN: FACADE (Simple Controller)
// Why: Instead of complex network code, the UI calls one simple method. It also handles switching to a backup API automatically.
// Runtime: When the UI calls a method, it handles all the background work (like switching APIs or merging data) silently.
public final class DescoService {
    private static final String TAG = "DescoService";
    private static final String CHANNEL_ID = "desco_urgent";
    private final DescoApi primaryApi = ApiClient.getClient(Constants.BASE_URL_UNIFIED).create(DescoApi.class);
    private final DescoApi fallbackApi = ApiClient.getClient(Constants.BASE_URL_TKDES).create(DescoApi.class);

    private DescoService() {}

    // DESIGN PATTERN: SINGLETON
    // Why: Only ONE service object exists to handle all API calls.
    // Runtime: It creates the object only when it is needed for the first time.
    private static final class Holder {
        private static final DescoService INSTANCE = new DescoService();
    }
    public static DescoService getInstance() {
        return Holder.INSTANCE;
    }

    public interface DataCallback<T> { void onResult(T result); }
    // DESIGN PATTERN: STRATEGY (Reusable Rule)
    // Why: We pass different rules (like checking if data is missing) to one common function to reuse code.
    private interface DataCheck<T> {
        boolean hasData(T body);
    }

    private <T> void withFallback(Call<T> primaryCall, Call<T> fallbackCall, Callback<T> callback, DataCheck<T> dataCheck) {
        String url = primaryCall.request().url().toString();
        primaryCall.enqueue(new Callback<T>() {
            @Override public void onResponse(Call<T> call, Response<T> response) {
                if (response.isSuccessful() && response.body() != null && dataCheck.hasData(response.body())) {
                    Log.d(TAG, "Primary API success: " + url);
                    callback.onResponse(call, response);
                } else {
                    // API CHANGE: If the first API fails or has no data, we switch to the backup (fallback) API here.
                    String error = response.errorBody() != null ? " | ErrorBody: " + response.message() : "";
                    Log.w(TAG, "Primary API failed or empty: " + url + " | Code: " + response.code() + error);
                    fallbackCall.enqueue(wrapFallback(callback, dataCheck));
                }
            }

            @Override public void onFailure(Call<T> call, Throwable throwable) {
                // API CHANGE: If there is a network error in the first API, we switch to the backup API here.
                Log.e(TAG, "Primary API network error: " + url, throwable);
                fallbackCall.enqueue(wrapFallback(callback, dataCheck));
            }
        });
    }

    private <T> Callback<T> wrapFallback(Callback<T> callback, DataCheck<T> dataCheck) {
        return new Callback<T>() {
            @Override public void onResponse(Call<T> call, Response<T> response) {
                String url = call.request().url().toString();
                if (response.isSuccessful() && response.body() != null && dataCheck.hasData(response.body())) {
                    Log.d(TAG, "Fallback API success: " + url);
                    callback.onResponse(call, response);
                } else {
                    String error = response.errorBody() != null ? " | ErrorBody: " + response.message() : "";
                    Log.e(TAG, "Fallback API failed or empty: " + url + " | Code: " + response.code() + error);
                    callback.onFailure(call, new Exception("Fallback data check failed or empty response"));
                }
            }
            @Override public void onFailure(Call<T> call, Throwable t) {
                Log.e(TAG, "Fallback API network error: " + call.request().url(), t);
                callback.onFailure(call, t);
            }
        };
    }

    public void fetchCustomerByAccount(String accountNo, Callback<CustomerResponse> callback) {
        withFallback(primaryApi.getCustomerInfo(accountNo), fallbackApi.getCustomerInfo(accountNo), callback, body -> body.data != null);
    }

    public void fetchCustomerByMeter(String meterNo, Callback<CustomerResponse> callback) {
        withFallback(primaryApi.getCustomerByMeter(meterNo), fallbackApi.getCustomerByMeter(meterNo), callback, body -> body.data != null);
    }

    public void fetchBalance(String accountNo, Callback<BalanceResponse> callback) {
        withFallback(primaryApi.getBalance(accountNo), fallbackApi.getBalance(accountNo), callback, body -> body.data != null);
    }

    public void fetchMonthly(String accountNo, String monthFrom, String monthTo, Callback<MonthlyResponse> callback) {
        withFallback(primaryApi.getMonthlyConsumption(accountNo, monthFrom, monthTo), fallbackApi.getMonthlyConsumption(accountNo, monthFrom, monthTo), callback, body -> body.data != null && !body.data.isEmpty());
    }

    public void fetchRechargeHistory(String accountNo, String dateFrom, String dateTo, Callback<RechargeResponse> callback) {
        withFallback(primaryApi.getRechargeHistory(accountNo, dateFrom, dateTo), fallbackApi.getRechargeHistory(accountNo, dateFrom, dateTo), callback, body -> body.data != null && !body.data.isEmpty());
    }

    public void fetchRechargeHistoryByMeter(String meterNo, String dateFrom, String dateTo, Callback<RechargeResponse> callback) {
        withFallback(primaryApi.getRechargeHistoryByMeter(meterNo, dateFrom, dateTo), fallbackApi.getRechargeHistoryByMeter(meterNo, dateFrom, dateTo), callback, body -> body.data != null && !body.data.isEmpty());
    }

    public void smartFetch(String input, Callback<CustomerResponse> callback) {
        String cleanInput = input == null ? "" : input.trim();
        fetchCustomerByAccount(cleanInput, new Callback<CustomerResponse>() {
            @Override public void onResponse(Call<CustomerResponse> call, Response<CustomerResponse> response) {
                if (hasCustomer(response)) {
                    callback.onResponse(call, response);
                } else {
                    fetchCustomerByMeter(cleanInput, callback);
                }
            }

            @Override public void onFailure(Call<CustomerResponse> call, Throwable throwable) {
                fetchCustomerByMeter(cleanInput, callback);
            }
        });
    }

    public void fetchCustomerAndBalance(String accountNo, DataCallback<CustomerBalanceResult> callback) {
        Counter counter = new Counter();
        CustomerBalanceResult result = new CustomerBalanceResult();
        Runnable finish = () -> {
            if (counter.reached(2)) {
                callback.onResult(result);
            }
        };
        fetchCustomerByAccount(accountNo, new Callback<CustomerResponse>() {
            @Override public void onResponse(Call<CustomerResponse> call, Response<CustomerResponse> response) {
                if (hasCustomer(response)) {
                    result.customer = response.body().data;
                }
                finish.run();
            }

            @Override public void onFailure(Call<CustomerResponse> call, Throwable throwable) {
                finish.run();
            }
        });
        fetchBalance(accountNo, new Callback<BalanceResponse>() {
            @Override public void onResponse(Call<BalanceResponse> call, Response<BalanceResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    result.balance = response.body().data;
                }
                finish.run();
            }

            @Override public void onFailure(Call<BalanceResponse> call, Throwable throwable) {
                finish.run();
            }
        });
    }

    public void fetchRechargeYear(String accountNo, DataCallback<RechargeYearResult> callback) {
        DateRanges.RechargeYear range = DateRanges.rechargeYear(Calendar.getInstance());
        RechargeYearResult result = new RechargeYearResult(range.olderFrom, range.recentTo);
        Counter counter = new Counter();
        Runnable finish = () -> {
            if (!counter.reached(2)) {
                return;
            }
            result.records.sort((first, second) -> safeDate(second).compareTo(safeDate(first)));
            callback.onResult(result);
        };
        fetchRechargeHistory(accountNo, range.olderFrom, range.olderTo, rechargeCallback(result, true, finish));
        fetchRechargeHistory(accountNo, range.recentFrom, range.recentTo, rechargeCallback(result, false, finish));
    }

    private Callback<RechargeResponse> rechargeCallback(RechargeYearResult result, boolean older, Runnable finish) {
        return new Callback<RechargeResponse>() {
            @Override public void onResponse(Call<RechargeResponse> call, Response<RechargeResponse> response) {
                boolean loaded = response.isSuccessful() && response.body() != null;
                synchronized (result) {
                    if (loaded && response.body().data != null) {
                        result.records.addAll(response.body().data);
                    }
                    if (older) {
                        result.olderLoaded = loaded;
                    } else {
                        result.recentLoaded = loaded;
                    }
                }
                finish.run();
            }

            @Override public void onFailure(Call<RechargeResponse> call, Throwable throwable) {
                finish.run();
            }
        };
    }

    public BalanceResponse.Balance fetchBalanceBlocking(String accountNo) {
        BalanceResponse.Balance result = executeBalance(primaryApi.getBalance(accountNo));
        return result != null ? result : executeBalance(fallbackApi.getBalance(accountNo));
    }

    private BalanceResponse.Balance executeBalance(Call<BalanceResponse> call) {
        try {
            Response<BalanceResponse> response = call.execute();
            return response.isSuccessful() && response.body() != null ? response.body().data : null;
        } catch (Exception error) {
            Log.e(TAG, "Balance request failed", error);
            return null;
        }
    }

    private static boolean hasCustomer(Response<CustomerResponse> response) {
        return response.isSuccessful() && response.body() != null && response.body().data != null;
    }

    private static String safeDate(RechargeResponse.RechargeRecord record) {
        return record == null || record.rechargeDate == null ? "" : record.rechargeDate;
    }

    private static final class Counter {
        private int count;
        synchronized boolean reached(int target) {
            return ++count == target;
        }
    }

    public static final class CustomerBalanceResult {
        public CustomerResponse.Customer customer;
        public BalanceResponse.Balance balance;
    }

    public static final class RechargeYearResult {
        public final List<RechargeResponse.RechargeRecord> records = new ArrayList<>();
        public final String dateFrom;
        public final String dateTo;
        public boolean olderLoaded;
        public boolean recentLoaded;

        RechargeYearResult(String dateFrom, String dateTo) {
            this.dateFrom = dateFrom;
            this.dateTo = dateTo;
        }

        public boolean isComplete() {
            return olderLoaded && recentLoaded;
        }
        public boolean hasAnyResponse() {
            return olderLoaded || recentLoaded;
        }
    }

    public static final class CustomerModel {
        public String displayName = "N/A";
        public String accountNo = "N/A";
        public String meterNo = "N/A";
        public String phone = "N/A";
        public String address = "N/A";
        public String feeder = "N/A";
        public String phase = "N/A";
        public String lastReading = "N/A";
        public double balance;
        public double monthlyBDT;
    }

    public static CustomerModel toUiModel(CustomerResponse.Customer customer, BalanceResponse.Balance balance) {
        CustomerModel model = new CustomerModel();
        if (customer != null) {
            model.displayName = safe(customer.customerName);
            model.accountNo = safe(customer.accountNo);
            model.meterNo = safe(customer.meterNo);
            model.phone = safe(customer.contactNo);
            model.address = safe(customer.installationAddress);
            model.feeder = safe(customer.feederName);
            model.phase = safe(customer.phaseType);
        }
        if (balance != null) {
            model.balance = balance.balance;
            model.monthlyBDT = balance.currentMonthConsumption;
            model.lastReading = safe(balance.readingTime);
            if ("N/A".equals(model.accountNo)) {
                model.accountNo = safe(balance.accountNo);
            }
            if ("N/A".equals(model.meterNo)) {
                model.meterNo = safe(balance.meterNo);
            }
        }
        return model;
    }

    private static String safe(String value) {
        return value == null || value.trim().isEmpty() ? "N/A" : value.trim();
    }

    public static String stateLabel(double balance, double threshold) {
        if (balance <= 0) {
            return "Balance depleted";
        }
        return balance <= threshold ? "Low balance" : "Active";
    }

    public static int stateColor(double balance, double threshold) {
        if (balance <= 0) {
            return Color.parseColor("#B42318");
        }
        return Color.parseColor(balance <= threshold ? "#B54708" : "#067647");
    }

    public static boolean showAlert(double balance, double threshold) {
        return balance <= threshold;
    }

    public static void initNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "DESCO Balance Alerts", NotificationManager.IMPORTANCE_HIGH);
            channel.enableVibration(true);
            channel.setVibrationPattern(new long[]{0, 500, 200, 500});
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    public static boolean sendLowBalanceAlert(Context context, String title, String message, String tag) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "Notification permission NOT granted. Cannot send alert.");
            return false;
        }
        initNotificationChannel(context);
        Intent intent = new Intent(context, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int tagHash = tag != null ? tag.hashCode() : 0;
        PendingIntent pendingIntent = PendingIntent.getActivity(context, tagHash, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        // DESIGN PATTERN: BUILDER (Step-by-Step Builder)
        // Why: Used to set up complex things (like notifications) one step at a time.
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_warning)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return false;
        }
        int notificationId = 2000 + (tagHash & 0x7fffffff) % 100000;
        manager.notify(tag, notificationId, builder.build());
        return true;
    }
}
