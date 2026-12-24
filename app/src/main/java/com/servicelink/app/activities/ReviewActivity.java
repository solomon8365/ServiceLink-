package com.servicelink.app.activities;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.RatingBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.servicelink.app.R;
import com.servicelink.app.models.Booking;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.Review;
import com.servicelink.app.repositories.ReviewRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.utils.ValidationUtils;

import java.util.Locale;

import retrofit2.Call;

/**
 * Allows customers to rate and review a completed booking via POST /api/reviews.
 */
public class ReviewActivity extends AppCompatActivity {

    private ReviewRepository reviewRepository;

    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private TextView tvServiceTitle;
    private TextView tvProviderMeta;
    private RatingBar ratingBar;
    private TextView tvRatingSelectedValue;
    private TextView tvRatingError;
    private TextInputLayout tilComment;
    private TextInputEditText etComment;
    private MaterialButton btnSubmit;

    private String bookingId = "";
    private Booking currentBooking;
    private Call<CustomerApiResponses.ReviewResponse> activeSubmitCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER) == null) {
            return;
        }
        setContentView(R.layout.activity_review);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        reviewRepository = new ReviewRepository(this);

        currentBooking = (Booking) getIntent().getSerializableExtra(Constants.EXTRA_BOOKING);
        String passedBookingId = getIntent().getStringExtra(Constants.EXTRA_BOOKING_ID);
        if (passedBookingId != null && !passedBookingId.trim().isEmpty()) {
            bookingId = passedBookingId.trim();
        } else if (currentBooking != null) {
            bookingId = currentBooking.getId();
        }

        if (bookingId.isEmpty()) {
            Toast.makeText(this, R.string.error_not_found, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        ImageButton btnBack = findViewById(R.id.btnReviewBack);
        progressBar = findViewById(R.id.progressReview);
        cardError = findViewById(R.id.cardReviewError);
        tvError = findViewById(R.id.tvReviewError);
        tvServiceTitle = findViewById(R.id.tvReviewServiceTitle);
        tvProviderMeta = findViewById(R.id.tvReviewProviderMeta);
        ratingBar = findViewById(R.id.ratingBarReview);
        tvRatingSelectedValue = findViewById(R.id.tvRatingSelectedValue);
        tvRatingError = findViewById(R.id.tvRatingError);
        tilComment = findViewById(R.id.tilReviewComment);
        etComment = findViewById(R.id.etReviewComment);
        btnSubmit = findViewById(R.id.btnSubmitReview);

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        bindSummary();

        ratingBar.setOnRatingBarChangeListener((bar, rating, fromUser) -> {
            int stars = Math.round(rating);
            if (stars > 0) {
                tvRatingError.setVisibility(View.GONE);
                tvRatingSelectedValue.setText(String.format(Locale.US, "%d / 5", stars));
            } else {
                tvRatingSelectedValue.setText("");
            }
        });

        btnSubmit.setOnClickListener(v -> attemptSubmit());
    }

    @Override
    protected void onResume() {
        super.onResume();
        NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER);
    }

    private void bindSummary() {
        if (currentBooking != null) {
            String title = !currentBooking.getServiceTitle().isEmpty()
                    ? currentBooking.getServiceTitle()
                    : getString(R.string.booking_details_title);
            tvServiceTitle.setText(title);

            String provider = currentBooking.getProviderName();
            String date = currentBooking.getBookingDate();
            if (!provider.isEmpty() && !date.isEmpty()) {
                tvProviderMeta.setText(provider + " • " + date);
            } else if (!provider.isEmpty()) {
                tvProviderMeta.setText(provider);
            } else {
                tvProviderMeta.setText(date);
            }
        } else {
            tvServiceTitle.setText(getString(R.string.booking_details_title));
            tvProviderMeta.setText("#" + bookingId);
        }
    }

    private void attemptSubmit() {
        if (activeSubmitCall != null) {
            return;
        }

        cardError.setVisibility(View.GONE);
        tvRatingError.setVisibility(View.GONE);
        tilComment.setError(null);

        int rating = Math.round(ratingBar.getRating());
        String comment = etComment.getText() == null ? "" : etComment.getText().toString().trim();

        boolean valid = true;
        if (!ValidationUtils.isValidRating(rating)) {
            tvRatingError.setText(R.string.error_rating_required);
            tvRatingError.setVisibility(View.VISIBLE);
            valid = false;
        }
        if (!ValidationUtils.isNonEmpty(comment)) {
            tilComment.setError(getString(R.string.error_review_comment_required));
            valid = false;
        }
        if (!valid) {
            return;
        }

        setSubmittingState(true);
        activeSubmitCall = reviewRepository.submitReview(
                bookingId,
                rating,
                comment,
                new ReviewRepository.SubmitReviewCallback() {
                    @Override
                    public void onSuccess(Review review, String message) {
                        activeSubmitCall = null;
                        setSubmittingState(false);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(ReviewActivity.this, message, Toast.LENGTH_LONG).show();
                        setResult(RESULT_OK);
                        finish();
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        activeSubmitCall = null;
                        setSubmittingState(false);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    private void setSubmittingState(boolean submitting) {
        btnSubmit.setEnabled(!submitting);
        ratingBar.setIsIndicator(submitting);
        etComment.setEnabled(!submitting);
        progressBar.setVisibility(submitting ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onDestroy() {
        if (activeSubmitCall != null) {
            activeSubmitCall.cancel();
        }
        super.onDestroy();
    }
}
