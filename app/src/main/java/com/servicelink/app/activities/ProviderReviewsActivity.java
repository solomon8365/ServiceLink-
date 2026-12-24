package com.servicelink.app.activities;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.servicelink.app.R;
import com.servicelink.app.adapters.ProviderReviewAdapter;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.Review;
import com.servicelink.app.models.User;
import com.servicelink.app.repositories.ProviderRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.Collections;
import java.util.List;

import retrofit2.Call;

/**
 * Displays read-only customer ratings and reviews for the authenticated Service Provider.
 */
public class ProviderReviewsActivity extends AppCompatActivity {

    private ProviderRepository providerRepository;
    private ProviderReviewAdapter adapter;

    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private TextView tvSummary;
    private LinearLayout emptyStateContainer;

    private Call<CustomerApiResponses.ReviewsResponse> reviewsCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        User currentUser = NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER);
        if (currentUser == null) {
            return;
        }
        setContentView(R.layout.activity_provider_reviews);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        providerRepository = new ProviderRepository(this);

        ImageButton btnBack = findViewById(R.id.btnProviderReviewsBack);
        swipeRefreshLayout = findViewById(R.id.swipeProviderReviews);
        progressBar = findViewById(R.id.progressProviderReviews);
        cardError = findViewById(R.id.cardProviderReviewsError);
        tvError = findViewById(R.id.tvProviderReviewsError);
        MaterialButton btnRetry = findViewById(R.id.btnProviderReviewsRetry);
        tvSummary = findViewById(R.id.tvProviderReviewsSummary);
        RecyclerView rvReviews = findViewById(R.id.rvProviderReviews);
        emptyStateContainer = findViewById(R.id.emptyStateContainer);

        TextView tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        TextView tvEmptyMessage = findViewById(R.id.tvEmptyMessage);
        tvEmptyTitle.setText(R.string.no_reviews_yet);
        tvEmptyMessage.setText(R.string.provider_reviews_readonly_note);
        tvSummary.setText(getString(R.string.average_rating_summary, 0.0, 0));

        rvReviews.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ProviderReviewAdapter(Collections.emptyList());
        rvReviews.setAdapter(adapter);

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnRetry.setOnClickListener(v -> loadReviews());
        swipeRefreshLayout.setOnRefreshListener(this::loadReviews);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER) != null) {
            loadReviews();
        }
    }

    private void loadReviews() {
        if (reviewsCall != null) {
            reviewsCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        if (!swipeRefreshLayout.isRefreshing()) {
            progressBar.setVisibility(View.VISIBLE);
        }

        reviewsCall = providerRepository.getProviderReviews(1, 50, new ProviderRepository.ReviewsCallback() {
            @Override
            public void onSuccess(List<Review> reviews, double averageRating, int totalReviews) {
                reviewsCall = null;
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                int count = totalReviews > 0 ? totalReviews : (reviews != null ? reviews.size() : 0);
                tvSummary.setText(getString(R.string.average_rating_summary, averageRating, count));
                adapter.updateItems(reviews);
                emptyStateContainer.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message, int statusCode) {
                reviewsCall = null;
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
                if (adapter.getItemCount() == 0) {
                    emptyStateContainer.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    @Override
    protected void onDestroy() {
        if (reviewsCall != null) {
            reviewsCall.cancel();
        }
        super.onDestroy();
    }
}
