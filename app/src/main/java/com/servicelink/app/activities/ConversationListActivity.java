package com.servicelink.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.servicelink.app.R;
import com.servicelink.app.adapters.ConversationAdapter;
import com.servicelink.app.models.Conversation;
import com.servicelink.app.models.MessagingApiDtos;
import com.servicelink.app.repositories.MessagingRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;

/**
 * Displays authenticated customer or provider conversations with unread counts and previews.
 */
public class ConversationListActivity extends AppCompatActivity {

    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressIndicator;
    private MaterialCardView cardError;
    private TextView tvError;
    private TextView tvEmpty;
    private RecyclerView rvConversations;

    private MessagingRepository messagingRepository;
    private ConversationAdapter adapter;
    private Call<MessagingApiDtos.ConversationsResponse> inFlightCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER, Constants.ROLE_PROVIDER) == null) {
            return;
        }
        setContentView(R.layout.activity_conversation_list);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        messagingRepository = new MessagingRepository(this);

        ImageButton btnBack = findViewById(R.id.btnConversationsBack);
        swipeRefreshLayout = findViewById(R.id.swipeConversations);
        progressIndicator = findViewById(R.id.progressConversations);
        cardError = findViewById(R.id.cardConversationsError);
        tvError = findViewById(R.id.tvConversationsError);
        MaterialButton btnRetry = findViewById(R.id.btnConversationsRetry);
        tvEmpty = findViewById(R.id.tvConversationsEmpty);
        rvConversations = findViewById(R.id.rvConversations);

        rvConversations.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ConversationAdapter(new ArrayList<>(), this::openChat);
        rvConversations.setAdapter(adapter);

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnRetry.setOnClickListener(v -> loadConversations());
        swipeRefreshLayout.setOnRefreshListener(this::loadConversations);

        loadConversations();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER, Constants.ROLE_PROVIDER) != null) {
            loadConversations();
        }
    }

    @Override
    protected void onDestroy() {
        if (inFlightCall != null) {
            inFlightCall.cancel();
            inFlightCall = null;
        }
        super.onDestroy();
    }

    private void loadConversations() {
        if (inFlightCall != null) {
            inFlightCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        if (!swipeRefreshLayout.isRefreshing()) {
            progressIndicator.setVisibility(View.VISIBLE);
        }

        inFlightCall = messagingRepository.getConversations(new MessagingRepository.ConversationsCallback() {
            @Override
            public void onSuccess(List<Conversation> conversations) {
                inFlightCall = null;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                progressIndicator.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                adapter.updateItems(conversations);
                boolean isEmpty = conversations == null || conversations.isEmpty();
                tvEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
                rvConversations.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onError(String message, int statusCode) {
                inFlightCall = null;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                progressIndicator.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void openChat(Conversation conversation) {
        if (conversation == null || conversation.getId().isEmpty()) {
            return;
        }
        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra(Constants.EXTRA_CONVERSATION_ID, conversation.getId());
        intent.putExtra(Constants.EXTRA_CONVERSATION_TITLE, conversation.getOtherParticipantName());
        startActivity(intent);
    }
}
