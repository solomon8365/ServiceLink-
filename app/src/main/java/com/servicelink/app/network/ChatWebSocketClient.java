package com.servicelink.app.network;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.servicelink.app.models.ChatMessage;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.SessionManager;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

/**
 * Authenticated OkHttp WebSocket client for real-time Stage 3 chat delivery.
 * Automatically reconnects on transient disconnects and never logs tokens or message bodies.
 */
public class ChatWebSocketClient {

    public interface Listener {
        void onConnected();

        void onReconnecting();

        void onDisconnected();

        void onNewMessage(ChatMessage message);

        void onReadReceipt(String conversationId, String readerId);
    }

    private final SessionManager sessionManager;
    private final OkHttpClient client;
    private final Gson gson = new Gson();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Listener listener;

    private String conversationId = "";
    private WebSocket webSocket;
    private boolean manuallyClosed = false;
    private int reconnectAttempt = 0;

    public ChatWebSocketClient(Context context, Listener listener) {
        this.sessionManager = new SessionManager(context.getApplicationContext());
        this.listener = listener;
        this.client = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .pingInterval(25, TimeUnit.SECONDS)
                .build();
    }

    public static String resolveWebSocketUrl(String apiBaseUrl) {
        String base = apiBaseUrl != null ? apiBaseUrl.trim() : "";
        if (base.endsWith("/api/")) {
            base = base.substring(0, base.length() - 5);
        } else if (base.endsWith("/api")) {
            base = base.substring(0, base.length() - 4);
        } else if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        if (base.startsWith("https://")) {
            base = "wss://" + base.substring("https://".length());
        } else if (base.startsWith("http://")) {
            base = "ws://" + base.substring("http://".length());
        }
        return base + "/ws/chat";
    }

    public void connect(String conversationId) {
        this.conversationId = conversationId != null ? conversationId : "";
        this.manuallyClosed = false;
        this.reconnectAttempt = 0;
        openSocket();
    }

    public void disconnect() {
        manuallyClosed = true;
        mainHandler.removeCallbacksAndMessages(null);
        if (webSocket != null) {
            webSocket.close(1000, "Client closed");
            webSocket = null;
        }
    }

    public void sendMarkRead(String conversationId) {
        if (webSocket == null || conversationId == null || conversationId.isEmpty()) {
            return;
        }
        JsonObject frame = new JsonObject();
        frame.addProperty("type", "mark_read");
        frame.addProperty("conversation_id", conversationId);
        webSocket.send(frame.toString());
    }

    private void openSocket() {
        if (manuallyClosed) {
            return;
        }
        String token = sessionManager.getToken();
        if (token == null || token.trim().isEmpty()) {
            return;
        }

        String wsUrl = resolveWebSocketUrl(Constants.BASE_URL);
        Request request = new Request.Builder()
                .url(wsUrl)
                .addHeader("Authorization", "Bearer " + token)
                .build();

        webSocket = client.newWebSocket(request, new WebSocketListener() {
            @Override
            public void onOpen(@NonNull WebSocket ws, @NonNull Response response) {
                reconnectAttempt = 0;
                if (!conversationId.isEmpty()) {
                    JsonObject join = new JsonObject();
                    join.addProperty("type", "join");
                    join.addProperty("conversation_id", conversationId);
                    ws.send(join.toString());
                }
                mainHandler.post(() -> {
                    if (listener != null && !manuallyClosed) {
                        listener.onConnected();
                    }
                });
            }

            @Override
            public void onMessage(@NonNull WebSocket ws, @NonNull String text) {
                try {
                    JsonObject obj = JsonParser.parseString(text).getAsJsonObject();
                    String type = obj.has("type") ? obj.get("type").getAsString() : "";
                    if ("new_message".equals(type) && obj.has("message")) {
                        ChatMessage msg = gson.fromJson(obj.get("message"), ChatMessage.class);
                        if (msg != null) {
                            mainHandler.post(() -> {
                                if (listener != null && !manuallyClosed) {
                                    listener.onNewMessage(msg);
                                }
                            });
                        }
                    } else if ("read_receipt".equals(type)) {
                        String convId = obj.has("conversation_id") ? obj.get("conversation_id").getAsString() : "";
                        String readerId = obj.has("reader_id") ? obj.get("reader_id").getAsString() : "";
                        mainHandler.post(() -> {
                            if (listener != null && !manuallyClosed) {
                                listener.onReadReceipt(convId, readerId);
                            }
                        });
                    }
                } catch (Exception ignored) {
                    // Ignore malformed frames safely
                }
            }

            @Override
            public void onClosing(@NonNull WebSocket ws, int code, @NonNull String reason) {
                ws.close(1000, null);
            }

            @Override
            public void onClosed(@NonNull WebSocket ws, int code, @NonNull String reason) {
                scheduleReconnect();
            }

            @Override
            public void onFailure(@NonNull WebSocket ws, @NonNull Throwable t, @Nullable Response response) {
                scheduleReconnect();
            }
        });
    }

    private void scheduleReconnect() {
        if (manuallyClosed) {
            mainHandler.post(() -> {
                if (listener != null) {
                    listener.onDisconnected();
                }
            });
            return;
        }
        reconnectAttempt += 1;
        long delayMs = Math.min(15000L, 1500L * reconnectAttempt);
        mainHandler.post(() -> {
            if (listener != null && !manuallyClosed) {
                listener.onReconnecting();
            }
        });
        mainHandler.postDelayed(this::openSocket, delayMs);
    }
}
