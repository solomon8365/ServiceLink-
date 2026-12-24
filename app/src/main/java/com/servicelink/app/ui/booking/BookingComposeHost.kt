package com.servicelink.app.ui.booking

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.servicelink.app.R
import com.servicelink.app.ui.theme.ServiceLinkTheme

/**
 * Java-callable interop bridge hosting [BookingScreen] inside a [ComposeView].
 */
object BookingComposeHost {

    interface Callbacks {
        fun onBackClick()
        fun onDateClick()
        fun onTimeClick()
        fun onSlotSelected(slot: String)
        fun onLocationChange(location: String)
        fun onNotesChange(notes: String)
        fun onSubmitClick()
        fun onConfirmSubmit()
        fun onDismissConfirm()
    }

    class StateController(initialState: BookingUiState) {
        internal val stateHolder = mutableStateOf(initialState)

        val currentState: BookingUiState
            get() = stateHolder.value

        fun onDatePicked(date: String) {
            stateHolder.value = stateHolder.value.copy(
                date = date,
                dateError = null
            )
        }

        fun onTimePicked(time: String) {
            stateHolder.value = stateHolder.value.copy(
                time = time,
                timeError = null,
                selectedSlot = stateHolder.value.availableSlots.firstOrNull { it == time }
            )
        }

        fun onSlotSelected(slot: String) {
            stateHolder.value = stateHolder.value.copy(
                time = slot,
                timeError = null,
                selectedSlot = slot
            )
        }

        fun onLocationChanged(location: String) {
            stateHolder.value = stateHolder.value.copy(
                location = location,
                locationError = null
            )
        }

        fun onNotesChanged(notes: String) {
            stateHolder.value = stateHolder.value.copy(
                notes = notes,
                notesError = null
            )
        }

        fun setAvailabilityLoading(loadingMessage: String) {
            stateHolder.value = stateHolder.value.copy(
                isAvailabilityLoading = true,
                availabilityStatusMessage = loadingMessage,
                availableSlots = emptyList(),
                selectedSlot = null
            )
        }

        fun updateAvailabilitySummaryIfNotEmpty(summary: String) {
            if (summary.isNotEmpty()) {
                stateHolder.value = stateHolder.value.copy(availabilitySummary = summary)
            }
        }

        fun setDateUnavailable(unavailableMessage: String) {
            stateHolder.value = stateHolder.value.copy(
                isAvailabilityLoading = false,
                availabilityStatusMessage = unavailableMessage,
                dateError = unavailableMessage,
                availableSlots = emptyList(),
                selectedSlot = null
            )
        }

        fun setAvailableSlots(slots: List<String>) {
            stateHolder.value = stateHolder.value.copy(
                isAvailabilityLoading = false,
                availabilityStatusMessage = null,
                availableSlots = slots.toList(),
                selectedSlot = slots.firstOrNull { it == stateHolder.value.time }
            )
        }

        fun clearAvailabilityStatus() {
            stateHolder.value = stateHolder.value.copy(
                isAvailabilityLoading = false,
                availabilityStatusMessage = null
            )
        }

        fun clearValidationAndErrorBanner() {
            stateHolder.value = stateHolder.value.copy(
                dateError = null,
                timeError = null,
                locationError = null,
                notesError = null,
                submissionError = null
            )
        }

        fun setFieldErrors(
            dateError: String?,
            timeError: String?,
            locationError: String?,
            notesError: String?
        ) {
            stateHolder.value = stateHolder.value.copy(
                dateError = dateError,
                timeError = timeError,
                locationError = locationError,
                notesError = notesError
            )
        }

        fun setShowConfirmDialog(show: Boolean) {
            stateHolder.value = stateHolder.value.copy(showConfirmDialog = show)
        }

        fun setSubmitting(submitting: Boolean) {
            stateHolder.value = stateHolder.value.copy(
                isSubmitting = submitting,
                showConfirmDialog = if (submitting) false else stateHolder.value.showConfirmDialog
            )
        }

        fun setSubmissionError(message: String?) {
            stateHolder.value = stateHolder.value.copy(submissionError = message)
        }
    }

    @JvmStatic
    fun createInitialController(
        serviceTitle: String,
        providerName: String,
        providerSummary: String,
        availabilitySummary: String
    ): StateController {
        return StateController(
            BookingUiState(
                serviceTitle = serviceTitle,
                providerName = providerName,
                providerSummary = providerSummary,
                availabilitySummary = availabilitySummary
            )
        )
    }

    @JvmStatic
    fun createComposeView(
        context: Context,
        controller: StateController,
        callbacks: Callbacks
    ): ComposeView {
        return ComposeView(context).apply {
            id = R.id.main
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val state by controller.stateHolder
                ServiceLinkTheme {
                    BookingScreen(
                        state = state,
                        onBackClick = callbacks::onBackClick,
                        onDateClick = callbacks::onDateClick,
                        onTimeClick = callbacks::onTimeClick,
                        onSlotSelected = callbacks::onSlotSelected,
                        onLocationChange = callbacks::onLocationChange,
                        onNotesChange = callbacks::onNotesChange,
                        onSubmitClick = callbacks::onSubmitClick,
                        onConfirmSubmit = callbacks::onConfirmSubmit,
                        onDismissConfirm = callbacks::onDismissConfirm
                    )
                }
            }
        }
    }
}
