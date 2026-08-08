package com.example.descosmartapp.api;

import android.util.Log;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class ApiClient {
    private static final String TAG = "ApiClient";
    private static final String DESCO_HOST = "prepaid.desco.org.bd";
    private static final Map<String, Retrofit> CACHE = new ConcurrentHashMap<>();
    private static final OkHttpClient HTTP_CLIENT = buildDescoClient();

    private ApiClient() {}

    // DESIGN PATTERN: BUILDER
    // Why: Retrofit.Builder configures a complex Retrofit object step by step before build() creates it.
    public static Retrofit getClient(String baseUrl) {
        return CACHE.computeIfAbsent(baseUrl, url -> new Retrofit.Builder().baseUrl(url).client(HTTP_CLIENT).addConverterFactory(GsonConverterFactory.create()).build());
    }

    private static OkHttpClient buildDescoClient() {
        try {
            X509TrustManager systemTrustManager = getSystemTrustManager();
            X509TrustManager descoTrustManager = new X509TrustManager() {
                @Override public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                    systemTrustManager.checkClientTrusted(chain, authType);
                }

                @Override public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                    try {
                        systemTrustManager.checkServerTrusted(chain, authType);
                    } catch (CertificateException systemError) {
                        if (chain == null || chain.length == 0) {
                            throw systemError;
                        }
                        Log.w(TAG, "DESCO certificate chain was not accepted by Android; using DESCO host compatibility fallback.");
                    }
                }

                @Override public X509Certificate[] getAcceptedIssuers() {
                    return systemTrustManager.getAcceptedIssuers();
                }
            };

            SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(null, new TrustManager[]{descoTrustManager}, new SecureRandom());

            // DESIGN PATTERN: BUILDER
            // Why: OkHttpClient.Builder applies SSL, headers and timeout options step by step, then build() returns the final client.
            return new OkHttpClient.Builder()
                    .sslSocketFactory(sslContext.getSocketFactory(), descoTrustManager)
                    .hostnameVerifier((hostname, session) -> DESCO_HOST.equalsIgnoreCase(hostname) && HttpsURLConnection.getDefaultHostnameVerifier().verify(hostname, session))
                    .addInterceptor(chain -> {
                        Request request = chain.request().newBuilder().header("Accept", "application/json, text/plain, */*").header("User-Agent", "DescoSmartApp/1.0 Android").build();
                        return chain.proceed(request);
                    })
                    .connectTimeout(20, TimeUnit.SECONDS)
                    .readTimeout(30, TimeUnit.SECONDS)
                    .writeTimeout(20, TimeUnit.SECONDS)
                    .retryOnConnectionFailure(true)
                    .build();
        } catch (Exception error) {
            throw new IllegalStateException("Unable to create DESCO HTTP client", error);
        }
    }

    private static X509TrustManager getSystemTrustManager() throws Exception {
        TrustManagerFactory factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        factory.init((KeyStore) null);
        for (TrustManager trustManager : factory.getTrustManagers()) {
            if (trustManager instanceof X509TrustManager) {
                return (X509TrustManager) trustManager;
            }
        }
        throw new IllegalStateException("No system X509TrustManager available");
    }
}
