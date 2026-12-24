package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/**
 * Standard error response model returned by the Express REST API.
 */
public class ApiError {

    @SerializedName("success")
    private boolean success;

    @SerializedName("message")
    private String message;

    @SerializedName("error")
    private String error;

    @SerializedName("errors")
    private List<FieldError> errors;

    public boolean isSuccess() {
        return success;
    }

    public String getMessage() {
        return message;
    }

    public String getError() {
        return error;
    }

    public List<FieldError> getErrors() {
        return errors;
    }

    public String getDisplayMessage(String fallback) {
        if (errors != null && !errors.isEmpty()) {
            StringBuilder builder = new StringBuilder();
            for (int i = 0; i < errors.size(); i++) {
                FieldError fe = errors.get(i);
                if (fe != null && fe.getMessage() != null && !fe.getMessage().trim().isEmpty()) {
                    if (builder.length() > 0) {
                        builder.append("\n");
                    }
                    builder.append(fe.getMessage().trim());
                }
            }
            if (builder.length() > 0) {
                return builder.toString();
            }
        }
        if (message != null && !message.trim().isEmpty()) {
            return message.trim();
        }
        if (error != null && !error.trim().isEmpty()) {
            return error.trim();
        }
        return fallback;
    }

    public static class FieldError {
        @SerializedName("field")
        private String field;

        @SerializedName("message")
        private String message;

        public String getField() {
            return field;
        }

        public String getMessage() {
            return message;
        }
    }
}
