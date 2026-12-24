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
import com.servicelink.app.models.Provider;
import com.servicelink.app.utils.Constants;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter for Administrator provider directory & verification review queue.
 */
public class AdminProviderAdapter extends RecyclerView.Adapter<AdminProviderAdapter.ViewHolder> {

    public interface OnProviderClickListener {
        void onProviderClick(Provider provider);
    }

    private final List<Provider> providers = new ArrayList<>();
    private final OnProviderClickListener listener;

    public AdminProviderAdapter(List<Provider> initialItems, OnProviderClickListener listener) {
        if (initialItems != null) {
            providers.addAll(initialItems);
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

    public void appendItems(List<Provider> moreItems) {
        if (moreItems == null || moreItems.isEmpty()) {
            return;
        }
        int start = providers.size();
        providers.addAll(moreItems);
        notifyItemRangeInserted(start, moreItems.size());
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_admin_provider, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Provider provider = providers.get(position);
        Context context = holder.itemView.getContext();

        holder.tvBusiness.setText(provider.getName());

        String ownerLine = provider.getFullName();
        if (!provider.getEmail().isEmpty()) {
            ownerLine = ownerLine.isEmpty() ? provider.getEmail() : (ownerLine + " • " + provider.getEmail());
        }
        holder.tvOwner.setText(ownerLine.isEmpty() ? "-" : ownerLine);

        String cats = provider.getCategories().isEmpty()
                ? provider.getSpecialty()
                : String.join(", ", provider.getCategories());
        if (!provider.getLocation().isEmpty()) {
            cats = cats.isEmpty() ? provider.getLocation() : (cats + " • " + provider.getLocation());
        }
        holder.tvCategories.setText(cats.isEmpty() ? "-" : cats);

        String date = provider.getCreatedAt();
        if (date.length() >= 10) {
            date = date.substring(0, 10);
        }
        holder.tvDate.setText(date.isEmpty() ? "" : ("Registered: " + date));
        holder.tvDate.setVisibility(date.isEmpty() ? View.GONE : View.VISIBLE);

        String status = provider.getVerificationStatus();
        int bgColor;
        int textColor;
        int labelRes;
        if (Constants.VERIFICATION_VERIFIED.equalsIgnoreCase(status)) {
            bgColor = R.color.status_completed_bg;
            textColor = R.color.status_completed_text;
            labelRes = R.string.verification_status_verified;
        } else if (Constants.VERIFICATION_REJECTED.equalsIgnoreCase(status)) {
            bgColor = R.color.status_rejected_bg;
            textColor = R.color.status_rejected_text;
            labelRes = R.string.verification_status_rejected;
        } else {
            bgColor = R.color.status_pending_bg;
            textColor = R.color.status_pending_text;
            labelRes = R.string.verification_status_pending;
        }
        holder.tvBadge.setText(labelRes);
        ViewCompat.setBackgroundTintList(
                holder.tvBadge,
                ColorStateList.valueOf(ContextCompat.getColor(context, bgColor))
        );
        holder.tvBadge.setTextColor(ContextCompat.getColor(context, textColor));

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

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvBusiness;
        final TextView tvBadge;
        final TextView tvOwner;
        final TextView tvCategories;
        final TextView tvDate;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvBusiness = itemView.findViewById(R.id.tvAdminProviderBusiness);
            tvBadge = itemView.findViewById(R.id.tvAdminProviderBadge);
            tvOwner = itemView.findViewById(R.id.tvAdminProviderOwner);
            tvCategories = itemView.findViewById(R.id.tvAdminProviderCategories);
            tvDate = itemView.findViewById(R.id.tvAdminProviderDate);
        }
    }
}
