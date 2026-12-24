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
import com.servicelink.app.models.ServiceRecommendation;
import com.servicelink.app.utils.IconMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter for explainable service recommendation cards.
 * Card and action both navigate to the existing service details/booking screen.
 */
public class ServiceRecommendationAdapter
        extends RecyclerView.Adapter<ServiceRecommendationAdapter.RecommendationViewHolder> {

    public interface OnRecommendationClickListener {
        void onRecommendationClick(ServiceRecommendation recommendation);
    }

    private final List<ServiceRecommendation> recommendations = new ArrayList<>();
    private final OnRecommendationClickListener listener;

    public ServiceRecommendationAdapter(
            List<ServiceRecommendation> initialItems,
            OnRecommendationClickListener listener
    ) {
        if (initialItems != null) {
            recommendations.addAll(initialItems);
        }
        this.listener = listener;
    }

    public void updateItems(List<ServiceRecommendation> newItems) {
        recommendations.clear();
        if (newItems != null) {
            recommendations.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public RecommendationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_service_recommendation, parent, false);
        return new RecommendationViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RecommendationViewHolder holder, int position) {
        ServiceRecommendation item = recommendations.get(position);
        String imageUrl = item.getService() != null ? item.getService().getImageUrl() : null;
        int fallbackIcon = IconMapper.resolveCategoryIcon(null, item.getCategoryName());

        if (imageUrl != null && !imageUrl.trim().isEmpty()) {
            ImageViewCompat.setImageTintList(holder.ivImage, null);
            Glide.with(holder.itemView.getContext())
                    .load(imageUrl)
                    .placeholder(fallbackIcon)
                    .error(fallbackIcon)
                    .centerCrop()
                    .into(holder.ivImage);
        } else {
            Glide.with(holder.itemView.getContext()).clear(holder.ivImage);
            holder.ivImage.setImageResource(fallbackIcon);
            ImageViewCompat.setImageTintList(
                    holder.ivImage,
                    ColorStateList.valueOf(ContextCompat.getColor(holder.itemView.getContext(), R.color.brand_blue))
            );
        }

        String categoryName = item.getCategoryName();
        holder.tvCategory.setText(categoryName.isEmpty()
                ? ""
                : categoryName.toUpperCase(Locale.ROOT));
        holder.tvTitle.setText(item.getServiceTitle());
        holder.tvProvider.setText(item.getProviderName());
        holder.tvVerified.setVisibility(item.isVerified() ? View.VISIBLE : View.GONE);
        holder.tvRating.setText(String.format(
                Locale.US, "%.1f (%d)", item.getProviderRating(), item.getProviderReviewCount()));
        holder.tvPrice.setText(formatPrice(item.getPrice(), item.getPriceUnit(), item.getCurrency()));
        holder.tvScore.setText(String.format(
                Locale.US, "%.0f%%", Math.max(0, Math.min(100, item.getRecommendationScore()))));
        holder.tvReason.setText(item.getRecommendationReason());

        View.OnClickListener click = v -> {
            if (listener != null) {
                listener.onRecommendationClick(item);
            }
        };
        holder.itemView.setOnClickListener(click);
        holder.btnDetails.setOnClickListener(click);
    }

    @Override
    public int getItemCount() {
        return recommendations.size();
    }

    /**
     * Formats price without inventing a currency symbol when the backend does not provide one.
     */
    public static String formatPrice(double price, String priceUnit, String currency) {
        String unit = (priceUnit != null && !priceUnit.trim().isEmpty())
                ? " " + priceUnit.trim()
                : "";
        String normalizedCurrency = currency != null ? currency.trim().toUpperCase(Locale.ROOT) : "";
        if ("USD".equals(normalizedCurrency)) {
            return String.format(Locale.US, "$%.2f%s", price, unit);
        }
        if (!normalizedCurrency.isEmpty()) {
            return String.format(Locale.US, "%s %.2f%s", normalizedCurrency, price, unit);
        }
        return String.format(Locale.US, "%.2f%s", price, unit);
    }

    static class RecommendationViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivImage;
        final TextView tvCategory;
        final TextView tvTitle;
        final TextView tvScore;
        final TextView tvProvider;
        final TextView tvVerified;
        final TextView tvRating;
        final TextView tvPrice;
        final TextView tvReason;
        final View btnDetails;

        RecommendationViewHolder(@NonNull View itemView) {
            super(itemView);
            ivImage = itemView.findViewById(R.id.ivRecommendationImage);
            tvCategory = itemView.findViewById(R.id.tvRecommendationCategory);
            tvTitle = itemView.findViewById(R.id.tvRecommendationTitle);
            tvScore = itemView.findViewById(R.id.tvRecommendationScore);
            tvProvider = itemView.findViewById(R.id.tvRecommendationProvider);
            tvVerified = itemView.findViewById(R.id.tvRecommendationVerified);
            tvRating = itemView.findViewById(R.id.tvRecommendationRating);
            tvPrice = itemView.findViewById(R.id.tvRecommendationPrice);
            tvReason = itemView.findViewById(R.id.tvRecommendationReason);
            btnDetails = itemView.findViewById(R.id.btnRecommendationDetails);
        }
    }
}
