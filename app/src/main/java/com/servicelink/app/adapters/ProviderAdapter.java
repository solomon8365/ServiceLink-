package com.servicelink.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.servicelink.app.R;
import com.servicelink.app.models.Provider;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter for recommended service providers on the customer dashboard.
 */
public class ProviderAdapter extends RecyclerView.Adapter<ProviderAdapter.ProviderViewHolder> {

    public interface OnProviderClickListener {
        void onProviderClick(Provider provider);
    }

    private final List<Provider> providers = new ArrayList<>();
    private final OnProviderClickListener listener;

    public ProviderAdapter(List<Provider> items, OnProviderClickListener listener) {
        if (items != null) {
            providers.addAll(items);
        }
        this.listener = listener;
    }

    public void updateItems(List<Provider> newItems) {
        providers.clear();
        if (newItems != null) {
            providers.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ProviderViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_provider_summary, parent, false);
        return new ProviderViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ProviderViewHolder holder, int position) {
        Provider provider = providers.get(position);
        holder.tvInitials.setText(provider.getInitials());
        String avatarUrl = provider.getAvatarUrl();
        if (avatarUrl != null && !avatarUrl.trim().isEmpty()) {
            holder.ivAvatar.setVisibility(View.VISIBLE);
            Glide.with(holder.itemView.getContext())
                    .load(avatarUrl)
                    .circleCrop()
                    .into(holder.ivAvatar);
        } else {
            Glide.with(holder.itemView.getContext()).clear(holder.ivAvatar);
            holder.ivAvatar.setVisibility(View.GONE);
        }
        holder.tvName.setText(provider.getName());
        String meta = provider.getSpecialty();
        if (!provider.getLocation().isEmpty()) {
            meta = meta.isEmpty() ? provider.getLocation() : (meta + " • " + provider.getLocation());
        }
        holder.tvSpecialty.setText(meta);
        String ratingText = String.format(Locale.US, "%.1f • %d jobs", provider.getRating(), provider.getCompletedJobs());
        if (provider.getDistanceKm() != null) {
            ratingText += String.format(Locale.US, " • %.1f km", provider.getDistanceKm());
        }
        holder.tvRating.setText(ratingText);
        holder.ivVerified.setVisibility(provider.isVerified() ? View.VISIBLE : View.GONE);

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onProviderClick(provider);
            }
        });
    }

    @Override
    public int getItemCount() {
        return providers.size();
    }

    static class ProviderViewHolder extends RecyclerView.ViewHolder {
        final TextView tvInitials;
        final ImageView ivAvatar;
        final TextView tvName;
        final TextView tvSpecialty;
        final TextView tvRating;
        final ImageView ivVerified;

        ProviderViewHolder(@NonNull View itemView) {
            super(itemView);
            tvInitials = itemView.findViewById(R.id.tvProviderInitials);
            ivAvatar = itemView.findViewById(R.id.ivProviderAvatar);
            tvName = itemView.findViewById(R.id.tvProviderName);
            tvSpecialty = itemView.findViewById(R.id.tvProviderSpecialty);
            tvRating = itemView.findViewById(R.id.tvProviderRating);
            ivVerified = itemView.findViewById(R.id.ivVerifiedBadge);
        }
    }
}
