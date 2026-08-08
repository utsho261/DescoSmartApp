package com.example.descosmartapp.db;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class DbExecutor {
    private static final String TAG = "DbExecutor";
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private DbExecutor() {}

    public interface ResultCallback<T> { void onResult(T result); }
    public interface ErrorCallback {
        void onError(Throwable error);
    }

    public static void run(Runnable task) {
        IO.execute(() -> {
            try {
                task.run();
            } catch (Throwable error) {
                Log.e(TAG, "Database task failed", error);
            }
        });
    }

    public static <T> void query(Callable<T> task, ResultCallback<T> callback) {
        query(task, callback, error -> {
            Log.e(TAG, "Database query failed", error);
            if (callback != null) {
                callback.onResult(null);
            }
        });
    }

    public static <T> void query(Callable<T> task, ResultCallback<T> callback, ErrorCallback errorCallback) {
        IO.execute(() -> {
            try {
                T result = task.call();
                MAIN.post(() -> {
                    if (callback != null) {
                        callback.onResult(result);
                    }
                });
            } catch (Throwable error) {
                MAIN.post(() -> {
                    if (errorCallback != null) {
                        errorCallback.onError(error);
                    }
                });
            }
        });
    }
}
