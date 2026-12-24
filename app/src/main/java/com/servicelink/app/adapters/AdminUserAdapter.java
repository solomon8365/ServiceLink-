package com.servicelink.app.adapters;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.servicelink.app.R;
import com.servicelink.app.models.User;
import com.servicelink.app.utils.Constants;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter for Administrator user management list.
 */
public class AdminUserAdapter extends RecyclerView.Adapter<AdminUserAdapter.ViewHolder> {

    public interface OnUserClickListener {
        void onUserClick(User user);
    }

    private final List<User> users = new ArrayList<>();
    private final OnUserClickListener listener;

    public AdminUserAdapter(List<User> initialItems, OnUserClickListener listener) {
        if (initialItems != null) {
            users.addAll(initialItems);
        }
        this.listener = listener;
    }

    public void updateItems(List<User> newItems) {
        users.clear();
        if (newItems != null) {
            users.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    public void appendItems(List<User> moreItems) {
        if (moreItems == null || moreItems.isEmpty()) {
            return;
        }
        int start = users.size();
        users.addAll(moreItems);
        notifyItemRangeInserted(start, moreItems.size());
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_admin_user, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        User user = users.get(position);
        Context context = holder.itemView.getContext();

        holder.tvInitials.setText(user.getInitials());
        holder.tvName.setText(user.getFullName());
        holder.tvEmail.setText(user.getEmail());

        String roleLabel = formatRole(context, user.getRole());
        String joined = user.getCreatedAt();
        if (joined.length() >= 10) {
            joined = joined.substring(0, 10);
        }
        holder.tvMeta.setText(joined.isEmpty() ? roleLabel : (roleLabel + " • Joined " + joined));

        boolean active = user.isActive();
        holder.tvStatus.setText(active ? R.string.user_status_active : R.string.user_status_inactive);
        int bgColor = active ? R.color.status_completed_bg : R.color.status_rejected_bg;
        int textColor = active ? R.color.status_completed_text : R.color.status_rejected_text;
        ViewCompat.setBackgroundTintList(
                holder.tvStatus,
                ColorStateList.valueOf(ContextCompat.getColor(context, bgColor))
        );
        holder.tvStatus.setTextColor(ContextCompat.getColor(context, textColor));

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onUserClick(user);
            }
        });
    }

    private String formatRole(Context context, String rawRole) {
        String normalized = Constants.normalizeRole(rawRole);
        if (Constants.ROLE_PROVIDER.equals(normalized)) {
            return context.getString(R.string.role_provider);
        } else if (Constants.ROLE_ADMIN.equals(normalized)) {
            return context.getString(R.string.role_admin);
        }
        return context.getString(R.string.role_customer);
    }

    @Override
    public int getItemCount() {
        return users.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvInitials;
        final TextView tvName;
        final TextView tvStatus;
        final TextView tvEmail;
        final TextView tvMeta;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvInitials = itemView.findViewById(R.id.tvAdminUserInitials);
            tvName = itemView.findViewById(R.id.tvAdminUserName);
            tvStatus = itemView.findViewById(R.id.tvAdminUserStatus);
            tvEmail = itemView.findViewById(R.id.tvAdminUserEmail);
            tvMeta = itemView.findViewById(R.id.tvAdminUserMeta);
        }
    }
}
