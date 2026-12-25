package com.servicelink.app.activities;

import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.servicelink.app.R;
import com.servicelink.app.adapters.ChatMessageAdapter;
import com.servicelink.app.models.ChatMessage;
import com.servicelink.app.models.Conversation;
import com.servicelink.app.models.MessagingApiDtos;
import com.servicelink.app.models.User;
import com.servicelink.app.network.ChatWebSocketClient;
import com.servicelink.app.repositories.MessagingRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;

/**
 * Real-time customer-provider chat screen backed by REST history/persistence
 * and OkHttp WebSocket delivery with automatic history recovery on reconnect.
 */
public class ChatActivity extends AppCompatActivity {

    private TextView tvTitle;
    private TextView tvStatus;
    private LinearProgressIndicator progressIndicator;
    private MaterialCardView cardError;
    private TextView tvError;
    private RecyclerView rvMessages;
    private TextView tvEmpty;
    private TextInputLayout tilInput;
    private TextInputEditText etInput;
    private MaterialButton btnSend;

    private MessagingRepository messagingRepository;
    private ChatMessageAdapter adapter;
    private ChatWebSocketClient webSocketClient;

    private String currentUserId = "";
    private String conversationId = "";
    private String bookingId = "";
    private String customerId = "";
    private String providerId = "";
    private String pendingFailedText = "";

    private Call<MessagingApiDtos.ConversationResponse> initCall;
    private Call<MessagingApiDtos.MessagesResponse> messagesCall;
    private Call<MessagingApiDtos.SendMessageResponse> sendCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        User currentUser = NavigationHelper.requireAuthenticatedRole(
                this, Constants.ROLE_CUSTOMER, Constants.ROLE_PROVIDER);
        if (currentUser == null) {
            return;
        }
        currentUserId = currentUser.getId();

        setContentView(R.layout.activity_chat);
        NavigationHelper.enableEdgeToEdgeWithIme(this, R.id.main);

        messagingRepository = new MessagingRepository(this);

        ImageButton btnBack = findViewById(R.id.btnChatBack);
        tvTitle = findViewById(R.id.tvChatTitle);
        tvStatus = findViewById(R.id.tvChatStatus);
        progressIndicator = findViewById(R.id.progressChat);
        cardError = findViewById(R.id.cardChatError);
        tvError = findViewById(R.id.tvChatError);
        MaterialButton btnRetry = findViewById(R.id.btnChatRetry);
        rvMessages = findViewById(R.id.rvChatMessages);
        tvEmpty = findViewById(R.id.tvChatEmpty);
        tilInput = findViewById(R.id.tilChatInput);
        etInput = findViewById(R.id.etChatInput);
        btnSend = findViewById(R.id.btnChatSend);

        conversationId = safeExtra(Constants.EXTRA_CONVERSATION_ID);
        bookingId = safeExtra(Constants.EXTRA_BOOKING_ID);
        customerId = safeExtra(Constants.EXTRA_CUSTOMER_ID);
        providerId = safeExtra(Constants.EXTRA_PROVIDER_ID);
        String titleExtra = safeExtra(Constants.EXTRA_CONVERSATION_TITLE);
        if (!titleExtra.isEmpty()) {
            tvTitle.setText(titleExtra);
        } else {
            tvTitle.setText(R.string.messaging_title);
        }

        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        rvMessages.setLayoutManager(lm);
        adapter = new ChatMessageAdapter(new ArrayList<>(), currentUserId);
        rvMessages.setAdapter(adapter);
        rvMessages.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (bottom < oldBottom && adapter.getItemCount() > 0) {
                rvMessages.post(this::scrollToLatest);
            }
        });

        webSocketClient = new ChatWebSocketClient(this, new ChatWebSocketClient.Listener() {
            @Override
            public void onConnected() {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvStatus.setText(R.string.messaging_connected);
                if (!conversationId.isEmpty()) {
                    loadMessages(false);
                }
            }

            @Override
            public void onReconnecting() {
                if (!isFinishing() || !isDestroyed()) {
                    tvStatus.setText(R.string.messaging_reconnecting);
                }
            }

            @Override
            public void onDisconnected() {
                if (!isFinishing() && !isDestroyed()) {
                    tvStatus.setText(R.string.messaging_reconnecting);
                }
            }

            @Override
            public void onNewMessage(ChatMessage message) {
                if (isFinishing() || isDestroyed() || message == null) {
                    return;
                }
                if (!conversationId.isEmpty() && !conversationId.equals(message.getConversationId())) {
                    return;
                }
                adapter.addOrUpdateMessage(message);
                tvEmpty.setVisibility(View.GONE);
                scrollToLatest();
                if (!currentUserId.equals(message.getSenderId())) {
                    messagingRepository.markRead(conversationId, null);
                }
            }

            @Override
            public void onReadReceipt(String convId, String readerId) {
                // Read receipt handled on next refresh
            }
        });

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnRetry.setOnClickListener(v -> {
            if (!pendingFailedText.isEmpty()) {
                sendMessageText(pendingFailedText);
            } else if (conversationId.isEmpty()) {
                resolveConversationAndLoad();
            } else {
                loadMessages(true);
            }
        });

        btnSend.setOnClickListener(v -> sendFromInput());
        etInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendFromInput();
                return true;
            }
            return false;
        });

        if (conversationId.isEmpty()) {
            resolveConversationAndLoad();
        } else {
            loadMessages(true);
            webSocketClient.connect(conversationId);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER, Constants.ROLE_PROVIDER);
    }

    @Override
    protected void onDestroy() {
        if (initCall != null) initCall.cancel();
        if (messagesCall != null) messagesCall.cancel();
        if (sendCall != null) sendCall.cancel();
        if (webSocketClient != null) webSocketClient.disconnect();
        super.onDestroy();
    }

    private void resolveConversationAndLoad() {
        if (initCall != null) {
            initCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        progressIndicator.setVisibility(View.VISIBLE);
        tvStatus.setText(R.string.messaging_connecting);

        initCall = messagingRepository.createOrGetConversation(
                customerId.isEmpty() ? null : customerId,
                providerId.isEmpty() ? null : providerId,
                bookingId.isEmpty() ? null : bookingId,
                new MessagingRepository.ConversationCallback() {
                    @Override
                    public void onSuccess(Conversation conversation) {
                        initCall = null;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        conversationId = conversation.getId();
                        if (!conversation.getOtherParticipantName().isEmpty()) {
                            tvTitle.setText(conversation.getOtherParticipantName());
                        }
                        loadMessages(true);
                        webSocketClient.connect(conversationId);
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        initCall = null;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        progressIndicator.setVisibility(View.GONE);
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    private void loadMessages(boolean showProgress) {
        if (conversationId.isEmpty()) {
            return;
        }
        if (messagesCall != null) {
            messagesCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        if (showProgress) {
            progressIndicator.setVisibility(View.VISIBLE);
        }

        messagesCall = messagingRepository.getMessages(
                conversationId,
                100,
                new MessagingRepository.MessagesCallback() {
                    @Override
                    public void onSuccess(Conversation conversation, List<ChatMessage> messages) {
                        messagesCall = null;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        progressIndicator.setVisibility(View.GONE);
                        if (conversation != null && !conversation.getOtherParticipantName().isEmpty()) {
                            tvTitle.setText(conversation.getOtherParticipantName());
                        }
                        adapter.replaceItems(messages);
                        boolean empty = messages == null || messages.isEmpty();
                        tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
                        if (!empty) {
                            scrollToLatest();
                            messagingRepository.markRead(conversationId, null);
                        }
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        messagesCall = null;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        progressIndicator.setVisibility(View.GONE);
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    private void sendFromInput() {
        String text = etInput.getText() == null ? "" : etInput.getText().toString().trim();
        if (text.isEmpty()) {
            tilInput.setError(getString(R.string.messaging_empty_message_error));
            return;
        }
        if (conversationId.isEmpty()) {
            tilInput.setError(getString(R.string.messaging_connecting));
            return;
        }
        tilInput.setError(null);
        etInput.setText("");
        sendMessageText(text);
    }

    private void sendMessageText(String text) {
        if (sendCall != null) {
            sendCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        pendingFailedText = text;
        btnSend.setEnabled(false);

        sendCall = messagingRepository.sendMessage(
                conversationId,
                text,
                new MessagingRepository.SendMessageCallback() {
                    @Override
                    public void onSuccess(ChatMessage message) {
                        sendCall = null;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        btnSend.setEnabled(true);
                        pendingFailedText = "";
                        adapter.addOrUpdateMessage(message);
                        tvEmpty.setVisibility(View.GONE);
                        scrollToLatest();
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        sendCall = null;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        btnSend.setEnabled(true);
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    private void scrollToLatest() {
        int count = adapter.getItemCount();
        if (count > 0) {
            rvMessages.post(() -> rvMessages.smoothScrollToPosition(count - 1));
        }
    }

    private String safeExtra(String key) {
        String val = getIntent().getStringExtra(key);
        return val != null ? val.trim() : "";
    }
}
