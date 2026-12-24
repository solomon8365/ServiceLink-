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
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.servicelink.app.R;
import com.servicelink.app.models.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter for the Service Provider's Manage Services list with Edit and Delete controls.
 */
public class ProviderServiceAdapter extends RecyclerView.Adapter<ProviderServiceAdapter.ViewHolder> {

    public interface OnProviderServiceListener {
        void onEditService(Service service);

        void onDeleteService(Service service);
    }

    private final List<Service> services = new ArrayList<>();
    private final OnProviderServiceListener listener;

    public ProviderServiceAdapter(List<Service> initialItems, OnProviderServiceListener listener) {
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

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_provider_service, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Service service = services.get(position);
        Context context = holder.itemView.getContext();
        int fallbackIcon = service.getIconResId();
        String imageUrl = service.getImageUrl();

        if (imageUrl != null && !imageUrl.trim().isEmpty()) {
            holder.ivImage.setPadding(0, 0, 0, 0);
            ImageViewCompat.setImageTintList(holder.ivImage, null);
            Glide.with(context)
                    .load(imageUrl)
                    .placeholder(fallbackIcon)
                    .error(fallbackIcon)
                    .centerCrop()
                    .into(holder.ivImage);
        } else {
            Glide.with(context).clear(holder.ivImage);
            int pad = context.getResources().getDimensionPixelSize(R.dimen.spacing_md);
            holder.ivImage.setPadding(pad, pad, pad, pad);
            holder.ivImage.setImageResource(fallbackIcon);
            ImageViewCompat.setImageTintList(
                    holder.ivImage,
                    ColorStateList.valueOf(ContextCompat.getColor(context, R.color.brand_blue))
            );
        }

        holder.tvCategory.setText(service.getCategoryName().toUpperCase(Locale.ROOT));
        holder.tvTitle.setText(service.getTitle());
        String unit = service.getPriceUnit().isEmpty() ? "" : " " + service.getPriceUnit();
        holder.tvPrice.setText(String.format(Locale.US, "$%.2f%s", service.getPrice(), unit));

        if (service.isActive()) {
            holder.tvStatus.setText(R.string.status_active);
            ViewCompat.setBackgroundTintList(
                    holder.tvStatus,
                    ColorStateList.valueOf(ContextCompat.getColor(context, R.color.status_completed_bg))
            );
            holder.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.status_completed_text));
        } else {
            holder.tvStatus.setText(R.string.status_inactive);
            ViewCompat.setBackgroundTintList(
                    holder.tvStatus,
                    ColorStateList.valueOf(ContextCompat.getColor(context, R.color.status_cancelled_bg))
            );
            holder.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.status_cancelled_text));
        }

        holder.btnEdit.setOnClickListener(v -> {
            if (listener != null) {
                listener.onEditService(service);
            }
        });
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onEditService(service);
            }
        });
        holder.btnDelete.setOnClickListener(v -> {
            if (listener != null) {
                listener.onDeleteService(service);
            }
        });
    }

    @Override
    public int getItemCount() {
        return services.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivImage;
        final TextView tvCategory;
        final TextView tvStatus;
        final TextView tvTitle;
        final TextView tvPrice;
        final MaterialButton btnEdit;
        final MaterialButton btnDelete;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivImage = itemView.findViewById(R.id.ivProviderServiceImage);
            tvCategory = itemView.findViewById(R.id.tvProviderServiceCategory);
            tvStatus = itemView.findViewById(R.id.tvProviderServiceStatus);
            tvTitle = itemView.findViewById(R.id.tvProviderServiceTitle);
            tvPrice = itemView.findViewById(R.id.tvProviderServicePrice);
            btnEdit = itemView.findViewById(R.id.btnEditService);
            btnDelete = itemView.findViewById(R.id.btnDeleteService);
        }
    }
}
