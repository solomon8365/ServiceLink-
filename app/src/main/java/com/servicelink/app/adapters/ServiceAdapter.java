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
import com.servicelink.app.R;
import com.servicelink.app.models.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter for service listing cards with Glide image loading and placeholders.
 */
public class ServiceAdapter extends RecyclerView.Adapter<ServiceAdapter.ServiceViewHolder> {

    public interface OnServiceClickListener {
        void onServiceClick(Service service);
    }

    private final List<Service> services = new ArrayList<>();
    private final OnServiceClickListener listener;

    public ServiceAdapter(List<Service> initialItems, OnServiceClickListener listener) {
        if (initialItems != null) {
            services.addAll(initialItems);
        }
        this.listener = listener;
    }

    public void updateItems(List<Service> newItems) {
        services.clear();
        if (newItems != null) {
            services.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    public void appendItems(List<Service> moreItems) {
        if (moreItems == null || moreItems.isEmpty()) {
            return;
        }
        int start = services.size();
        services.addAll(moreItems);
        notifyItemRangeInserted(start, moreItems.size());
    }

    @NonNull
    @Override
    public ServiceViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_service, parent, false);
        return new ServiceViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ServiceViewHolder holder, int position) {
        Service service = services.get(position);
        int fallbackIcon = service.getIconResId();
        String imageUrl = service.getImageUrl();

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

        holder.tvCategory.setText(service.getCategoryName().toUpperCase(Locale.ROOT));
        holder.tvTitle.setText(service.getTitle());
        holder.tvProvider.setText(service.getProviderName());
        holder.tvRating.setText(String.format(Locale.US, "%.1f (%d)", service.getRating(), service.getReviewCount()));
        String unit = service.getPriceUnit().isEmpty() ? "" : " " + service.getPriceUnit();
        holder.tvPrice.setText(String.format(Locale.US, "$%.2f%s", service.getPrice(), unit));

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onServiceClick(service);
            }
        });
    }

    @Override
    public int getItemCount() {
        return services.size();
    }

    static class ServiceViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivIcon;
        final TextView tvCategory;
        final TextView tvRating;
        final TextView tvTitle;
        final TextView tvProvider;
        final TextView tvPrice;

        ServiceViewHolder(@NonNull View itemView) {
            super(itemView);
            ivIcon = itemView.findViewById(R.id.ivServiceIcon);
            tvCategory = itemView.findViewById(R.id.tvServiceCategory);
            tvRating = itemView.findViewById(R.id.tvServiceRating);
            tvTitle = itemView.findViewById(R.id.tvServiceTitle);
            tvProvider = itemView.findViewById(R.id.tvProviderName);
            tvPrice = itemView.findViewById(R.id.tvServicePrice);
        }
    }
}
