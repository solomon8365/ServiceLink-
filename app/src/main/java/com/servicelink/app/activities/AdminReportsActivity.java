package com.servicelink.app.activities;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.servicelink.app.R;
import com.servicelink.app.models.AdminApiResponses;
import com.servicelink.app.models.Report;
import com.servicelink.app.repositories.ReportRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.utils.ValidationUtils;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;

/**
 * Displays backend-driven platform analytics, booking outcome ratios, and category popularity
 * with optional date-range filtering. Never invents unsupported financial totals.
 */
public class AdminReportsActivity extends AppCompatActivity {

    private ReportRepository reportRepository;

    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;

    private TextInputEditText etStartDate;
    private TextInputEditText etEndDate;

    private TextView tvCustomers;
    private TextView tvProviders;
    private TextView tvNewRegistrations;
    private TextView tvTotalBookings;
    private TextView tvCompletedBookings;
    private TextView tvCancelledBookings;
    private TextView tvRejectedBookings;

    private TextView tvCompletedRatio;
    private LinearProgressIndicator progressCompleted;
    private TextView tvCancelledRatio;
    private LinearProgressIndicator progressCancelled;
    private TextView tvRejectedRatio;
    private LinearProgressIndicator progressRejected;

    private TextView tvNoCategoryData;
    private LinearLayout containerCategoryPopularity;

    private Call<AdminApiResponses.ReportResponse> reportCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN) == null) {
            return;
        }
        setContentView(R.layout.activity_admin_reports);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        reportRepository = new ReportRepository(this);

        ImageButton btnBack = findViewById(R.id.btnAdminReportsBack);
        swipeRefreshLayout = findViewById(R.id.swipeAdminReports);
        progressBar = findViewById(R.id.progressAdminReports);
        cardError = findViewById(R.id.cardAdminReportsError);
        tvError = findViewById(R.id.tvAdminReportsError);
        MaterialButton btnRetry = findViewById(R.id.btnAdminReportsRetry);

        etStartDate = findViewById(R.id.etReportStartDate);
        etEndDate = findViewById(R.id.etReportEndDate);
        MaterialButton btnClearRange = findViewById(R.id.btnReportClearRange);
        MaterialButton btnApplyRange = findViewById(R.id.btnReportApplyRange);

        tvCustomers = findViewById(R.id.tvReportCustomers);
        tvProviders = findViewById(R.id.tvReportProviders);
        tvNewRegistrations = findViewById(R.id.tvReportNewRegistrations);
        tvTotalBookings = findViewById(R.id.tvReportTotalBookings);
        tvCompletedBookings = findViewById(R.id.tvReportCompletedBookings);
        tvCancelledBookings = findViewById(R.id.tvReportCancelledBookings);
        tvRejectedBookings = findViewById(R.id.tvReportRejectedBookings);

        tvCompletedRatio = findViewById(R.id.tvReportCompletedRatio);
        progressCompleted = findViewById(R.id.progressReportCompleted);
        tvCancelledRatio = findViewById(R.id.tvReportCancelledRatio);
        progressCancelled = findViewById(R.id.progressReportCancelled);
        tvRejectedRatio = findViewById(R.id.tvReportRejectedRatio);
        progressRejected = findViewById(R.id.progressReportRejected);

        tvNoCategoryData = findViewById(R.id.tvReportNoCategoryData);
        containerCategoryPopularity = findViewById(R.id.containerCategoryPopularity);

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        etStartDate.setOnClickListener(v -> showDatePicker(etStartDate));
        etEndDate.setOnClickListener(v -> showDatePicker(etEndDate));

        btnApplyRange.setOnClickListener(v -> {
            String start = textOf(etStartDate);
            String end = textOf(etEndDate);
            if (!ValidationUtils.isValidDateRange(start, end)) {
                Toast.makeText(this, R.string.error_invalid_date_range, Toast.LENGTH_LONG).show();
                return;
            }
            loadReports();
        });

        btnClearRange.setOnClickListener(v -> {
            etStartDate.setText("");
            etEndDate.setText("");
            loadReports();
        });

        btnRetry.setOnClickListener(v -> loadReports());
        swipeRefreshLayout.setOnRefreshListener(this::loadReports);

        loadReports();
    }

    @Override
    protected void onResume() {
        super.onResume();
        NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN);
    }

    private void showDatePicker(TextInputEditText target) {
        Calendar cal = Calendar.getInstance();
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> target.setText(
                        String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                ),
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        );
        dialog.show();
    }

    private void loadReports() {
        String start = textOf(etStartDate);
        String end = textOf(etEndDate);
        if (!ValidationUtils.isValidDateRange(start, end)) {
            swipeRefreshLayout.setRefreshing(false);
            Toast.makeText(this, R.string.error_invalid_date_range, Toast.LENGTH_LONG).show();
            return;
        }

        if (reportCall != null) {
            reportCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        if (!swipeRefreshLayout.isRefreshing()) {
            progressBar.setVisibility(View.VISIBLE);
        }

        reportCall = reportRepository.getReports(start, end, new ReportRepository.ReportCallback() {
            @Override
            public void onSuccess(Report report) {
                reportCall = null;
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                bindReport(report);
            }

            @Override
            public void onError(String message, int statusCode) {
                reportCall = null;
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void bindReport(Report report) {
        if (report == null) {
            return;
        }
        tvCustomers.setText(String.valueOf(report.getTotalCustomers()));
        tvProviders.setText(String.valueOf(report.getTotalProviders()));
        tvNewRegistrations.setText(String.valueOf(report.getNewRegistrations()));

        int totalBookings = report.getTotalBookings();
        int completed = report.getCompletedBookings();
        int cancelled = report.getCancelledBookings();
        int rejected = report.getRejectedBookings();

        tvTotalBookings.setText(String.valueOf(totalBookings));
        tvCompletedBookings.setText(String.valueOf(completed));
        tvCancelledBookings.setText(String.valueOf(cancelled));
        tvRejectedBookings.setText(String.valueOf(rejected));

        int completedPct = totalBookings > 0 ? Math.min(100, Math.round(completed * 100f / totalBookings)) : 0;
        int cancelledPct = totalBookings > 0 ? Math.min(100, Math.round(cancelled * 100f / totalBookings)) : 0;
        int rejectedPct = totalBookings > 0 ? Math.min(100, Math.round(rejected * 100f / totalBookings)) : 0;

        tvCompletedRatio.setText(String.format(Locale.US, "Completed: %d (%d%%)", completed, completedPct));
        progressCompleted.setProgress(completedPct);

        tvCancelledRatio.setText(String.format(Locale.US, "Cancelled: %d (%d%%)", cancelled, cancelledPct));
        progressCancelled.setProgress(cancelledPct);

        tvRejectedRatio.setText(String.format(Locale.US, "Rejected: %d (%d%%)", rejected, rejectedPct));
        progressRejected.setProgress(rejectedPct);

        containerCategoryPopularity.removeAllViews();
        List<Report.CategoryPopularity> popularity = report.getCategoryPopularity();
        if (popularity.isEmpty()) {
            tvNoCategoryData.setVisibility(View.VISIBLE);
            return;
        }
        tvNoCategoryData.setVisibility(View.GONE);

        int maxBookings = 1;
        for (Report.CategoryPopularity item : popularity) {
            if (item.getBookingCount() > maxBookings) {
                maxBookings = item.getBookingCount();
            }
        }

        for (Report.CategoryPopularity item : popularity) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, 12, 0, 12);

            LinearLayout header = new LinearLayout(this);
            header.setOrientation(LinearLayout.HORIZONTAL);

            TextView tvName = new TextView(this);
            LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
            );
            tvName.setLayoutParams(nameLp);
            tvName.setText(item.getCategoryName().isEmpty() ? "-" : item.getCategoryName());
            tvName.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            tvName.setTextSize(13f);
            tvName.setTypeface(tvName.getTypeface(), android.graphics.Typeface.BOLD);
            header.addView(tvName);

            TextView tvCounts = new TextView(this);
            tvCounts.setText(String.format(
                    Locale.US,
                    "%d bookings • %d services",
                    item.getBookingCount(),
                    item.getServiceCount()
            ));
            tvCounts.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            tvCounts.setTextSize(12f);
            header.addView(tvCounts);

            row.addView(header);

            LinearProgressIndicator bar = new LinearProgressIndicator(this);
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            barLp.topMargin = 8;
            bar.setLayoutParams(barLp);
            bar.setMax(100);
            int ratio = Math.min(100, Math.round(item.getBookingCount() * 100f / maxBookings));
            bar.setProgress(ratio);
            bar.setIndicatorColor(ContextCompat.getColor(this, R.color.brand_blue));
            bar.setTrackColor(ContextCompat.getColor(this, R.color.surface_subtle));
            bar.setTrackThickness(16);
            bar.setTrackCornerRadius(8);
            row.addView(bar);

            containerCategoryPopularity.addView(row);
        }
    }

    private String textOf(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString().trim();
    }

    @Override
    protected void onDestroy() {
        if (reportCall != null) {
            reportCall.cancel();
        }
        super.onDestroy();
    }
}
