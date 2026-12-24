package com.servicelink.app;

import com.google.gson.JsonIOException;
import com.google.gson.JsonSyntaxException;
import com.google.gson.stream.MalformedJsonException;
import com.servicelink.app.utils.ApiErrorParser;
import com.servicelink.app.utils.Constants;

import org.junit.Test;

import java.io.EOFException;
import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests for centralized base URL configuration and distinct network/HTTP error classification.
 */
public class NetworkErrorHandlingTest {

    @Test
    public void constantsBaseUrl_usesBuildConfigAndPort3000() {
        assertEquals(BuildConfig.API_BASE_URL, Constants.BASE_URL);
        assertTrue(Constants.BASE_URL.endsWith("/api/"));
        assertFalse(Constants.BASE_URL.contains(":5000"));
    }

    @Test
    public void classifyNetworkFailure_distinguishesTimeoutRefusedHostInvalidAndIo() {
        assertEquals(
                ApiErrorParser.NetworkFailureType.CONNECTION_TIMEOUT,
                ApiErrorParser.classifyNetworkFailure(new SocketTimeoutException("timeout"))
        );
        assertEquals(
                ApiErrorParser.NetworkFailureType.CONNECTION_REFUSED,
                ApiErrorParser.classifyNetworkFailure(new ConnectException("Connection refused"))
        );
        assertEquals(
                ApiErrorParser.NetworkFailureType.UNKNOWN_HOST,
                ApiErrorParser.classifyNetworkFailure(new UnknownHostException("unknown.local"))
        );
        assertEquals(
                ApiErrorParser.NetworkFailureType.INVALID_SERVER_RESPONSE,
                ApiErrorParser.classifyNetworkFailure(new MalformedJsonException("Use JsonReader.setLenient(true)"))
        );
        assertEquals(
                ApiErrorParser.NetworkFailureType.INVALID_SERVER_RESPONSE,
                ApiErrorParser.classifyNetworkFailure(new JsonSyntaxException("Expected BEGIN_OBJECT"))
        );
        assertEquals(
                ApiErrorParser.NetworkFailureType.INVALID_SERVER_RESPONSE,
                ApiErrorParser.classifyNetworkFailure(new EOFException("End of input"))
        );
        assertEquals(
                ApiErrorParser.NetworkFailureType.INVALID_SERVER_RESPONSE,
                ApiErrorParser.classifyNetworkFailure(new JsonIOException(new MalformedJsonException("bad json")))
        );
        assertEquals(
                ApiErrorParser.NetworkFailureType.NETWORK_IO_ERROR,
                ApiErrorParser.classifyNetworkFailure(new IOException("Network reset"))
        );
        assertEquals(
                ApiErrorParser.NetworkFailureType.UNEXPECTED_ERROR,
                ApiErrorParser.classifyNetworkFailure(new IllegalStateException("unexpected"))
        );
    }

    @Test
    public void resolveHttpStatusStringRes_mapsAllRequiredHttpCodes() {
        assertEquals(R.string.error_bad_request, ApiErrorParser.resolveHttpStatusStringRes(400, false));
        assertEquals(R.string.error_session_expired, ApiErrorParser.resolveHttpStatusStringRes(401, false));
        assertEquals(R.string.error_invalid_credentials, ApiErrorParser.resolveHttpStatusStringRes(401, true));
        assertEquals(R.string.error_access_denied, ApiErrorParser.resolveHttpStatusStringRes(403, false));
        assertEquals(R.string.error_not_found, ApiErrorParser.resolveHttpStatusStringRes(404, false));
        assertEquals(R.string.error_conflict_action, ApiErrorParser.resolveHttpStatusStringRes(409, false));
        assertEquals(R.string.error_email_exists, ApiErrorParser.resolveHttpStatusStringRes(409, true));
        assertEquals(R.string.error_server_error, ApiErrorParser.resolveHttpStatusStringRes(500, false));
        assertEquals(R.string.error_server_error, ApiErrorParser.resolveHttpStatusStringRes(503, false));
        assertEquals(0, ApiErrorParser.resolveHttpStatusStringRes(418, false));
    }

    @Test
    public void extractApiErrorMessage_parsesJsonAndRejectsInvalidPayloads() {
        assertEquals(
                "Email is already registered.",
                ApiErrorParser.extractApiErrorMessage("{\"success\":false,\"message\":\"Conflict\",\"errors\":[{\"field\":\"email\",\"message\":\"Email is already registered.\"}]}")
        );
        assertEquals(
                "Valid email and password are required.",
                ApiErrorParser.extractApiErrorMessage("{\"success\":false,\"message\":\"Valid email and password are required.\"}")
        );
        assertNull(ApiErrorParser.extractApiErrorMessage("<html><body>502 Bad Gateway</body></html>"));
        assertNull(ApiErrorParser.extractApiErrorMessage(""));
        assertNull(ApiErrorParser.extractApiErrorMessage(null));
    }
}
