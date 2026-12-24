package com.servicelink.app.utils;

import android.app.Activity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.servicelink.app.R;
import com.servicelink.app.adapters.ServiceRecommendationAdapter;
import com.servicelink.app.models.ServiceRecommendation;
import com.servicelink.app.repositories.ServiceRepository;

import java.util.function.Consumer;

import retrofit2.Call;

/**
 * Shared loading/empty/error/retry state controller for the explainable
 * recommendations section embedded in Customer Home and Explore.
 */
public class RecommendationSectionController {

    private final Activity activity;
    private final ServiceRepository serviceRepository;
    private final Consumer<ServiceRecommendation> onOpenDetails;

    private final LinearLayout section;
    private final LinearProgressIndicator progress;
    private final TextView emptyView;
    private final MaterialCardView errorCard;
    private final TextView errorText;
    private final RecyclerView recyclerView;
    private final ServiceRecommendationAdapter adapter;

    private Runnable retryAction;
    private Call<com.servicelink.app.models.CustomerApiResponses.RecommendationsResponse> call;

    public RecommendationSectionController(
            Activity activity,
            View root,
            ServiceRepository serviceRepository,
            Consumer<ServiceRecommendation> onOpenDetails
    ) {
        this.activity = activity;
        this.serviceRepository = serviceRepository;
        this.onOpenDetails = onOpenDetails;

        section = root.findViewById(R.id.sectionRecommendations);
        progress = root.findViewById(R.id.progressRecommendations);
        emptyView = root.findViewById(R.id.tvRecommendationsEmpty);
        errorCard = root.findViewById(R.id.cardRecommendationsError);
        errorText = root.findViewById(R.id.tvRecommendationsError);
        recyclerView = root.findViewById(R.id.rvRecommendations);

        recyclerView.setLayoutManager(
                new LinearLayoutManager(activity, LinearLayoutManager.HORIZONTAL, false));
        adapter = new ServiceRecommendationAdapter(new java.util.ArrayList<>(), onOpenDetails::accept);
        recyclerView.setAdapter(adapter);

        root.findViewById(R.id.btnRecommendationsRetry).setOnClickListener(v -> {
            if (retryAction != null) {
                retryAction.run();
            }
        });
    }

    public void setTitle(int titleResId) {
        TextView title = section.findViewById(R.id.tvRecommendationsTitle);
        if (title != null) {
            title.setText(titleResId);
        }
    }

    public void load(String categoryId, String location, Double minPrice, Double maxPrice) {
        cancel();
        retryAction = () -> load(categoryId, location, minPrice, maxPrice);

        section.setVisibility(View.VISIBLE);
        progress.setVisibility(View.VISIBLE);
        emptyView.setVisibility(View.GONE);
        errorCard.setVisibility(View.GONE);
        recyclerView.setVisibility(View.GONE);

        call = serviceRepository.getRecommendations(
                categoryId,
                location,
                minPrice,
                maxPrice,
                10,
                new ServiceRepository.RecommendationsCallback() {
                    @Override
                    public void onSuccess(java.util.List<ServiceRecommendation> recommendations) {
                        call = null;
                        if (activity.isFinishing() || activity.isDestroyed()) {
                            return;
                        }
                        progress.setVisibility(View.GONE);
                        errorCard.setVisibility(View.GONE);
                        if (recommendations.isEmpty()) {
                            adapter.updateItems(recommendations);
                            recyclerView.setVisibility(View.GONE);
                            emptyView.setVisibility(View.VISIBLE);
                        } else {
                            emptyView.setVisibility(View.GONE);
                            adapter.updateItems(recommendations);
                            recyclerView.setVisibility(View.VISIBLE);
                        }
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        call = null;
                        if (activity.isFinishing() || activity.isDestroyed()) {
                            return;
                        }
                        progress.setVisibility(View.GONE);
                        recyclerView.setVisibility(View.GONE);
                        emptyView.setVisibility(View.GONE);
                        errorText.setText(message);
                        errorCard.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    public void cancel() {
        if (call != null) {
            call.cancel();
            call = null;
        }
    }
}
