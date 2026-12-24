package com.servicelink.app.network;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import com.servicelink.app.utils.SessionManager;

import java.io.IOException;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Attaches the JWT Bearer token to protected API requests and handles 401 token expiration.
 */
public class AuthInterceptor implements Interceptor {

    public interface SessionExpiredListener {
        void onSessionExpired();
    }

    private final SessionManager sessionManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile SessionExpiredListener sessionExpiredListener;

    public AuthInterceptor(Context context) {
        this.sessionManager = new SessionManager(context.getApplicationContext());
    }

    public void setSessionExpiredListener(SessionExpiredListener listener) {
        this.sessionExpiredListener = listener;
    }

    @NonNull
    @Override
    public Response intercept(@NonNull Chain chain) throws IOException {
        Request original = chain.request();
        String path = original.url().encodedPath();
        boolean isPublicAuthRoute = path.endsWith("/auth/login") || path.endsWith("/auth/register");

        Request.Builder requestBuilder = original.newBuilder()
                .header("Accept", "application/json");

        String token = sessionManager.getToken();
        if (!isPublicAuthRoute && token != null && !token.isEmpty()) {
            requestBuilder.header("Authorization", "Bearer " + token);
        }

        Response response = chain.proceed(requestBuilder.build());

        if (!isPublicAuthRoute && response.code() == 401) {
            sessionManager.clearSession();
            SessionExpiredListener listener = this.sessionExpiredListener;
            if (listener != null) {
                mainHandler.post(listener::onSessionExpired);
            }
        }

        return response;
    }
}
