package com.servicelink.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.servicelink.app.R;
import com.servicelink.app.models.ChatMessage;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter for chat messages distinguishing outgoing vs incoming bubbles.
 */
public class ChatMessageAdapter
        extends RecyclerView.Adapter<ChatMessageAdapter.MessageViewHolder> {

    private final List<ChatMessage> messages = new ArrayList<>();
    private final String currentUserId;

    public ChatMessageAdapter(List<ChatMessage> initial, String currentUserId) {
        if (initial != null) {
            messages.addAll(initial);
        }
        this.currentUserId = currentUserId != null ? currentUserId : "";
    }

    public void replaceItems(List<ChatMessage> items) {
        messages.clear();
        if (items != null) {
            messages.addAll(items);
        }
        notifyDataSetChanged();
    }

    public void addOrUpdateMessage(ChatMessage message) {
        if (message == null || message.getId().isEmpty()) {
            return;
        }
        for (int i = 0; i < messages.size(); i++) {
            if (message.getId().equals(messages.get(i).getId())) {
                messages.set(i, message);
                notifyItemChanged(i);
                return;
            }
        }
        messages.add(message);
        notifyItemInserted(messages.size() - 1);
    }

    @NonNull
    @Override
    public MessageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_chat_message, parent, false);
        return new MessageViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MessageViewHolder holder, int position) {
        ChatMessage item = messages.get(position);
        boolean isOutgoing = !currentUserId.isEmpty() && currentUserId.equals(item.getSenderId());
        String timeText = formatShortTime(item.getCreatedAt());

        if (isOutgoing) {
            holder.cardOutgoing.setVisibility(View.VISIBLE);
            holder.cardIncoming.setVisibility(View.GONE);
            holder.tvOutgoingText.setText(item.getMessageText());
            holder.tvOutgoingTime.setText(timeText);
        } else {
            holder.cardOutgoing.setVisibility(View.GONE);
            holder.cardIncoming.setVisibility(View.VISIBLE);
            holder.tvIncomingText.setText(item.getMessageText());
            holder.tvIncomingTime.setText(timeText);
        }
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    private static String formatShortTime(String isoTimestamp) {
        if (isoTimestamp == null || isoTimestamp.length() < 16) {
            return "";
        }
        int tIdx = isoTimestamp.indexOf('T');
        if (tIdx >= 0 && isoTimestamp.length() >= tIdx + 6) {
            return isoTimestamp.substring(tIdx + 1, tIdx + 6);
        }
        return isoTimestamp;
    }

    static class MessageViewHolder extends RecyclerView.ViewHolder {
        final MaterialCardView cardOutgoing;
        final TextView tvOutgoingText;
        final TextView tvOutgoingTime;
        final MaterialCardView cardIncoming;
        final TextView tvIncomingText;
        final TextView tvIncomingTime;

        MessageViewHolder(@NonNull View itemView) {
            super(itemView);
            cardOutgoing = itemView.findViewById(R.id.cardOutgoingMessage);
            tvOutgoingText = itemView.findViewById(R.id.tvOutgoingText);
            tvOutgoingTime = itemView.findViewById(R.id.tvOutgoingTime);
            cardIncoming = itemView.findViewById(R.id.cardIncomingMessage);
            tvIncomingText = itemView.findViewById(R.id.tvIncomingText);
            tvIncomingTime = itemView.findViewById(R.id.tvIncomingTime);
        }
    }
}
