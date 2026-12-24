package com.servicelink.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.servicelink.app.R;
import com.servicelink.app.models.Conversation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter for customer/provider conversation threads.
 */
public class ConversationAdapter
        extends RecyclerView.Adapter<ConversationAdapter.ConversationViewHolder> {

    public interface OnConversationClickListener {
        void onConversationClick(Conversation conversation);
    }

    private final List<Conversation> conversations = new ArrayList<>();
    private final OnConversationClickListener listener;

    public ConversationAdapter(List<Conversation> initial, OnConversationClickListener listener) {
        if (initial != null) {
            conversations.addAll(initial);
        }
        this.listener = listener;
    }

    public void updateItems(List<Conversation> items) {
        conversations.clear();
        if (items != null) {
            conversations.addAll(items);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ConversationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_conversation, parent, false);
        return new ConversationViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ConversationViewHolder holder, int position) {
        Conversation item = conversations.get(position);
        String name = item.getOtherParticipantName().isEmpty()
                ? "Conversation"
                : item.getOtherParticipantName();
        holder.tvAvatar.setText(extractInitials(name));
        holder.tvName.setText(name);
        holder.tvTime.setText(formatShortTime(item.getLastMessageAt()));

        if (!item.getBookingCode().isEmpty()) {
            holder.tvBooking.setVisibility(View.VISIBLE);
            holder.tvBooking.setText(
                    holder.itemView.getContext().getString(R.string.messaging_booking_ref, item.getBookingCode()));
        } else {
            holder.tvBooking.setVisibility(View.GONE);
        }

        holder.tvPreview.setText(item.getLastMessagePreview().isEmpty()
                ? holder.itemView.getContext().getString(R.string.messaging_empty_chat)
                : item.getLastMessagePreview());

        int unread = item.getUnreadCount();
        if (unread > 0) {
            holder.tvUnread.setVisibility(View.VISIBLE);
            holder.tvUnread.setText(unread > 99 ? "99+" : String.valueOf(unread));
        } else {
            holder.tvUnread.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onConversationClick(item);
            }
        });
    }

    @Override
    public int getItemCount() {
        return conversations.size();
    }

    private static String extractInitials(String name) {
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) {
            return "?";
        }
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase(Locale.ROOT);
        }
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase(Locale.ROOT);
    }

    private static String formatShortTime(String isoTimestamp) {
        if (isoTimestamp == null || isoTimestamp.length() < 16) {
            return "";
        }
        int tIdx = isoTimestamp.indexOf('T');
        if (tIdx >= 0 && isoTimestamp.length() >= tIdx + 6) {
            return isoTimestamp.substring(tIdx + 1, tIdx + 6);
        }
        return isoTimestamp.substring(0, 10);
    }

    static class ConversationViewHolder extends RecyclerView.ViewHolder {
        final TextView tvAvatar;
        final TextView tvName;
        final TextView tvTime;
        final TextView tvBooking;
        final TextView tvPreview;
        final TextView tvUnread;

        ConversationViewHolder(@NonNull View itemView) {
            super(itemView);
            tvAvatar = itemView.findViewById(R.id.tvConversationAvatar);
            tvName = itemView.findViewById(R.id.tvConversationName);
            tvTime = itemView.findViewById(R.id.tvConversationTime);
            tvBooking = itemView.findViewById(R.id.tvConversationBooking);
            tvPreview = itemView.findViewById(R.id.tvConversationPreview);
            tvUnread = itemView.findViewById(R.id.tvConversationUnread);
        }
    }
}
