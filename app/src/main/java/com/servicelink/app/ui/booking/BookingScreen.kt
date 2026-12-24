package com.servicelink.app.ui.booking

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.AlertDialog
import androidx.compose.material.Card
import androidx.compose.material.ChipDefaults
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.FilterChip
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.LocalTextStyle
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.servicelink.app.R
import com.servicelink.app.ui.components.ServiceLinkCard
import com.servicelink.app.ui.components.ServiceLinkOutlinedField
import com.servicelink.app.ui.components.ServiceLinkPrimaryButton
import com.servicelink.app.ui.theme.ServiceLinkTheme

@Composable
fun BookingScreen(
    state: BookingUiState,
    onBackClick: () -> Unit,
    onDateClick: () -> Unit,
    onTimeClick: () -> Unit,
    onSlotSelected: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onSubmitClick: () -> Unit,
    onConfirmSubmit: () -> Unit,
    onDismissConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colors.background)
    ) {
        BookingTopBar(onBackClick = onBackClick)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(dimensionResource(R.dimen.spacing_lg))
        ) {
            ServiceLinkCard {
                Text(
                    text = stringResource(R.string.booking_service_summary),
                    color = MaterialTheme.colors.secondary,
                    style = LocalTextStyle.current.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = TextUnit.Unspecified,
                        platformStyle = PlatformTextStyle(includeFontPadding = true)
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = state.serviceTitle,
                    color = MaterialTheme.colors.onSurface,
                    style = LocalTextStyle.current.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = TextUnit.Unspecified,
                        platformStyle = PlatformTextStyle(includeFontPadding = true)
                    )
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = state.providerSummary,
                    color = ServiceLinkTheme.extraColors.textSecondary,
                    style = LocalTextStyle.current.copy(
                        fontSize = 13.sp,
                        lineHeight = TextUnit.Unspecified,
                        platformStyle = PlatformTextStyle(includeFontPadding = true)
                    )
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = state.availabilitySummary,
                    color = MaterialTheme.colors.secondary,
                    style = LocalTextStyle.current.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = TextUnit.Unspecified,
                        platformStyle = PlatformTextStyle(includeFontPadding = true)
                    )
                )
            }

            Spacer(modifier = Modifier.height(dimensionResource(R.dimen.spacing_lg)))

            ServiceLinkOutlinedField(
                value = state.date,
                label = stringResource(R.string.booking_date_label),
                onValueChange = {},
                leadingIconRes = R.drawable.ic_calendar,
                error = state.dateError,
                enabled = !state.isSubmitting,
                readOnly = true,
                onClick = onDateClick
            )

            if (state.availableSlots.isNotEmpty()) {
                Spacer(modifier = Modifier.height(dimensionResource(R.dimen.spacing_md)))
                Text(
                    text = stringResource(R.string.availability_slots_label),
                    color = MaterialTheme.colors.onSurface,
                    style = LocalTextStyle.current.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = TextUnit.Unspecified,
                        platformStyle = PlatformTextStyle(includeFontPadding = true)
                    )
                )
            }

            if (!state.availabilityStatusMessage.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = state.availabilityStatusMessage,
                    color = ServiceLinkTheme.extraColors.textSecondary,
                    style = LocalTextStyle.current.copy(
                        fontSize = 12.sp,
                        lineHeight = TextUnit.Unspecified,
                        platformStyle = PlatformTextStyle(includeFontPadding = true)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (state.availableSlots.isNotEmpty()) {
                Spacer(modifier = Modifier.height(dimensionResource(R.dimen.spacing_xs)))
                AvailabilitySlotsRow(
                    slots = state.availableSlots,
                    selectedSlot = state.selectedSlot,
                    enabled = !state.isSubmitting,
                    onSlotSelected = onSlotSelected
                )
            }

            Spacer(modifier = Modifier.height(dimensionResource(R.dimen.spacing_md)))

            ServiceLinkOutlinedField(
                value = state.time,
                label = stringResource(R.string.booking_time_label),
                onValueChange = {},
                leadingIconRes = R.drawable.ic_time,
                error = state.timeError,
                enabled = !state.isSubmitting,
                readOnly = true,
                onClick = onTimeClick
            )

            Spacer(modifier = Modifier.height(dimensionResource(R.dimen.spacing_md)))

            ServiceLinkOutlinedField(
                value = state.location,
                label = stringResource(R.string.booking_location_label),
                onValueChange = onLocationChange,
                leadingIconRes = R.drawable.ic_location,
                error = state.locationError,
                enabled = !state.isSubmitting,
                singleLine = true
            )

            Spacer(modifier = Modifier.height(dimensionResource(R.dimen.spacing_md)))

            ServiceLinkOutlinedField(
                value = state.notes,
                label = stringResource(R.string.booking_notes_label),
                onValueChange = onNotesChange,
                error = state.notesError,
                enabled = !state.isSubmitting,
                singleLine = false,
                minLines = 4
            )

            if (!state.submissionError.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(dimensionResource(R.dimen.spacing_md)))
                BookingErrorBanner(message = state.submissionError)
            }

            Spacer(modifier = Modifier.height(dimensionResource(R.dimen.spacing_xl)))

            ServiceLinkPrimaryButton(
                text = stringResource(R.string.submit_booking),
                onClick = onSubmitClick,
                enabled = !state.isSubmitting
            )

            if (state.isSubmitting) {
                Spacer(modifier = Modifier.height(dimensionResource(R.dimen.spacing_sm)))
                LinearProgressIndicator(
                    color = MaterialTheme.colors.primary,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (state.showConfirmDialog) {
        AlertDialog(
            onDismissRequest = onDismissConfirm,
            title = { Text(text = stringResource(R.string.booking_confirm_title)) },
            text = {
                Text(
                    text = stringResource(
                        R.string.booking_confirm_message,
                        state.serviceTitle,
                        state.providerName,
                        state.date,
                        state.time
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmSubmit) {
                    Text(text = stringResource(R.string.confirm_action_yes))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissConfirm) {
                    Text(text = stringResource(R.string.action_dismiss))
                }
            }
        )
    }
}

@Composable
private fun BookingTopBar(onBackClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(dimensionResource(R.dimen.toolbar_height)),
        color = MaterialTheme.colors.surface,
        elevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = dimensionResource(R.dimen.spacing_sm)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.cd_back),
                    tint = MaterialTheme.colors.onSurface
                )
            }
            Spacer(modifier = Modifier.width(dimensionResource(R.dimen.spacing_sm)))
            Text(
                text = stringResource(R.string.booking_title),
                color = MaterialTheme.colors.onSurface,
                style = LocalTextStyle.current.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = TextUnit.Unspecified,
                    platformStyle = PlatformTextStyle(includeFontPadding = true)
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
private fun AvailabilitySlotsRow(
    slots: List<String>,
    selectedSlot: String?,
    enabled: Boolean,
    onSlotSelected: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_sm))
    ) {
        slots.forEach { slot ->
            val selected = slot == selectedSlot
            FilterChip(
                selected = selected,
                enabled = enabled,
                onClick = { onSlotSelected(slot) },
                colors = ChipDefaults.filterChipColors()
            ) {
                Text(
                    text = slot,
                    style = LocalTextStyle.current.copy(
                        fontSize = 14.sp,
                        letterSpacing = 0.sp,
                        lineHeight = TextUnit.Unspecified,
                        platformStyle = PlatformTextStyle(includeFontPadding = true)
                    )
                )
            }
        }
    }
}

@Composable
private fun BookingErrorBanner(message: String) {
    val radius = dimensionResource(R.dimen.radius_md)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(radius),
        backgroundColor = ServiceLinkTheme.extraColors.statusRejectedBg,
        elevation = 0.dp,
        border = BorderStroke(1.dp, ServiceLinkTheme.extraColors.statusRejectedText)
    ) {
        Text(
            text = message,
            color = ServiceLinkTheme.extraColors.statusRejectedText,
            style = LocalTextStyle.current.copy(
                fontSize = 13.sp,
                lineHeight = TextUnit.Unspecified,
                platformStyle = PlatformTextStyle(includeFontPadding = true)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(dimensionResource(R.dimen.spacing_md))
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun BookingScreenInitialPreview() {
    ServiceLinkTheme {
        BookingScreen(
            state = BookingUiState(
                serviceTitle = "Emergency Pipe & Leak Repair",
                providerName = "Samuel K. Plumbing",
                providerSummary = "Samuel K. Plumbing • $45.00 / visit",
                availabilitySummary = "Mon–Sat • 08:00 AM – 06:00 PM"
            ),
            onBackClick = {},
            onDateClick = {},
            onTimeClick = {},
            onSlotSelected = {},
            onLocationChange = {},
            onNotesChange = {},
            onSubmitClick = {},
            onConfirmSubmit = {},
            onDismissConfirm = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun BookingScreenPopulatedAndErrorPreview() {
    ServiceLinkTheme {
        BookingScreen(
            state = BookingUiState(
                serviceTitle = "Emergency Pipe & Leak Repair",
                providerName = "Samuel K. Plumbing",
                providerSummary = "Samuel K. Plumbing • $45.00 / visit",
                availabilitySummary = "Mon–Sat • 08:00 AM – 06:00 PM",
                date = "2026-12-20",
                time = "11:00 AM",
                availableSlots = listOf("09:00 AM", "11:00 AM", "02:00 PM", "04:30 PM"),
                selectedSlot = "11:00 AM",
                location = "221B Baker Street, Central District",
                notes = "Kitchen sink pipe leaking under cabinet.",
                submissionError = "Selected slot is no longer available. Please choose another time."
            ),
            onBackClick = {},
            onDateClick = {},
            onTimeClick = {},
            onSlotSelected = {},
            onLocationChange = {},
            onNotesChange = {},
            onSubmitClick = {},
            onConfirmSubmit = {},
            onDismissConfirm = {}
        )
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BookingScreenDarkPreview() {
    ServiceLinkTheme(darkTheme = true) {
        BookingScreen(
            state = BookingUiState(
                serviceTitle = "Emergency Pipe & Leak Repair",
                providerName = "Samuel K. Plumbing",
                providerSummary = "Samuel K. Plumbing • $45.00 / visit",
                availabilitySummary = "Mon–Sat • 08:00 AM – 06:00 PM",
                date = "2026-12-20",
                availableSlots = listOf("09:00 AM", "11:00 AM"),
                selectedSlot = "09:00 AM",
                time = "09:00 AM"
            ),
            onBackClick = {},
            onDateClick = {},
            onTimeClick = {},
            onSlotSelected = {},
            onLocationChange = {},
            onNotesChange = {},
            onSubmitClick = {},
            onConfirmSubmit = {},
            onDismissConfirm = {}
        )
    }
}
