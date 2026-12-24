package com.servicelink.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.servicelink.app.R;
import com.servicelink.app.models.Review;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Read-only RecyclerView adapter for displaying customer ratings and reviews to the Service Provider.
 */
public class ProviderReviewAdapter extends RecyclerView.Adapter<ProviderReviewAdapter.ViewHolder> {

    private final List<Review> reviews = new ArrayList<>();

    public ProviderReviewAdapter(List<Review> initialItems) {
        if (initialItems != null) {
            reviews.addAll(initialItems);
        }
    }

    public void updateItems(List<Review> newItems) {
        reviews.clear();
        if (newItems != null) {
            reviews.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_provider_review, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Review review = reviews.get(position);
        holder.tvCustomer.setText(review.getCustomerName());
        holder.tvRating.setText(String.format(Locale.US, "%d / 5", review.getRating()));

        if (!review.getServiceTitle().isEmpty()) {
            holder.tvService.setVisibility(View.VISIBLE);
            holder.tvService.setText(holder.itemView.getContext().getString(
                    R.string.related_service_format,
                    review.getServiceTitle()
            ));
        } else {
            holder.tvService.setVisibility(View.GONE);
        }

        holder.tvComment.setText(review.getComment());
        String date = review.getCreatedAt();
        if (date.length() >= 10) {
            date = date.substring(0, 10);
        }
        holder.tvDate.setText(date);
        holder.tvDate.setVisibility(date.isEmpty() ? View.GONE : View.VISIBLE);
    }

    @Override
    public int getItemCount() {
        return reviews.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvCustomer;
        final TextView tvRating;
        final TextView tvService;
        final TextView tvComment;
        final TextView tvDate;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvCustomer = itemView.findViewById(R.id.tvProviderReviewCustomer);
            tvRating = itemView.findViewById(R.id.tvProviderReviewRating);
            tvService = itemView.findViewById(R.id.tvProviderReviewService);
            tvComment = itemView.findViewById(R.id.tvProviderReviewComment);
            tvDate = itemView.findViewById(R.id.tvProviderReviewDate);
        }
    }
}
