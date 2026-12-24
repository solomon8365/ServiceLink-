package com.servicelink.app.utils;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.stream.MalformedJsonException;
import com.servicelink.app.R;
import com.servicelink.app.models.ApiError;

import java.io.EOFException;
import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

import okhttp3.ResponseBody;
import retrofit2.Response;

/**
 * Shared HTTP error body parser and network failure mapper for repositories.
 */
public final class ApiErrorParser {

    public enum NetworkFailureType {
        CONNECTION_TIMEOUT,
        CONNECTION_REFUSED,
        UNKNOWN_HOST,
        INVALID_SERVER_RESPONSE,
        NETWORK_IO_ERROR,
        UNEXPECTED_ERROR
    }

    private static final Gson GSON = new Gson();

    private ApiErrorParser() {
    }

    public static String parseErrorMessage(Context context, Response<?> response, String fallback) {
        return parseErrorMessage(context, response, fallback, false);
    }

    public static String parseErrorMessage(
            Context context,
            Response<?> response,
            String fallback,
            boolean isAuthCredentialContext
    ) {
        if (response == null) {
            return fallback;
        }
        String rawBody = readErrorBodySafely(response);
        if (rawBody != null && !rawBody.trim().isEmpty()) {
            String parsedMessage = extractApiErrorMessage(rawBody);
            if (parsedMessage != null) {
                return parsedMessage;
            }
        }

        int statusRes = resolveHttpStatusStringRes(response.code(), isAuthCredentialContext);
        if (statusRes != 0) {
            return context.getString(statusRes);
        }
        if (rawBody != null && !rawBody.trim().isEmpty()) {
            return context.getString(R.string.error_invalid_server_response);
        }
        return fallback;
    }

    @Nullable
    private static String readErrorBodySafely(@NonNull Response<?> response) {
        try (ResponseBody errorBody = response.errorBody()) {
            return errorBody != null ? errorBody.string() : null;
        } catch (IOException ignored) {
            return "{malformed}";
        }
    }

    @Nullable
    public static String extractApiErrorMessage(@Nullable String rawJson) {
        if (rawJson == null || rawJson.trim().isEmpty()) {
            return null;
        }
        try {
            ApiError apiError = GSON.fromJson(rawJson, ApiError.class);
            if (apiError != null) {
                String displayMessage = apiError.getDisplayMessage("");
                if (displayMessage != null && !displayMessage.trim().isEmpty()) {
                    return displayMessage.trim();
                }
            }
        } catch (JsonParseException | IllegalStateException ignored) {
            return null;
        }
        return null;
    }

    @StringRes
    public static int resolveHttpStatusStringRes(int code, boolean isAuthCredentialContext) {
        if (code == 400) {
            return R.string.error_bad_request;
        } else if (code == 401) {
            return isAuthCredentialContext
                    ? R.string.error_invalid_credentials
                    : R.string.error_session_expired;
        } else if (code == 403) {
            return R.string.error_access_denied;
        } else if (code == 404) {
            return R.string.error_not_found;
        } else if (code == 409) {
            return isAuthCredentialContext
                    ? R.string.error_email_exists
                    : R.string.error_conflict_action;
        } else if (code >= 500) {
            return R.string.error_server_error;
        }
        return 0;
    }

    @NonNull
    public static NetworkFailureType classifyNetworkFailure(@Nullable Throwable throwable) {
        Throwable current = throwable;
        int depth = 0;
        while (current != null && depth < 6) {
            if (current instanceof SocketTimeoutException) {
                return NetworkFailureType.CONNECTION_TIMEOUT;
            } else if (current instanceof ConnectException) {
                return NetworkFailureType.CONNECTION_REFUSED;
            } else if (current instanceof UnknownHostException) {
                return NetworkFailureType.UNKNOWN_HOST;
            } else if (current instanceof JsonParseException
                    || current instanceof MalformedJsonException
                    || current instanceof EOFException) {
                return NetworkFailureType.INVALID_SERVER_RESPONSE;
            }
            current = current.getCause();
            depth++;
        }
        if (throwable instanceof IOException) {
            return NetworkFailureType.NETWORK_IO_ERROR;
        }
        return NetworkFailureType.UNEXPECTED_ERROR;
    }

    public static String mapNetworkFailure(Context context, Throwable t) {
        return switch (classifyNetworkFailure(t)) {
            case CONNECTION_TIMEOUT -> context.getString(R.string.error_network_timeout);
            case CONNECTION_REFUSED -> context.getString(R.string.error_connection_refused);
            case UNKNOWN_HOST -> context.getString(R.string.error_unknown_host);
            case INVALID_SERVER_RESPONSE -> context.getString(R.string.error_invalid_server_response);
            case NETWORK_IO_ERROR -> context.getString(R.string.error_no_internet);
            case UNEXPECTED_ERROR -> context.getString(R.string.error_unexpected_network);
        };
    }
}
