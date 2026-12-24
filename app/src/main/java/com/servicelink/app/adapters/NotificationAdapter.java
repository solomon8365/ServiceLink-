package com.servicelink.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.servicelink.app.R;
import com.servicelink.app.models.Notification;

import java.util.ArrayList;
import java.util.List;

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
        holder.tvTime.setText(item.getTimestamp() + " • " + item.getCategoryTag());
        holder.viewUnreadDot.setVisibility(item.isRead() ? View.INVISIBLE : View.VISIBLE);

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
        final TextView tvTitle;
        final TextView tvMessage;
        final TextView tvTime;
        final View viewUnreadDot;
        final ImageButton btnDelete;

        NotificationViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tvNotificationTitle);
            tvMessage = itemView.findViewById(R.id.tvNotificationMessage);
            tvTime = itemView.findViewById(R.id.tvNotificationTime);
            viewUnreadDot = itemView.findViewById(R.id.viewUnreadDot);
            btnDelete = itemView.findViewById(R.id.btnDeleteNotification);
        }
    }
}
