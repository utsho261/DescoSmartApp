package com.example.descosmartapp.api;

import java.security.KeyStore;
import java.security.SecureRandom;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class ApiClient {
    private static final Map<String, Retrofit> CACHE = new ConcurrentHashMap<>();
    private static final OkHttpClient HTTP_CLIENT = buildDescoClient();

    private ApiClient() {}

    public static Retrofit getClient(String baseUrl) {
        // DESIGN PATTERN: BUILDER (Step-by-Step Builder)
        // Why: We set up complex objects (like network clients) one setting at a time until they are ready.
        return CACHE.computeIfAbsent(baseUrl, url -> new Retrofit.Builder()
                .baseUrl(url)
                .client(HTTP_CLIENT)
                .addConverterFactory(GsonConverterFactory.create())
                .build());
    }

    private static OkHttpClient buildDescoClient() {
        try {
            X509TrustManager trustAllCerts = new X509TrustManager() {
                @Override public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {}
                @Override public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {}
                @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
            };

            SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(null, new TrustManager[]{trustAllCerts}, new SecureRandom());

            return new OkHttpClient.Builder()
                    .sslSocketFactory(sslContext.getSocketFactory(), trustAllCerts)
                    .hostnameVerifier((hostname, session) -> true)
                    .addInterceptor(chain -> {
                        Request request = chain.request().newBuilder()
                                .header("Accept", "application/json, text/plain, */*")
                                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                                .build();
                        return chain.proceed(request);
                    })
                    .connectTimeout(30, TimeUnit.SECONDS)
                    .readTimeout(45, TimeUnit.SECONDS)
                    .writeTimeout(30, TimeUnit.SECONDS)
                    .retryOnConnectionFailure(true)
                    .build();
        } catch (Exception error) {
            throw new IllegalStateException("Unable to create DESCO HTTP client", error);
        }
    }
}
