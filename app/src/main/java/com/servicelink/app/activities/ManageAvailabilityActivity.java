package com.servicelink.app.activities;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.servicelink.app.R;
import com.servicelink.app.models.Availability;
import com.servicelink.app.models.ProviderApiResponses;
import com.servicelink.app.repositories.AvailabilityRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.utils.ValidationUtils;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;

/**
 * Allows Service Providers to configure working days, start/end hours, blocked dates,
 * and overall booking acceptance status. Never assumes availability when none is stored.
 */
public class ManageAvailabilityActivity extends AppCompatActivity {

    private AvailabilityRepository availabilityRepository;

    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private MaterialCardView cardUnconfigured;
    private SwitchMaterial switchAccepting;
    private LinearLayout containerWeeklyDays;
    private ChipGroup chipGroupUnavailableDates;
    private ChipGroup chipGroupSlotDuration;
    private TextView tvNoUnavailableDates;
    private TextView tvActiveBookingsNote;
    private MaterialButton btnSave;
    private int selectedSlotDurationMinutes = 120;

    private final List<Availability.DaySchedule> weeklySchedule = new ArrayList<>();
    private final List<String> unavailableDates = new ArrayList<>();

    private Call<ProviderApiResponses.AvailabilityResponse> loadCall;
    private Call<ProviderApiResponses.AvailabilityResponse> saveCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER) == null) {
            return;
        }
        setContentView(R.layout.activity_manage_availability);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        availabilityRepository = new AvailabilityRepository(this);

        ImageButton btnBack = findViewById(R.id.btnAvailabilityBack);
        swipeRefreshLayout = findViewById(R.id.swipeAvailability);
        progressBar = findViewById(R.id.progressAvailability);
        cardError = findViewById(R.id.cardAvailabilityError);
        tvError = findViewById(R.id.tvAvailabilityError);
        MaterialButton btnRetry = findViewById(R.id.btnAvailabilityRetry);
        cardUnconfigured = findViewById(R.id.cardAvailabilityUnconfigured);
        switchAccepting = findViewById(R.id.switchAcceptingBookings);
        containerWeeklyDays = findViewById(R.id.containerWeeklyDays);
        MaterialButton btnAddBlockedDate = findViewById(R.id.btnAddBlockedDate);
        chipGroupUnavailableDates = findViewById(R.id.chipGroupUnavailableDates);
        chipGroupSlotDuration = findViewById(R.id.chipGroupSlotDuration);
        tvNoUnavailableDates = findViewById(R.id.tvNoUnavailableDates);
        tvActiveBookingsNote = findViewById(R.id.tvActiveBookingsNote);
        btnSave = findViewById(R.id.btnSaveAvailability);
        if (chipGroupSlotDuration != null) {
            chipGroupSlotDuration.setOnCheckedStateChangeListener((group, checkedIds) -> {
                if (checkedIds == null || checkedIds.isEmpty()) {
                    return;
                }
                int id = checkedIds.get(0);
                if (id == R.id.chipDuration30) {
                    selectedSlotDurationMinutes = 30;
                } else if (id == R.id.chipDuration60) {
                    selectedSlotDurationMinutes = 60;
                } else if (id == R.id.chipDuration90) {
                    selectedSlotDurationMinutes = 90;
                } else {
                    selectedSlotDurationMinutes = 120;
                }
            });
        }

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        btnRetry.setOnClickListener(v -> loadAvailability());
        swipeRefreshLayout.setOnRefreshListener(this::loadAvailability);
        btnAddBlockedDate.setOnClickListener(v -> openBlockedDatePicker());
        btnSave.setOnClickListener(v -> saveAvailability());

        // Start with unconfigured (all unavailable) until backend responds
        weeklySchedule.addAll(Availability.createDefaultUnconfiguredWeek());
        renderWeeklyDays();
        renderUnavailableDates();

        loadAvailability();
    }

    @Override
    protected void onResume() {
        super.onResume();
        NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER);
    }

    private void loadAvailability() {
        if (loadCall != null) {
            loadCall.cancel();
        }
        cardError.setVisibility(View.GONE);
        if (!swipeRefreshLayout.isRefreshing()) {
            progressBar.setVisibility(View.VISIBLE);
        }

        loadCall = availabilityRepository.getAvailability(new AvailabilityRepository.AvailabilityCallback() {
            @Override
            public void onSuccess(Availability availability, String message) {
                loadCall = null;
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                bindAvailability(availability);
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
        });
    }

    private void bindAvailability(Availability availability) {
        weeklySchedule.clear();
        unavailableDates.clear();

        if (availability == null || availability.getWeeklySchedule().isEmpty()) {
            switchAccepting.setChecked(false);
            weeklySchedule.addAll(Availability.createDefaultUnconfiguredWeek());
            cardUnconfigured.setVisibility(View.VISIBLE);
        } else {
            switchAccepting.setChecked(availability.isAcceptingBookings());
            weeklySchedule.addAll(availability.getWeeklySchedule());
            unavailableDates.addAll(availability.getUnavailableDates());
            cardUnconfigured.setVisibility(availability.hasConfiguredAvailableDay() ? View.GONE : View.VISIBLE);
        }

        selectedSlotDurationMinutes = availability != null ? availability.getSlotDurationMinutes() : 120;
        if (chipGroupSlotDuration != null) {
            if (selectedSlotDurationMinutes == 30) {
                chipGroupSlotDuration.check(R.id.chipDuration30);
            } else if (selectedSlotDurationMinutes == 60) {
                chipGroupSlotDuration.check(R.id.chipDuration60);
            } else if (selectedSlotDurationMinutes == 90) {
                chipGroupSlotDuration.check(R.id.chipDuration90);
            } else {
                chipGroupSlotDuration.check(R.id.chipDuration120);
            }
        }
        if (tvActiveBookingsNote != null) {
            List<String> activeDates = availability != null ? availability.getActiveBookingDates() : Collections.emptyList();
            if (activeDates.isEmpty()) {
                tvActiveBookingsNote.setVisibility(View.GONE);
            } else {
                tvActiveBookingsNote.setText(getString(
                        R.string.availability_active_bookings_note,
                        String.join(", ", activeDates)
                ));
                tvActiveBookingsNote.setVisibility(View.VISIBLE);
            }
        }

        renderWeeklyDays();
        renderUnavailableDates();
    }

    private void renderWeeklyDays() {
        containerWeeklyDays.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);

        for (Availability.DaySchedule day : weeklySchedule) {
            MaterialCardView card = new MaterialCardView(this);
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            cardParams.bottomMargin = getResources().getDimensionPixelSize(R.dimen.spacing_sm);
            card.setLayoutParams(cardParams);
            card.setRadius(getResources().getDimension(R.dimen.radius_md));
            card.setCardElevation(getResources().getDimension(R.dimen.card_elevation));
            card.setCardBackgroundColor(getColor(R.color.surface_card));

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            int pad = getResources().getDimensionPixelSize(R.dimen.spacing_md);
            row.setPadding(pad, pad, pad, pad);

            SwitchMaterial daySwitch = new SwitchMaterial(this);
            daySwitch.setText(day.getDayLabel());
            daySwitch.setTextSize(15f);
            daySwitch.setChecked(day.isAvailable());

            LinearLayout timesRow = new LinearLayout(this);
            timesRow.setOrientation(LinearLayout.HORIZONTAL);
            timesRow.setVisibility(day.isAvailable() ? View.VISIBLE : View.GONE);

            MaterialButton btnStart = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            btnParams.setMarginEnd(getResources().getDimensionPixelSize(R.dimen.spacing_sm));
            btnStart.setLayoutParams(btnParams);
            btnStart.setAllCaps(false);
            String start = day.getStartTime().isEmpty() ? "09:00" : day.getStartTime();
            day.setStartTime(start);
            btnStart.setText(getString(R.string.start_time_label, start));

            MaterialButton btnEnd = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            btnEnd.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            btnEnd.setAllCaps(false);
            String end = day.getEndTime().isEmpty() ? "17:00" : day.getEndTime();
            day.setEndTime(end);
            btnEnd.setText(getString(R.string.end_time_label, end));

            timesRow.addView(btnStart);
            timesRow.addView(btnEnd);

            daySwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
                day.setAvailable(isChecked);
                timesRow.setVisibility(isChecked ? View.VISIBLE : View.GONE);
            });

            btnStart.setOnClickListener(v -> openTimePicker(day.getStartTime(), chosen -> {
                day.setStartTime(chosen);
                btnStart.setText(getString(R.string.start_time_label, chosen));
            }));

            btnEnd.setOnClickListener(v -> openTimePicker(day.getEndTime(), chosen -> {
                day.setEndTime(chosen);
                btnEnd.setText(getString(R.string.end_time_label, chosen));
            }));

            row.addView(daySwitch);
            row.addView(timesRow);
            card.addView(row);
            containerWeeklyDays.addView(card);
        }
        // Keep inflater reference valid for clean future card extraction if needed
        if (inflater == null) {
            containerWeeklyDays.invalidate();
        }
    }

    private void renderUnavailableDates() {
        chipGroupUnavailableDates.removeAllViews();
        Collections.sort(unavailableDates);
        tvNoUnavailableDates.setVisibility(unavailableDates.isEmpty() ? View.VISIBLE : View.GONE);

        for (String date : unavailableDates) {
            Chip chip = new Chip(this);
            chip.setText(date);
            chip.setCloseIconVisible(true);
            chip.setOnCloseIconClickListener(v -> {
                unavailableDates.remove(date);
                renderUnavailableDates();
            });
            chipGroupUnavailableDates.addView(chip);
        }
    }

    private void openBlockedDatePicker() {
        Calendar cal = Calendar.getInstance();
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    String formatted = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth);
                    if (!unavailableDates.contains(formatted)) {
                        unavailableDates.add(formatted);
                        renderUnavailableDates();
                    }
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        );
        dialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000L);
        dialog.show();
    }

    private interface OnTimeChosen {
        void onChosen(String formattedTime);
    }

    private void openTimePicker(String currentTime, OnTimeChosen callback) {
        int hour = 9;
        int minute = 0;
        try {
            LocalTime parsed = LocalTime.parse(currentTime);
            hour = parsed.getHour();
            minute = parsed.getMinute();
        } catch (Exception ignored) {
        }
        new TimePickerDialog(
                this,
                (view, selectedHour, selectedMinute) -> {
                    String formatted = String.format(Locale.US, "%02d:%02d", selectedHour, selectedMinute);
                    callback.onChosen(formatted);
                },
                hour,
                minute,
                true
        ).show();
    }

    private void saveAvailability() {
        if (saveCall != null) {
            return;
        }
        cardError.setVisibility(View.GONE);

        for (Availability.DaySchedule day : weeklySchedule) {
            if (day.isAvailable() && !ValidationUtils.isValidTimeRange(day.getStartTime(), day.getEndTime())) {
                tvError.setText(getString(R.string.error_invalid_time_range, day.getDayLabel()));
                cardError.setVisibility(View.VISIBLE);
                return;
            }
        }

        btnSave.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);

        Availability payload = new Availability(
                switchAccepting.isChecked(),
                new ArrayList<>(weeklySchedule),
                new ArrayList<>(unavailableDates)
        );
        payload.setSlotDurationMinutes(selectedSlotDurationMinutes);

        saveCall = availabilityRepository.updateAvailability(payload, new AvailabilityRepository.AvailabilityCallback() {
            @Override
            public void onSuccess(Availability availability, String message) {
                saveCall = null;
                btnSave.setEnabled(true);
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(ManageAvailabilityActivity.this, message, Toast.LENGTH_LONG).show();
                if (availability != null) {
                    bindAvailability(availability);
                } else {
                    cardUnconfigured.setVisibility(payload.hasConfiguredAvailableDay() ? View.GONE : View.VISIBLE);
                }
            }

            @Override
            public void onError(String message, int statusCode) {
                saveCall = null;
                btnSave.setEnabled(true);
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                tvError.setText(message);
                cardError.setVisibility(View.VISIBLE);
            }
        });
    }

    @Override
    protected void onDestroy() {
        if (loadCall != null) {
            loadCall.cancel();
        }
        if (saveCall != null) {
            saveCall.cancel();
        }
        super.onDestroy();
    }
}
