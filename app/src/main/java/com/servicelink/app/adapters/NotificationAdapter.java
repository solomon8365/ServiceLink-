package com.servicelink.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.servicelink.app.R;
import com.servicelink.app.models.Notification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter for user notifications loaded from the REST API.
 */
public class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.NotificationViewHolder> {

    public interface OnNotificationClickListener {
        void onNotificationClick(Notification notification, int position);

        void onNotificationDelete(Notification notification, int position);
    }

    private final List<Notification> notifications = new ArrayList<>();
    private final OnNotificationClickListener listener;

    public NotificationAdapter(List<Notification> items, OnNotificationClickListener listener) {
        if (items != null) {
            notifications.addAll(items);
        }
        this.listener = listener;
    }

    public void updateItems(List<Notification> newItems) {
        notifications.clear();
        if (newItems != null) {
            notifications.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    public void markAllRead() {
        for (Notification notification : notifications) {
            notification.setRead(true);
        }
        notifyDataSetChanged();
    }

    public void removeAt(int position) {
        if (position >= 0 && position < notifications.size()) {
            notifications.remove(position);
            notifyItemRemoved(position);
            notifyItemRangeChanged(position, notifications.size() - position);
        }
    }

    public int countUnread() {
        int count = 0;
        for (Notification notification : notifications) {
            if (!notification.isRead()) {
                count++;
            }
        }
        return count;
    }

    @NonNull
    @Override
    public NotificationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_notification, parent, false);
        return new NotificationViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull NotificationViewHolder holder, int position) {
        Notification item = notifications.get(position);
        holder.tvTitle.setText(item.getTitle());
        holder.tvMessage.setText(item.getMessage());
        holder.tvTime.setText(item.getTimestamp());
        String cat = item.getCategoryTag();
        if (cat != null && !cat.trim().isEmpty()) {
            holder.tvCategory.setVisibility(View.VISIBLE);
            holder.tvCategory.setText(cat.trim());
        } else {
            holder.tvCategory.setVisibility(View.GONE);
        }

        boolean unread = !item.isRead();
        holder.viewUnreadDot.setVisibility(unread ? View.VISIBLE : View.GONE);
        holder.cardNotification.setCardBackgroundColor(ContextCompat.getColor(
                holder.itemView.getContext(),
                unread ? R.color.forest_soft_mint : R.color.white
        ));
        holder.cardNotification.setStrokeColor(ContextCompat.getColor(
                holder.itemView.getContext(),
                unread ? R.color.forest_sage : R.color.border_subtle
        ));

        String lowerType = (item.getType() + " " + cat).toLowerCase(Locale.ROOT);
        int iconRes = R.drawable.ic_notifications;
        if (lowerType.contains("booking")) {
            iconRes = R.drawable.ic_bookings;
        } else if (lowerType.contains("verif")) {
            iconRes = R.drawable.ic_verified;
        } else if (lowerType.contains("complaint") || lowerType.contains("dispute") || lowerType.contains("moderation")) {
            iconRes = R.drawable.ic_complaints;
        }
        holder.ivIcon.setImageResource(iconRes);

        holder.itemView.setOnClickListener(v -> {
            int adapterPos = holder.getBindingAdapterPosition();
            if (listener != null && adapterPos != RecyclerView.NO_POSITION) {
                listener.onNotificationClick(notifications.get(adapterPos), adapterPos);
            }
        });

        holder.btnDelete.setOnClickListener(v -> {
            int adapterPos = holder.getBindingAdapterPosition();
            if (listener != null && adapterPos != RecyclerView.NO_POSITION) {
                listener.onNotificationDelete(notifications.get(adapterPos), adapterPos);
            }
        });
    }

    @Override
    public int getItemCount() {
        return notifications.size();
    }

    static class NotificationViewHolder extends RecyclerView.ViewHolder {
        final MaterialCardView cardNotification;
        final ImageView ivIcon;
        final TextView tvTitle;
        final TextView tvMessage;
        final TextView tvCategory;
        final TextView tvTime;
        final View viewUnreadDot;
        final ImageButton btnDelete;

        NotificationViewHolder(@NonNull View itemView) {
            super(itemView);
            cardNotification = itemView.findViewById(R.id.cardNotification);
            ivIcon = itemView.findViewById(R.id.ivNotificationIcon);
            tvTitle = itemView.findViewById(R.id.tvNotificationTitle);
            tvMessage = itemView.findViewById(R.id.tvNotificationMessage);
            tvCategory = itemView.findViewById(R.id.tvNotificationCategory);
            tvTime = itemView.findViewById(R.id.tvNotificationTime);
            viewUnreadDot = itemView.findViewById(R.id.viewUnreadDot);
            btnDelete = itemView.findViewById(R.id.btnDeleteNotification);
        }
    }
}
