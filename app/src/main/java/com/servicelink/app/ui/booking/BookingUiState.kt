package com.servicelink.app.ui.booking

import androidx.compose.runtime.Immutable

/**
 * Immutable UI state for the customer booking scheduling screen (`BookingActivity`).
 */
@Immutable
data class BookingUiState(
    val serviceTitle: String = "",
    val providerName: String = "",
    val providerSummary: String = "",
    val availabilitySummary: String = "",
    val date: String = "",
    val dateError: String? = null,
    val time: String = "",
    val timeError: String? = null,
    val location: String = "",
    val locationError: String? = null,
    val notes: String = "",
    val notesError: String? = null,
    val isAvailabilityLoading: Boolean = false,
    val availabilityStatusMessage: String? = null,
    val availableSlots: List<String> = emptyList(),
    val selectedSlot: String? = null,
    val submissionError: String? = null,
    val isSubmitting: Boolean = false,
    val showConfirmDialog: Boolean = false
)
