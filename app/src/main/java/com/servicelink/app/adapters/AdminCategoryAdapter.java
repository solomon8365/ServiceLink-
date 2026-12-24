package com.servicelink.app.adapters;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.servicelink.app.R;
import com.servicelink.app.models.Category;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter for Administrator category management with Edit and safe Delete actions.
 */
public class AdminCategoryAdapter extends RecyclerView.Adapter<AdminCategoryAdapter.ViewHolder> {

    public interface OnCategoryActionListener {
        void onEditCategory(Category category);

        void onDeleteCategory(Category category);
    }

    private final List<Category> categories = new ArrayList<>();
    private final OnCategoryActionListener listener;

    public AdminCategoryAdapter(List<Category> initialItems, OnCategoryActionListener listener) {
        if (initialItems != null) {
            categories.addAll(initialItems);
        }
        this.listener = listener;
    }

    public void updateItems(List<Category> newItems) {
        categories.clear();
        if (newItems != null) {
            categories.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_admin_category, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Category category = categories.get(position);
        Context context = holder.itemView.getContext();

        holder.tvName.setText(category.getName());
        holder.tvCount.setText(category.getServiceCount() + " services");

        if (category.getDescription().isEmpty()) {
            holder.tvDescription.setVisibility(View.GONE);
        } else {
            holder.tvDescription.setVisibility(View.VISIBLE);
            holder.tvDescription.setText(category.getDescription());
        }

        if (category.getImageUrl() != null && !category.getImageUrl().trim().isEmpty()) {
            Glide.with(context)
                    .load(category.getImageUrl())
                    .placeholder(category.getIconResId())
                    .error(category.getIconResId())
                    .circleCrop()
                    .into(holder.ivIcon);
        } else {
            holder.ivIcon.setImageResource(category.getIconResId());
        }

        boolean active = category.isActive();
        holder.tvStatus.setText(active ? R.string.status_active : R.string.status_inactive);
        int bgColor = active ? R.color.status_completed_bg : R.color.status_cancelled_bg;
        int textColor = active ? R.color.status_completed_text : R.color.status_cancelled_text;
        ViewCompat.setBackgroundTintList(
                holder.tvStatus,
                ColorStateList.valueOf(ContextCompat.getColor(context, bgColor))
        );
        holder.tvStatus.setTextColor(ContextCompat.getColor(context, textColor));

        holder.btnEdit.setOnClickListener(v -> {
            if (listener != null) {
                listener.onEditCategory(category);
            }
        });
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onEditCategory(category);
            }
        });
        holder.btnDelete.setOnClickListener(v -> {
            if (listener != null) {
                listener.onDeleteCategory(category);
            }
        });
    }

    @Override
    public int getItemCount() {
        return categories.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivIcon;
        final TextView tvName;
        final TextView tvStatus;
        final TextView tvCount;
        final TextView tvDescription;
        final MaterialButton btnEdit;
        final MaterialButton btnDelete;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivIcon = itemView.findViewById(R.id.ivAdminCategoryIcon);
            tvName = itemView.findViewById(R.id.tvAdminCategoryName);
            tvStatus = itemView.findViewById(R.id.tvAdminCategoryStatus);
            tvCount = itemView.findViewById(R.id.tvAdminCategoryCount);
            tvDescription = itemView.findViewById(R.id.tvAdminCategoryDescription);
            btnEdit = itemView.findViewById(R.id.btnAdminCategoryEdit);
            btnDelete = itemView.findViewById(R.id.btnAdminCategoryDelete);
        }
    }
}
