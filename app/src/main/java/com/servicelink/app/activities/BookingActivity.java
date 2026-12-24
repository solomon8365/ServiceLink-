package com.servicelink.app.activities;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.servicelink.app.R;
import com.servicelink.app.adapters.BookingCalendarAdapter;
import com.servicelink.app.models.Booking;
import com.servicelink.app.models.CreateBookingRequest;
import com.servicelink.app.models.CustomerApiResponses;
import com.servicelink.app.models.Service;
import com.servicelink.app.models.ServicePackage;
import com.servicelink.app.repositories.BookingRepository;
import com.servicelink.app.repositories.PackageRepository;
import com.servicelink.app.repositories.ServiceRepository;
import com.servicelink.app.utils.BookingFormValidator;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.utils.ValidationUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;

/**
 * Customer booking creation screen implemented with Java 17 + XML (Material Components).
 * Reuses BookingRepository, ServiceRepository, backend availability slots, and JWT auth handling.
 */
public class BookingActivity extends AppCompatActivity {

    private TextInputLayout tilDate;
    private TextInputLayout tilTime;
    private TextInputLayout tilLocation;
    private TextInputLayout tilNotes;
    private TextInputEditText etDate;
    private TextInputEditText etTime;
    private TextInputEditText etLocation;
    private TextInputEditText etNotes;
    private TextView tvServiceTitle;
    private TextView tvProviderName;
    private TextView tvAvailabilitySummary;
    private TextView tvPrice;
    private TextView tvSlotsLabel;
    private TextView tvAvailabilityStatus;
    private TextView tvSummaryService;
    private TextView tvSummaryProvider;
    private TextView tvSummaryDateTime;
    private TextView tvSummaryLocation;
    private TextView tvSummaryPrice;
    private TextView tvBookingError;
    private MaterialCardView cardBookingError;
    private LinearProgressIndicator progressBooking;
    private MaterialButton btnSubmitBooking;
    private HorizontalScrollView scrollSlots;
    private ChipGroup chipGroupSlots;
    private ScrollView scrollBooking;
    private TextView tvCalMonthTitle;
    private RecyclerView rvBookingCalendar;
    private BookingCalendarAdapter calendarAdapter;
    private final Calendar displayedMonth = Calendar.getInstance(Locale.US);
    private Call<CustomerApiResponses.CalendarAvailabilityResponse> calendarCall;

    private BookingRepository bookingRepository;
    private ServiceRepository serviceRepository;
    private PackageRepository packageRepository;
    private final BookingFormValidator.SubmissionGuard submissionGuard = new BookingFormValidator.SubmissionGuard();
    private final List<String> availableSlots = new ArrayList<>();

    private String serviceId = "";
    private Service selectedService;
    private String packageId = "";
    private ServicePackage selectedPackage;
    private String availabilitySummary = "";
    private String selectedSlot = "";
    private boolean availabilityRequestInFlight;
    private Call<CustomerApiResponses.AvailabilityResponse> availabilityCall;
    private Call<CustomerApiResponses.ServiceDetailResponse> serviceDetailCall;
    private Call<CustomerApiResponses.BookingDetailResponse> submitCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER) == null) {
            return;
        }
        setContentView(R.layout.activity_booking);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        bookingRepository = new BookingRepository(this);
        serviceRepository = new ServiceRepository(this);
        packageRepository = new PackageRepository(this);

        Object serviceExtra = getIntent().getSerializableExtra(Constants.EXTRA_SERVICE);
        if (serviceExtra instanceof Service) {
            selectedService = (Service) serviceExtra;
            serviceId = safe(selectedService.getId());
        }
        String passedServiceId = getIntent().getStringExtra(Constants.EXTRA_SERVICE_ID);
        if (passedServiceId != null && !passedServiceId.trim().isEmpty()) {
            serviceId = passedServiceId.trim();
        }

        Object packageExtra = getIntent().getSerializableExtra(Constants.EXTRA_PACKAGE);
        if (packageExtra instanceof ServicePackage) {
            selectedPackage = (ServicePackage) packageExtra;
            packageId = safe(selectedPackage.getId());
        }
        String passedPackageId = getIntent().getStringExtra(Constants.EXTRA_PACKAGE_ID);
        if (passedPackageId != null && !passedPackageId.trim().isEmpty()) {
            packageId = passedPackageId.trim();
        }

        if (serviceId.isEmpty() && packageId.isEmpty()) {
            Toast.makeText(this, R.string.error_not_found, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        bindViews();
        bindServiceSummary();
        bindListeners();
        loadCalendarMonth();
        updateSummary();

        if (!packageId.isEmpty()) {
            if (selectedPackage == null || safe(selectedPackage.getTitle()).isEmpty()) {
                loadPackageDetails();
            }
        } else if (selectedService == null || safe(selectedService.getTitle()).isEmpty()
                || safe(selectedService.getAvailabilitySummary()).isEmpty()) {
            loadServiceDetails();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER);
    }

    private void bindViews() {
        ImageButton btnBack = findViewById(R.id.btnBookingBack);
        tilDate = findViewById(R.id.tilBookingDate);
        tilTime = findViewById(R.id.tilBookingTime);
        tilLocation = findViewById(R.id.tilBookingLocation);
        tilNotes = findViewById(R.id.tilBookingNotes);
        etDate = findViewById(R.id.etBookingDate);
        etTime = findViewById(R.id.etBookingTime);
        etLocation = findViewById(R.id.etBookingLocation);
        etNotes = findViewById(R.id.etBookingNotes);
        tvServiceTitle = findViewById(R.id.tvBookingServiceTitle);
        tvProviderName = findViewById(R.id.tvBookingProviderName);
        tvAvailabilitySummary = findViewById(R.id.tvBookingAvailabilitySummary);
        tvPrice = findViewById(R.id.tvBookingPrice);
        tvSlotsLabel = findViewById(R.id.tvSlotsLabel);
        tvAvailabilityStatus = findViewById(R.id.tvAvailabilityStatus);
        tvSummaryService = findViewById(R.id.tvSummaryService);
        tvSummaryProvider = findViewById(R.id.tvSummaryProvider);
        tvSummaryDateTime = findViewById(R.id.tvSummaryDateTime);
        tvSummaryLocation = findViewById(R.id.tvSummaryLocation);
        tvSummaryPrice = findViewById(R.id.tvSummaryPrice);
        tvBookingError = findViewById(R.id.tvBookingError);
        cardBookingError = findViewById(R.id.cardBookingError);
        progressBooking = findViewById(R.id.progressBooking);
        btnSubmitBooking = findViewById(R.id.btnSubmitBooking);
        scrollSlots = findViewById(R.id.scrollSlots);
        chipGroupSlots = findViewById(R.id.chipGroupSlots);
        scrollBooking = findViewById(R.id.scrollBooking);
        tvCalMonthTitle = findViewById(R.id.tvCalMonthTitle);
        rvBookingCalendar = findViewById(R.id.rvBookingCalendar);

        if (rvBookingCalendar != null) {
            calendarAdapter = new BookingCalendarAdapter(isoDate -> {
                if (isSubmitting()) {
                    return;
                }
                etDate.setText(isoDate);
                tilDate.setError(null);
                clearSubmissionError();
                calendarAdapter.setSelectedDate(isoDate);
                updateSummary();
                loadAvailabilityForSelectedDate();
            });
            rvBookingCalendar.setLayoutManager(new GridLayoutManager(this, 7));
            rvBookingCalendar.setAdapter(calendarAdapter);
        }

        ImageButton btnPrevMonth = findViewById(R.id.btnCalPrevMonth);
        ImageButton btnNextMonth = findViewById(R.id.btnCalNextMonth);
        if (btnPrevMonth != null) {
            btnPrevMonth.setOnClickListener(v -> {
                displayedMonth.add(Calendar.MONTH, -1);
                loadCalendarMonth();
            });
        }
        if (btnNextMonth != null) {
            btnNextMonth.setOnClickListener(v -> {
                displayedMonth.add(Calendar.MONTH, 1);
                loadCalendarMonth();
            });
        }

        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
    }

    private void bindListeners() {
        View.OnClickListener dateClick = v -> {
            if (!isSubmitting()) {
                showDatePicker();
            }
        };
        etDate.setOnClickListener(dateClick);
        tilDate.setEndIconOnClickListener(dateClick);

        View.OnClickListener timeClick = v -> {
            if (!isSubmitting()) {
                showSlotPickerDialog();
            }
        };
        etTime.setOnClickListener(timeClick);
        tilTime.setEndIconOnClickListener(timeClick);

        chipGroupSlots.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds == null || checkedIds.isEmpty()) {
                return;
            }
            View chip = group.findViewById(checkedIds.get(0));
            if (chip instanceof Chip) {
                applySelectedSlot(String.valueOf(((Chip) chip).getText()), false);
            }
        });

        etLocation.addTextChangedListener(simpleWatcher(() -> {
            tilLocation.setError(null);
            updateSummary();
        }));
        etNotes.addTextChangedListener(simpleWatcher(() -> {
            tilNotes.setError(null);
        }));

        btnSubmitBooking.setOnClickListener(v -> attemptSubmit());
    }

    private void bindServiceSummary() {
        String serviceTitle = !packageId.isEmpty()
                ? (selectedPackage != null && !safe(selectedPackage.getTitle()).isEmpty()
                    ? selectedPackage.getTitle()
                    : getString(R.string.packages_title))
                : (selectedService != null && !safe(selectedService.getTitle()).isEmpty()
                    ? selectedService.getTitle()
                    : getString(R.string.booking_service_label));
        String providerName = !packageId.isEmpty()
                ? (selectedPackage != null && !safe(selectedPackage.getProviderName()).isEmpty()
                    ? selectedPackage.getProviderName()
                    : getString(R.string.service_provider_label))
                : (selectedService != null && !safe(selectedService.getProviderName()).isEmpty()
                    ? selectedService.getProviderName()
                    : getString(R.string.service_provider_label));
        String summary = !availabilitySummary.isEmpty()
                ? availabilitySummary
                : (selectedService != null ? safe(selectedService.getAvailabilitySummary()) : "");

        tvServiceTitle.setText(serviceTitle);
        tvProviderName.setText(providerName);
        tvAvailabilitySummary.setText(summary);
        tvAvailabilitySummary.setVisibility(summary.isEmpty() ? View.GONE : View.VISIBLE);
        tvPrice.setText(formatPrice());
        updateSummary();
    }

    private void loadPackageDetails() {
        progressBooking.setVisibility(View.VISIBLE);
        packageRepository.getPackageDetails(packageId, new PackageRepository.PackageDetailCallback() {
            @Override
            public void onSuccess(ServicePackage servicePackage, String message) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                progressBooking.setVisibility((isSubmitting() || availabilityRequestInFlight) ? View.VISIBLE : View.GONE);
                selectedPackage = servicePackage;
                bindServiceSummary();
            }

            @Override
            public void onError(String message, int statusCode) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                progressBooking.setVisibility((isSubmitting() || availabilityRequestInFlight) ? View.VISIBLE : View.GONE);
                if (selectedPackage == null) {
                    showSubmissionError(message);
                }
            }
        });
    }

    private void loadServiceDetails() {
        if (serviceDetailCall != null) {
            serviceDetailCall.cancel();
        }
        progressBooking.setVisibility(View.VISIBLE);
        serviceDetailCall = serviceRepository.getServiceDetails(serviceId, new ServiceRepository.ServiceDetailCallback() {
            @Override
            public void onSuccess(CustomerApiResponses.ServiceDetailResponse detail) {
                serviceDetailCall = null;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                progressBooking.setVisibility((isSubmitting() || availabilityRequestInFlight) ? View.VISIBLE : View.GONE);
                if (detail != null && detail.getService() != null) {
                    selectedService = detail.getService();
                    bindServiceSummary();
                }
            }

            @Override
            public void onError(String message, int statusCode) {
                serviceDetailCall = null;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                progressBooking.setVisibility((isSubmitting() || availabilityRequestInFlight) ? View.VISIBLE : View.GONE);
                // Non-blocking when the service object was passed from ServiceDetailsActivity.
                if (selectedService == null) {
                    showSubmissionError(message);
                }
            }
        });
    }

    private void showDatePicker() {
        final Calendar c = Calendar.getInstance();
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    String date = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth);
                    etDate.setText(date);
                    if (calendarAdapter != null) {
                        calendarAdapter.setSelectedDate(date);
                    }
                    tilDate.setError(null);
                    clearSubmissionError();
                    updateSummary();
                    loadAvailabilityForSelectedDate();
                },
                c.get(Calendar.YEAR),
                c.get(Calendar.MONTH),
                c.get(Calendar.DAY_OF_MONTH)
        );
        dialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000L);
        dialog.show();
    }

    private void loadCalendarMonth() {
        if (calendarAdapter == null || serviceId.isEmpty()) {
            return;
        }
        int year = displayedMonth.get(Calendar.YEAR);
        int monthZero = displayedMonth.get(Calendar.MONTH);
        String monthKey = String.format(Locale.US, "%04d-%02d", year, monthZero + 1);
        if (tvCalMonthTitle != null) {
            tvCalMonthTitle.setText(new SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(displayedMonth.getTime()));
        }
        calendarAdapter.setMonthData(year, monthZero, null);
        if (calendarCall != null) {
            calendarCall.cancel();
        }
        calendarCall = serviceRepository.getServiceAvailabilityCalendar(
                serviceId,
                monthKey,
                new ServiceRepository.CalendarAvailabilityCallback() {
                    @Override
                    public void onSuccess(CustomerApiResponses.CalendarAvailabilityResponse calendar) {
                        calendarCall = null;
                        if (isFinishing() || isDestroyed() || calendar == null) {
                            return;
                        }
                        calendarAdapter.setMonthData(year, monthZero, calendar.getDays());
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        calendarCall = null;
                    }
                }
        );
    }

    private void loadAvailabilityForSelectedDate() {
        String selectedDate = valueOf(etDate);
        if (!ValidationUtils.isValidBookingDate(selectedDate)) {
            return;
        }
        if (calendarCall != null) {
            calendarCall.cancel();
            calendarCall = null;
        }
        if (availabilityCall != null) {
            availabilityCall.cancel();
        }
        clearSlotSelection();
        availabilityRequestInFlight = true;
        progressBooking.setVisibility(View.VISIBLE);
        tvAvailabilityStatus.setText(R.string.availability_loading);
        tvAvailabilityStatus.setVisibility(View.VISIBLE);

        if (!packageId.isEmpty()) {
            packageRepository.getPackageAvailability(
                    packageId,
                    selectedDate,
                    new PackageRepository.AvailabilityCallback() {
                        @Override
                        public void onSuccess(CustomerApiResponses.AvailabilityResponse response) {
                            availabilityRequestInFlight = false;
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }
                            progressBooking.setVisibility(isSubmitting() ? View.VISIBLE : View.GONE);
                            applyAvailability(response);
                        }

                        @Override
                        public void onError(String message, int statusCode) {
                            availabilityRequestInFlight = false;
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }
                            progressBooking.setVisibility(isSubmitting() ? View.VISIBLE : View.GONE);
                            applyAvailabilityError(message);
                        }
                    }
            );
            return;
        }

        availabilityCall = serviceRepository.getServiceAvailability(
                serviceId,
                selectedDate,
                new ServiceRepository.AvailabilityCallback() {
                    @Override
                    public void onSuccess(CustomerApiResponses.AvailabilityResponse response) {
                        availabilityCall = null;
                        availabilityRequestInFlight = false;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        progressBooking.setVisibility((isSubmitting() || serviceDetailCall != null) ? View.VISIBLE : View.GONE);
                        applyAvailability(response);
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        availabilityCall = null;
                        availabilityRequestInFlight = false;
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        progressBooking.setVisibility((isSubmitting() || serviceDetailCall != null) ? View.VISIBLE : View.GONE);
                        applyAvailabilityError(message);
                    }
                }
        );
    }

    private void applyAvailability(CustomerApiResponses.AvailabilityResponse response) {
        availableSlots.clear();
        clearSlotSelection();
        availabilitySummary = response != null ? safe(response.getAvailabilitySummary()) : "";
        bindServiceSummary();

        if (response != null && response.isAvailable()) {
            for (String slot : response.getSlots()) {
                if (slot != null && !slot.trim().isEmpty()) {
                    availableSlots.add(slot.trim());
                }
            }
        }
        renderSlotChips();
    }

    private void applyAvailabilityError(String message) {
        availableSlots.clear();
        clearSlotSelection();
        renderSlotChips();
        tvAvailabilityStatus.setText(message != null && !message.trim().isEmpty()
                ? message
                : getString(R.string.error_load_availability));
        tvAvailabilityStatus.setVisibility(View.VISIBLE);
    }

    private void renderSlotChips() {
        chipGroupSlots.removeAllViews();
        boolean hasSlots = !availableSlots.isEmpty();
        tvSlotsLabel.setVisibility(hasSlots ? View.VISIBLE : View.GONE);
        scrollSlots.setVisibility(hasSlots ? View.VISIBLE : View.GONE);

        if (hasSlots) {
            for (String slot : availableSlots) {
                chipGroupSlots.addView(buildSlotChip(slot));
            }
            tvAvailabilityStatus.setText(R.string.booking_select_slot_hint);
            tvAvailabilityStatus.setVisibility(View.VISIBLE);
        } else {
            String message = !availabilitySummary.isEmpty()
                    ? availabilitySummary
                    : getString(R.string.booking_no_slots);
            tvAvailabilityStatus.setText(message);
            tvAvailabilityStatus.setVisibility(View.VISIBLE);
        }
    }

    private Chip buildSlotChip(String slot) {
        Chip chip = new Chip(this);
        chip.setText(slot);
        chip.setCheckable(true);
        chip.setClickable(true);
        chip.setChipCornerRadius(18f);
        chip.setTextSize(12f);
        chip.setEnsureMinTouchTargetSize(false);
        chip.setChipStrokeWidth(1f);
        applyChipStyle(chip, false);
        chip.setOnCheckedChangeListener((buttonView, isChecked) -> applyChipStyle(chip, isChecked));
        return chip;
    }

    private void applyChipStyle(Chip chip, boolean selected) {
        int selectedBg = ContextCompat.getColor(this, R.color.brand_teal);
        int unselectedBg = ContextCompat.getColor(this, R.color.surface_subtle);
        int selectedText = ContextCompat.getColor(this, R.color.white);
        int unselectedText = ContextCompat.getColor(this, R.color.text_primary);
        int stroke = ContextCompat.getColor(this, R.color.border_subtle);
        chip.setChipBackgroundColor(ColorStateList.valueOf(selected ? selectedBg : unselectedBg));
        chip.setTextColor(selected ? selectedText : unselectedText);
        chip.setChipStrokeColor(ColorStateList.valueOf(selected ? selectedBg : stroke));
    }

    private void showSlotPickerDialog() {
        if (availableSlots.isEmpty()) {
            tvAvailabilityStatus.setText(R.string.booking_no_slots);
            tvAvailabilityStatus.setVisibility(View.VISIBLE);
            return;
        }
        CharSequence[] choices = availableSlots.toArray(new CharSequence[0]);
        int checked = availableSlots.indexOf(selectedSlot);
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.booking_time_dialog_title)
                .setSingleChoiceItems(choices, checked, (dialog, which) -> {
                    if (which >= 0 && which < availableSlots.size()) {
                        applySelectedSlot(availableSlots.get(which), false);
                    }
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.action_dismiss, (dialog, which) -> dialog.dismiss())
                .show();
    }

    private void applySelectedSlot(String slot, boolean fromChipCallback) {
        if (!BookingFormValidator.isValidBookingSlot(slot, availableSlots)) {
            return;
        }
        selectedSlot = slot.trim();
        etTime.setText(selectedSlot);
        tilTime.setError(null);
        clearSubmissionError();
        if (!fromChipCallback) {
            syncSlotSelection(selectedSlot);
        }
        updateSummary();
    }

    private void clearSlotSelection() {
        selectedSlot = "";
        etTime.setText("");
        tilTime.setError(null);
        chipGroupSlots.clearCheck();
    }

    private void syncSlotSelection(String slot) {
        if (slot.isEmpty()) {
            chipGroupSlots.clearCheck();
            return;
        }
        for (int i = 0; i < chipGroupSlots.getChildCount(); i++) {
            View child = chipGroupSlots.getChildAt(i);
            if (child instanceof Chip) {
                Chip chip = (Chip) child;
                if (BookingFormValidator.normalizeSlot(slot)
                        .equals(BookingFormValidator.normalizeSlot(String.valueOf(chip.getText())))) {
                    if (!chip.isChecked()) {
                        chip.setChecked(true);
                    }
                    return;
                }
            }
        }
        chipGroupSlots.clearCheck();
    }

    private void attemptSubmit() {
        if (isSubmitting()) {
            return;
        }
        clearSubmissionError();

        String date = valueOf(etDate);
        String location = valueOf(etLocation);
        String notes = valueOf(etNotes);
        boolean hasError = false;

        if (date.isEmpty()) {
            tilDate.setError(getString(R.string.error_date_required));
            hasError = true;
        } else if (!ValidationUtils.isValidBookingDate(date)) {
            tilDate.setError(getString(R.string.error_past_booking_date));
            hasError = true;
        } else {
            tilDate.setError(null);
        }

        if (!BookingFormValidator.isValidBookingSlot(selectedSlot, availableSlots)) {
            tilTime.setError(getString(R.string.error_time_required));
            hasError = true;
        } else {
            tilTime.setError(null);
        }

        if (!BookingFormValidator.isValidBookingLocation(location)) {
            tilLocation.setError(getString(location.length() > BookingFormValidator.MAX_LOCATION_LENGTH
                    ? R.string.error_booking_location_length
                    : R.string.error_location_required));
            hasError = true;
        } else {
            tilLocation.setError(null);
        }

        if (!BookingFormValidator.isValidBookingNotes(notes)) {
            tilNotes.setError(getString(R.string.error_booking_notes_too_long));
            hasError = true;
        } else {
            tilNotes.setError(null);
        }

        if (hasError) {
            scrollBooking.post(() -> scrollBooking.smoothScrollTo(0, 0));
            return;
        }

        CreateBookingRequest request = BookingFormValidator.buildCreateBookingRequest(
                !packageId.isEmpty() ? packageId : serviceId, date, selectedSlot, location, notes
        );
        String providerName = !packageId.isEmpty()
                ? (selectedPackage != null && !safe(selectedPackage.getProviderName()).isEmpty()
                    ? selectedPackage.getProviderName()
                    : getString(R.string.service_provider_label))
                : (selectedService != null && !safe(selectedService.getProviderName()).isEmpty()
                    ? selectedService.getProviderName()
                    : getString(R.string.service_provider_label));
        String serviceTitle = !packageId.isEmpty()
                ? (selectedPackage != null && !safe(selectedPackage.getTitle()).isEmpty()
                    ? selectedPackage.getTitle()
                    : getString(R.string.packages_title))
                : (selectedService != null && !safe(selectedService.getTitle()).isEmpty()
                    ? selectedService.getTitle()
                    : getString(R.string.booking_service_label));

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.booking_confirm_title)
                .setMessage(getString(
                        R.string.booking_confirm_message,
                        serviceTitle,
                        providerName,
                        request.getBookingDate(),
                        request.getPreferredTime()
                ))
                .setNegativeButton(R.string.action_dismiss, (d, w) -> d.dismiss())
                .setPositiveButton(R.string.confirm_action_yes, (d, w) -> {
                    d.dismiss();
                    submitBooking(request);
                })
                .show();
    }

    private void submitBooking(CreateBookingRequest request) {
        if (!submissionGuard.tryStart()) {
            return;
        }
        setSubmitting(true);
        clearSubmissionError();

        if (!packageId.isEmpty()) {
            packageRepository.createPackageBooking(packageId, request, new PackageRepository.BookingCallback() {
                @Override
                public void onSuccess(Booking booking, String message) {
                    submissionGuard.finish();
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    setSubmitting(false);
                    Toast.makeText(BookingActivity.this, message, Toast.LENGTH_LONG).show();
                    Intent intent = new Intent(BookingActivity.this, BookingDetailsActivity.class);
                    if (booking != null) {
                        intent.putExtra(Constants.EXTRA_BOOKING_ID, booking.getId());
                        intent.putExtra(Constants.EXTRA_BOOKING, booking);
                    }
                    startActivity(intent);
                    finish();
                }

                @Override
                public void onError(String message, int statusCode) {
                    submissionGuard.finish();
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    setSubmitting(false);
                    showSubmissionError(message);
                }
            });
            return;
        }

        submitCall = bookingRepository.createBooking(
                request.getServiceId(),
                request.getBookingDate(),
                request.getPreferredTime(),
                request.getLocation(),
                request.getNotes(),
                new BookingRepository.BookingActionCallback() {
                    @Override
                    public void onSuccess(Booking booking, String message) {
                        submitCall = null;
                        submissionGuard.finish();
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        setSubmitting(false);
                        Toast.makeText(BookingActivity.this, message, Toast.LENGTH_LONG).show();
                        Intent intent = new Intent(BookingActivity.this, BookingDetailsActivity.class);
                        if (booking != null) {
                            intent.putExtra(Constants.EXTRA_BOOKING_ID, booking.getId());
                            intent.putExtra(Constants.EXTRA_BOOKING, booking);
                        }
                        startActivity(intent);
                        finish();
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        submitCall = null;
                        submissionGuard.finish();
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        setSubmitting(false);
                        showSubmissionError(message);
                    }
                }
        );
    }

    private void setSubmitting(boolean submitting) {
        btnSubmitBooking.setEnabled(!submitting);
        btnSubmitBooking.setText(submitting ? R.string.booking_submit_in_progress : R.string.submit_booking);
        etLocation.setEnabled(!submitting);
        etNotes.setEnabled(!submitting);
        progressBooking.setVisibility((submitting || availabilityRequestInFlight || serviceDetailCall != null)
                ? View.VISIBLE
                : View.GONE);
    }

    private boolean isSubmitting() {
        return submissionGuard.isSubmitting();
    }

    private void updateSummary() {
        String serviceTitle = !packageId.isEmpty()
                ? (selectedPackage != null && !safe(selectedPackage.getTitle()).isEmpty()
                    ? selectedPackage.getTitle()
                    : getString(R.string.packages_title))
                : (selectedService != null && !safe(selectedService.getTitle()).isEmpty()
                    ? selectedService.getTitle()
                    : getString(R.string.booking_service_label));
        String providerName = !packageId.isEmpty()
                ? (selectedPackage != null && !safe(selectedPackage.getProviderName()).isEmpty()
                    ? selectedPackage.getProviderName()
                    : getString(R.string.service_provider_label))
                : (selectedService != null && !safe(selectedService.getProviderName()).isEmpty()
                    ? selectedService.getProviderName()
                    : getString(R.string.service_provider_label));
        String date = valueOf(etDate);
        String time = selectedSlot;
        String dateTime = (!date.isEmpty() || !time.isEmpty())
                ? (date.isEmpty() ? "-" : date) + " " + (time.isEmpty() ? "" : time)
                : getString(R.string.booking_select_date) + " / " + getString(R.string.booking_select_time);

        tvSummaryService.setText(getString(R.string.booking_service_label) + ": " + serviceTitle);
        tvSummaryProvider.setText(getString(R.string.booking_provider_label) + ": " + providerName);
        tvSummaryDateTime.setText(getString(R.string.booking_date_label) + " / "
                + getString(R.string.booking_time_label) + ": " + dateTime.trim());
        String location = valueOf(etLocation);
        tvSummaryLocation.setText(getString(R.string.booking_location_label) + ": "
                + (location.isEmpty() ? "-" : location));
        tvSummaryPrice.setText(getString(R.string.booking_total_label) + ": " + formatPrice());
    }

    private String formatPrice() {
        if (!packageId.isEmpty()) {
            if (selectedPackage == null || selectedPackage.getPackagePrice() <= 0.0) {
                return getString(R.string.booking_price_unavailable);
            }
            return String.format(Locale.US, "%.2f", selectedPackage.getPackagePrice());
        }
        if (selectedService == null || selectedService.getPrice() <= 0.0) {
            return getString(R.string.booking_price_unavailable);
        }
        return getString(R.string.price_format, selectedService.getPrice(), safe(selectedService.getPriceUnit()));
    }

    private void showSubmissionError(String message) {
        tvBookingError.setText(message != null && !message.trim().isEmpty()
                ? message
                : getString(R.string.error_create_booking));
        cardBookingError.setVisibility(View.VISIBLE);
    }

    private void clearSubmissionError() {
        cardBookingError.setVisibility(View.GONE);
        tvBookingError.setText("");
    }

    private TextWatcher simpleWatcher(Runnable onChange) {
        return new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                onChange.run();
            }

            @Override
            public void afterTextChanged(Editable s) { }
        };
    }

    private String valueOf(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString().trim();
    }

    private String safe(String value) {
        return value == null ? "" : value.trim();
    }

    @Override
    protected void onDestroy() {
        if (calendarCall != null) {
            calendarCall.cancel();
            calendarCall = null;
        }
        if (availabilityCall != null) {
            availabilityCall.cancel();
            availabilityCall = null;
        }
        if (serviceDetailCall != null) {
            serviceDetailCall.cancel();
            serviceDetailCall = null;
        }
        if (submitCall != null) {
            submitCall.cancel();
            submitCall = null;
        }
        submissionGuard.finish();
        super.onDestroy();
    }
}
