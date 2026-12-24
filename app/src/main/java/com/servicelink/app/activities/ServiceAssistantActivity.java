package com.servicelink.app.activities;

import android.content.Intent;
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
import com.servicelink.app.adapters.AssistantMessageAdapter;
import com.servicelink.app.models.AssistantChatResponse;
import com.servicelink.app.models.AssistantMessage;
import com.servicelink.app.models.ServiceRecommendation;
import com.servicelink.app.repositories.ServiceRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import retrofit2.Call;

/**
 * Customer-facing conversational service assistant powered by the rule-based
 * backend intent parser and Stage 1 explainable recommendation engine.
 */
public class ServiceAssistantActivity extends AppCompatActivity {

    private RecyclerView rvMessages;
    private LinearProgressIndicator progressIndicator;
    private MaterialCardView cardError;
    private TextView tvError;
    private TextInputLayout tilInput;
    private TextInputEditText etInput;
    private MaterialButton btnSend;

    private ServiceRepository serviceRepository;
    private AssistantMessageAdapter adapter;

    private String conversationId = UUID.randomUUID().toString();
    private String lastFailedMessage = "";
    private boolean pendingResetContext = false;
    private Call<AssistantChatResponse> inFlightCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER) == null) {
            return;
        }
        setContentView(R.layout.activity_service_assistant);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        serviceRepository = new ServiceRepository(this);

        ImageButton btnBack = findViewById(R.id.btnAssistantBack);
        MaterialButton btnReset = findViewById(R.id.btnAssistantReset);
        MaterialButton btnRetry = findViewById(R.id.btnAssistantRetry);
        rvMessages = findViewById(R.id.rvAssistantMessages);
        progressIndicator = findViewById(R.id.progressAssistant);
        cardError = findViewById(R.id.cardAssistantError);
        tvError = findViewById(R.id.tvAssistantError);
        tilInput = findViewById(R.id.tilAssistantInput);
        etInput = findViewById(R.id.etAssistantInput);
        btnSend = findViewById(R.id.btnAssistantSend);

        rvMessages.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AssistantMessageAdapter(new ArrayList<>(), new AssistantMessageAdapter.AssistantListener() {
            @Override
            public void onRecommendationClick(ServiceRecommendation recommendation) {
                openRecommendationDetails(recommendation);
            }

            @Override
            public void onSuggestionClick(String suggestion) {
                submitMessage(suggestion, true);
            }
        });
        rvMessages.setAdapter(adapter);

        seedWelcomeMessage();

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnReset.setOnClickListener(v -> resetConversation());
        btnRetry.setOnClickListener(v -> {
            if (!lastFailedMessage.isEmpty()) {
                submitMessage(lastFailedMessage, false);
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
    }

    @Override
    protected void onResume() {
        super.onResume();
        NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER);
    }

    @Override
    protected void onDestroy() {
        if (inFlightCall != null) {
            inFlightCall.cancel();
            inFlightCall = null;
        }
        super.onDestroy();
    }

    private void seedWelcomeMessage() {
        List<String> starterSuggestions = Arrays.asList(
                "I need a plumber",
                "Find a cleaning service",
                "I need an electrician"
        );
        adapter.replaceMessages(Collections.singletonList(
                AssistantMessage.assistant(
                        getString(R.string.assistant_welcome_message),
                        Collections.emptyList(),
                        starterSuggestions
                )
        ));
    }

    private void resetConversation() {
        if (inFlightCall != null) {
            inFlightCall.cancel();
            inFlightCall = null;
        }
        conversationId = UUID.randomUUID().toString();
        pendingResetContext = true;
        lastFailedMessage = "";
        setLoading(false);
        cardError.setVisibility(View.GONE);
        tilInput.setError(null);
        seedWelcomeMessage();
    }

    private void sendFromInput() {
        String text = etInput.getText() == null ? "" : etInput.getText().toString().trim();
        if (text.isEmpty()) {
            tilInput.setError(getString(R.string.assistant_error_empty_message));
            return;
        }
        tilInput.setError(null);
        etInput.setText("");
        submitMessage(text, true);
    }

    private void submitMessage(String message, boolean appendUserBubble) {
        if (inFlightCall != null) {
            inFlightCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        lastFailedMessage = message;

        if (appendUserBubble) {
            adapter.addMessage(AssistantMessage.user(message));
            scrollToBottom();
        }

        setLoading(true);
        boolean reset = pendingResetContext;
        pendingResetContext = false;

        inFlightCall = serviceRepository.chatWithAssistant(
                message,
                conversationId,
                reset,
                new ServiceRepository.AssistantChatCallback() {
                    @Override
                    public void onSuccess(AssistantChatResponse response) {
                        inFlightCall = null;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        setLoading(false);
                        lastFailedMessage = "";
                        String replyText = response.getMessage().isEmpty()
                                ? getString(R.string.assistant_no_results)
                                : response.getMessage();
                        adapter.addMessage(AssistantMessage.assistant(
                                replyText,
                                response.getRecommendations(),
                                response.getSuggestions()
                        ));
                        scrollToBottom();
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        inFlightCall = null;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        setLoading(false);
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    private void setLoading(boolean loading) {
        progressIndicator.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnSend.setEnabled(!loading);
    }

    private void scrollToBottom() {
        int count = adapter.getItemCount();
        if (count > 0) {
            rvMessages.post(() -> rvMessages.smoothScrollToPosition(count - 1));
        }
    }

    private void openRecommendationDetails(ServiceRecommendation recommendation) {
        if (recommendation == null || recommendation.getService() == null) {
            return;
        }
        Intent intent = new Intent(this, ServiceDetailsActivity.class);
        intent.putExtra(Constants.EXTRA_SERVICE_ID, recommendation.getServiceId());
        intent.putExtra(Constants.EXTRA_SERVICE, recommendation.getService());
        startActivity(intent);
    }
}
