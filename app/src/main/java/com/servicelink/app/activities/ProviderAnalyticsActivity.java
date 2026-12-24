package com.servicelink.app.activities;

import android.app.DatePickerDialog;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.servicelink.app.R;
import com.servicelink.app.models.ProviderAnalyticsResponse;
import com.servicelink.app.repositories.ProviderRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.views.AnalyticsBarChartView;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;

/**
 * Provider Performance Analytics & Business Insights dashboard (Java 17 + XML).
 */
public class ProviderAnalyticsActivity extends AppCompatActivity {

    private ProviderRepository providerRepository;
    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private TextView tvRange;

    private TextView tvTotalBookings;
    private TextView tvBookingBreakdown;
    private TextView tvCompletionRate;
    private TextView tvCancelRate;
    private TextView tvAcceptanceRate;
    private TextView tvRejectionRate;
    private TextView tvResponseTime;
    private TextView tvResponseSamples;
    private AnalyticsBarChartView chartBookingTrends;
    private TextView tvRatingSummary;
    private LinearLayout containerRatingDist;
    private LinearLayout containerServices;
    private LinearLayout containerInsights;

    private String currentPeriod = "month";
    private String customStartDate = null;
    private String customEndDate = null;
    private Call<ProviderAnalyticsResponse> loadCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER) == null) {
            return;
        }
        setContentView(R.layout.activity_provider_analytics);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        providerRepository = new ProviderRepository(this);
        bindViews();
        loadAnalytics();
    }

    private void bindViews() {
        ImageButton btnBack = findViewById(R.id.btnAnalyticsBack);
        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        swipeRefreshLayout = findViewById(R.id.swipeAnalytics);
        progressBar = findViewById(R.id.progressAnalytics);
        cardError = findViewById(R.id.cardAnalyticsError);
        tvError = findViewById(R.id.tvAnalyticsError);
        MaterialButton btnRetry = findViewById(R.id.btnAnalyticsRetry);
        tvRange = findViewById(R.id.tvAnalyticsRange);

        tvTotalBookings = findViewById(R.id.tvAnalyticTotalBookings);
        tvBookingBreakdown = findViewById(R.id.tvAnalyticBookingBreakdown);
        tvCompletionRate = findViewById(R.id.tvAnalyticCompletionRate);
        tvCancelRate = findViewById(R.id.tvAnalyticCancelRate);
        tvAcceptanceRate = findViewById(R.id.tvAnalyticAcceptanceRate);
        tvRejectionRate = findViewById(R.id.tvAnalyticRejectionRate);
        tvResponseTime = findViewById(R.id.tvAnalyticResponseTime);
        tvResponseSamples = findViewById(R.id.tvAnalyticResponseSamples);
        chartBookingTrends = findViewById(R.id.chartBookingTrends);
        tvRatingSummary = findViewById(R.id.tvAnalyticRatingSummary);
        containerRatingDist = findViewById(R.id.containerRatingDistribution);
        containerServices = findViewById(R.id.containerServicePerformance);
        containerInsights = findViewById(R.id.containerBusinessInsights);

        btnRetry.setOnClickListener(v -> loadAnalytics());
        swipeRefreshLayout.setOnRefreshListener(this::loadAnalytics);

        ChipGroup chipGroup = findViewById(R.id.chipGroupAnalyticsPeriod);
        chipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds == null || checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            if (id == R.id.chipPeriodWeek) {
                currentPeriod = "week";
                loadAnalytics();
            } else if (id == R.id.chipPeriodYear) {
                currentPeriod = "year";
                loadAnalytics();
            } else if (id == R.id.chipPeriodCustom) {
                pickCustomDateRange();
            } else {
                currentPeriod = "month";
                loadAnalytics();
            }
        });
    }

    private void pickCustomDateRange() {
        Calendar cal = Calendar.getInstance();
        new DatePickerDialog(this, (v1, y1, m1, d1) -> {
            String start = String.format(Locale.US, "%04d-%02d-%02d", y1, m1 + 1, d1);
            new DatePickerDialog(this, (v2, y2, m2, d2) -> {
                String end = String.format(Locale.US, "%04d-%02d-%02d", y2, m2 + 1, d2);
                currentPeriod = "custom";
                customStartDate = start;
                customEndDate = end;
                loadAnalytics();
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void loadAnalytics() {
        if (loadCall != null) {
            loadCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        if (!swipeRefreshLayout.isRefreshing()) {
            progressBar.setVisibility(View.VISIBLE);
        }

        loadCall = providerRepository.getProviderAnalytics(
                currentPeriod,
                "custom".equals(currentPeriod) ? customStartDate : null,
                "custom".equals(currentPeriod) ? customEndDate : null,
                new ProviderRepository.AnalyticsCallback() {
                    @Override
                    public void onSuccess(ProviderAnalyticsResponse.AnalyticsData analytics) {
                        loadCall = null;
                        progressBar.setVisibility(View.GONE);
                        swipeRefreshLayout.setRefreshing(false);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        bindAnalytics(analytics);
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        loadCall = null;
                        progressBar.setVisibility(View.GONE);
                        swipeRefreshLayout.setRefreshing(false);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    private void bindAnalytics(ProviderAnalyticsResponse.AnalyticsData data) {
        if (data == null) {
            return;
        }
        if (data.getPeriod() != null) {
            tvRange.setText(data.getPeriod().getStartDate() + " – " + data.getPeriod().getEndDate());
        }

        ProviderAnalyticsResponse.Summary s = data.getSummary();
        tvTotalBookings.setText(String.valueOf(s.getTotalBookings()));
        tvBookingBreakdown.setText(String.format(
                Locale.US,
                "%d done • %d pending",
                s.getCompletedBookings(),
                s.getPendingBookings()
        ));
        tvCompletionRate.setText(String.format(Locale.US, "%.0f%%", s.getCompletionRate()));
        tvCancelRate.setText(String.format(Locale.US, "%.0f%% cancelled", s.getCancellationRate()));
        tvAcceptanceRate.setText(String.format(Locale.US, "%.0f%%", s.getAcceptanceRate()));
        tvRejectionRate.setText(String.format(Locale.US, "%.0f%% rejected", s.getRejectionRate()));

        if (s.getAvgResponseMinutes() != null && s.getResponseSampleSize() > 0) {
            double mins = s.getAvgResponseMinutes();
            tvResponseTime.setText(mins >= 60
                    ? String.format(Locale.US, "%.1fh", mins / 60.0)
                    : String.format(Locale.US, "%.0fm", mins));
            tvResponseSamples.setText(s.getResponseSampleSize() + " tracked");
        } else {
            tvResponseTime.setText("—");
            tvResponseSamples.setText(R.string.analytics_no_response_data);
        }

        chartBookingTrends.setData(data.getTrends());

        ProviderAnalyticsResponse.Satisfaction sat = data.getSatisfaction();
        tvRatingSummary.setText(String.format(
                Locale.US,
                "%.1f ★ (%d reviews)",
                sat.getAverageRating(),
                sat.getTotalReviews()
        ));
        renderRatingDistribution(sat);
        renderServicePerformance(data.getServicePerformance());
        renderInsights(data.getInsights());
    }

    private void renderRatingDistribution(ProviderAnalyticsResponse.Satisfaction sat) {
        containerRatingDist.removeAllViews();
        int total = Math.max(1, sat.getTotalReviews());
        for (int star = 5; star >= 1; star--) {
            int count = sat.getStarCount(star);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, 4, 0, 4);

            TextView label = new TextView(this);
            label.setText(star + "★");
            label.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            label.setTextSize(12f);
            label.setWidth(72);

            ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, 16, 1f);
            lp.setMarginEnd(16);
            bar.setLayoutParams(lp);
            bar.setMax(total);
            bar.setProgress(count);

            TextView val = new TextView(this);
            val.setText(String.valueOf(count));
            val.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            val.setTextSize(12f);

            row.addView(label);
            row.addView(bar);
            row.addView(val);
            containerRatingDist.addView(row);
        }
    }

    private void renderServicePerformance(List<ProviderAnalyticsResponse.ServicePerformance> items) {
        containerServices.removeAllViews();
        if (items == null || items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.analytics_no_services);
            empty.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            empty.setTextSize(13f);
            containerServices.addView(empty);
            return;
        }
        for (ProviderAnalyticsResponse.ServicePerformance sp : items) {
            TextView line = new TextView(this);
            line.setText(String.format(
                    Locale.US,
                    "• %s — %d req • %.0f%% done • %.0f%% cancel",
                    sp.getTitle(),
                    sp.getTotalRequests(),
                    sp.getCompletionRate(),
                    sp.getCancellationRate()
            ));
            line.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            line.setTextSize(13f);
            line.setPadding(0, 6, 0, 6);
            containerServices.addView(line);
        }
    }

    private void renderInsights(List<ProviderAnalyticsResponse.InsightItem> insights) {
        containerInsights.removeAllViews();
        if (insights == null || insights.isEmpty()) {
            return;
        }
        for (ProviderAnalyticsResponse.InsightItem item : insights) {
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(0, 6, 0, 8);

            TextView title = new TextView(this);
            title.setText(item.getTitle());
            int colorRes = "warning".equalsIgnoreCase(item.getType())
                    ? R.color.status_pending_text
                    : ("positive".equalsIgnoreCase(item.getType()) ? R.color.brand_teal : R.color.text_primary);
            title.setTextColor(ContextCompat.getColor(this, colorRes));
            title.setTextSize(13f);
            title.setTypeface(null, Typeface.BOLD);

            TextView msg = new TextView(this);
            msg.setText(item.getMessage());
            msg.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            msg.setTextSize(12f);

            col.addView(title);
            col.addView(msg);
            containerInsights.addView(col);
        }
    }

    @Override
    protected void onDestroy() {
        if (loadCall != null) {
            loadCall.cancel();
        }
        super.onDestroy();
    }
}
