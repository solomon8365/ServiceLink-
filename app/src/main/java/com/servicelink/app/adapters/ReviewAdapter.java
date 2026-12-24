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
 * RecyclerView adapter for customer reviews on Service Details and Provider Profile screens.
 */
public class ReviewAdapter extends RecyclerView.Adapter<ReviewAdapter.ReviewViewHolder> {

    private final List<Review> reviews = new ArrayList<>();

    public ReviewAdapter(List<Review> initialItems) {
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
    public ReviewViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_review, parent, false);
        return new ReviewViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ReviewViewHolder holder, int position) {
        Review review = reviews.get(position);
        holder.tvAuthor.setText(review.getCustomerName());
        holder.tvRating.setText(String.format(Locale.US, "%d / 5", review.getRating()));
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

    static class ReviewViewHolder extends RecyclerView.ViewHolder {
        final TextView tvAuthor;
        final TextView tvRating;
        final TextView tvComment;
        final TextView tvDate;

        ReviewViewHolder(@NonNull View itemView) {
            super(itemView);
            tvAuthor = itemView.findViewById(R.id.tvReviewAuthor);
            tvRating = itemView.findViewById(R.id.tvReviewRating);
            tvComment = itemView.findViewById(R.id.tvReviewComment);
            tvDate = itemView.findViewById(R.id.tvReviewDate);
        }
    }
}
