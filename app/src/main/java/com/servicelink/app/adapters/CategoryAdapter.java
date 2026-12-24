package com.servicelink.app.adapters;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.card.MaterialCardView;
import com.servicelink.app.R;
import com.servicelink.app.models.Category;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter for service category cards supporting remote images with vector fallbacks.
 */
public class CategoryAdapter extends RecyclerView.Adapter<CategoryAdapter.CategoryViewHolder> {

    public interface OnCategoryClickListener {
        void onCategoryClick(Category category);
    }

    private final List<Category> categories = new ArrayList<>();
    private final OnCategoryClickListener listener;
    private String selectedCategoryIdOrName = "";

    public CategoryAdapter(List<Category> initialItems, OnCategoryClickListener listener) {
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

    public void setSelectedCategoryName(String categoryKey) {
        this.selectedCategoryIdOrName = categoryKey == null ? "" : categoryKey;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public CategoryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_category, parent, false);
        return new CategoryViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CategoryViewHolder holder, int position) {
        Category category = categories.get(position);
        holder.tvName.setText(category.getName());
        holder.tvCount.setText(category.getServiceCount() + " services");

        int fallbackIcon = category.getIconResId();
        String imageUrl = category.getImageUrl();
        if (imageUrl != null && !imageUrl.trim().isEmpty()) {
            ImageViewCompat.setImageTintList(holder.ivIcon, null);
            Glide.with(holder.itemView.getContext())
                    .load(imageUrl)
                    .placeholder(fallbackIcon)
                    .error(fallbackIcon)
                    .centerCrop()
                    .into(holder.ivIcon);
        } else {
            Glide.with(holder.itemView.getContext()).clear(holder.ivIcon);
            holder.ivIcon.setImageResource(fallbackIcon);
            ImageViewCompat.setImageTintList(
                    holder.ivIcon,
                    ColorStateList.valueOf(ContextCompat.getColor(holder.itemView.getContext(), R.color.brand_blue))
            );
        }

        boolean isSelected = (!selectedCategoryIdOrName.isEmpty())
                && (category.getName().equalsIgnoreCase(selectedCategoryIdOrName)
                || category.getId().equalsIgnoreCase(selectedCategoryIdOrName));
        int strokeColor = ContextCompat.getColor(
                holder.itemView.getContext(),
                isSelected ? R.color.brand_blue : R.color.border_subtle
        );
        holder.card.setStrokeColor(strokeColor);
        holder.card.setStrokeWidth(isSelected ? 4 : 2);

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onCategoryClick(category);
            }
        });
    }

    @Override
    public int getItemCount() {
        return categories.size();
    }

    static class CategoryViewHolder extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final ImageView ivIcon;
        final TextView tvName;
        final TextView tvCount;

        CategoryViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.cardCategory);
            ivIcon = itemView.findViewById(R.id.ivCategoryIcon);
            tvName = itemView.findViewById(R.id.tvCategoryName);
            tvCount = itemView.findViewById(R.id.tvCategoryCount);
        }
    }
}
