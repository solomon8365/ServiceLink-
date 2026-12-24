package com.servicelink.app.network;

import android.content.Context;

import com.servicelink.app.BuildConfig;
import com.servicelink.app.utils.Constants;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Singleton Retrofit and OkHttp client configured with centralized base URL,
 * JWT interceptor, and safe logging (redacting Authorization headers and avoiding token/password leaks).
 */
public final class ApiClient {

    private static volatile ApiClient instance;
    private final ApiService apiService;
    private final AuthInterceptor authInterceptor;

    private ApiClient(Context context) {
        Context appContext = context.getApplicationContext();
        authInterceptor = new AuthInterceptor(appContext);

        OkHttpClient.Builder clientBuilder = new OkHttpClient.Builder()
                .connectTimeout(Constants.CONNECT_TIMEOUT_SEC, TimeUnit.SECONDS)
                .readTimeout(Constants.READ_TIMEOUT_SEC, TimeUnit.SECONDS)
                .writeTimeout(Constants.WRITE_TIMEOUT_SEC, TimeUnit.SECONDS)
                .addInterceptor(authInterceptor);

        if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor loggingInterceptor = new HttpLoggingInterceptor();
            loggingInterceptor.setLevel(HttpLoggingInterceptor.Level.BASIC);
            loggingInterceptor.redactHeader("Authorization");
            loggingInterceptor.redactHeader("Cookie");
            clientBuilder.addInterceptor(loggingInterceptor);
        }

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(Constants.BASE_URL)
                .client(clientBuilder.build())
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        apiService = retrofit.create(ApiService.class);
    }

    public static ApiClient getInstance(Context context) {
        if (instance == null) {
            synchronized (ApiClient.class) {
                if (instance == null) {
                    instance = new ApiClient(context);
                }
            }
        }
        return instance;
    }

    public ApiService getApiService() {
        return apiService;
    }

    public AuthInterceptor getAuthInterceptor() {
        return authInterceptor;
    }
}
