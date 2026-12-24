package com.servicelink.app

import android.content.Intent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.servicelink.app.activities.BookingActivity
import com.servicelink.app.models.Service
import com.servicelink.app.models.User
import com.servicelink.app.ui.booking.BookingComposeHost
import com.servicelink.app.utils.Constants
import com.servicelink.app.utils.CryptoUtils
import com.servicelink.app.utils.SessionManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowLooper
import java.nio.charset.StandardCharsets
import java.util.Base64

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], shadows = [ShadowCryptoUtils::class])
class BookingComposeParityTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @After
    fun tearDown() {
        SessionManager(ApplicationProvider.getApplicationContext()).clearSession()
    }

    @Test
    fun bookingActivity_rendersUiAndValidatesForm() {
        seedCustomerSession()

        val controller = Robolectric.buildActivity(BookingActivity::class.java, buildBookingIntent()).setup()
        val activity = controller.get()
        ShadowLooper.idleMainLooper()

        try {
            val root = activity.findViewById<View>(R.id.main)
            assertEquals(View.VISIBLE, root.visibility)
            assertTrue(root.isAttachedToWindow)

            val title = activity.findViewById<android.widget.TextView>(R.id.tvBookingServiceTitle)
            val provider = activity.findViewById<android.widget.TextView>(R.id.tvBookingProviderName)
            val availability = activity.findViewById<android.widget.TextView>(R.id.tvBookingAvailabilitySummary)
            assertEquals("Emergency Pipe & Leak Repair", title.text.toString())
            assertEquals("Samuel K. Plumbing", provider.text.toString())
            assertEquals("Mon–Sat • 08:00 AM – 06:00 PM", availability.text.toString())

            activity.findViewById<View>(R.id.btnSubmitBooking).performClick()
            ShadowLooper.idleMainLooper()

            val tilDate = activity.findViewById<com.google.android.material.textfield.TextInputLayout>(R.id.tilBookingDate)
            val tilTime = activity.findViewById<com.google.android.material.textfield.TextInputLayout>(R.id.tilBookingTime)
            val tilLocation = activity.findViewById<com.google.android.material.textfield.TextInputLayout>(R.id.tilBookingLocation)
            assertEquals(activity.getString(R.string.error_date_required), tilDate.error?.toString())
            assertEquals(activity.getString(R.string.error_time_required), tilTime.error?.toString())
            assertEquals(activity.getString(R.string.error_location_required), tilLocation.error?.toString())
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun bookingScreen_slotSelectionAndFormInputs_dispatchCallbacksAndUpdateState() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        val stateController = BookingComposeHost.createInitialController(
            serviceTitle = "Emergency Pipe & Leak Repair",
            providerName = "Samuel K. Plumbing",
            providerSummary = "Samuel K. Plumbing • $45.00 / visit",
            availabilitySummary = "Mon–Sat • 08:00 AM – 06:00 PM"
        )
        var backClicked = false
        var dateClicked = false
        var timeClicked = false
        var submitClicked = false

        val callbacks = object : BookingComposeHost.Callbacks {
            override fun onBackClick() {
                backClicked = true
            }

            override fun onDateClick() {
                dateClicked = true
            }

            override fun onTimeClick() {
                timeClicked = true
            }

            override fun onSlotSelected(slot: String) {
                stateController.onSlotSelected(slot)
            }

            override fun onLocationChange(location: String) {
                stateController.onLocationChanged(location)
            }

            override fun onNotesChange(notes: String) {
                stateController.onNotesChanged(notes)
            }

            override fun onSubmitClick() {
                submitClicked = true
            }

            override fun onConfirmSubmit() {}
            override fun onDismissConfirm() {}
        }

        activity.setContentView(BookingComposeHost.createComposeView(activity, stateController, callbacks))
        stateController.setAvailableSlots(listOf("09:00 AM", "11:00 AM", "02:00 PM"))
        settleCompose()

        try {
            composeTestRule.onNodeWithText(activity.getString(R.string.availability_slots_label))
                .assertIsDisplayed()
            composeTestRule.onNodeWithText("11:00 AM").performClick()
            settleCompose()

            assertEquals("11:00 AM", stateController.currentState.selectedSlot)
            assertEquals("11:00 AM", stateController.currentState.time)

            composeTestRule.onNodeWithText(activity.getString(R.string.booking_location_label))
                .performScrollTo()
                .performTextInput("221B Baker St")
            composeTestRule.onNodeWithText(activity.getString(R.string.booking_notes_label))
                .performScrollTo()
                .performTextInput("Leaking pipe")
            settleCompose()

            assertEquals("221B Baker St", stateController.currentState.location)
            assertEquals("Leaking pipe", stateController.currentState.notes)

            composeTestRule.onNodeWithContentDescription(activity.getString(R.string.cd_back))
                .performClick()
            assertTrue(backClicked)

            composeTestRule.onNodeWithText(activity.getString(R.string.booking_date_label))
                .performScrollTo()
                .performClick()
            assertTrue(dateClicked)

            composeTestRule.onNodeWithText(activity.getString(R.string.booking_time_label))
                .performScrollTo()
                .performClick()
            assertTrue(timeClicked)

            composeTestRule.onNodeWithText(activity.getString(R.string.submit_booking))
                .performScrollTo()
                .performClick()
            assertTrue(submitClicked)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun bookingScreen_confirmDialogAndSubmittingState_behaveConsistently() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        val stateController = BookingComposeHost.createInitialController(
            serviceTitle = "Emergency Pipe & Leak Repair",
            providerName = "Samuel K. Plumbing",
            providerSummary = "Samuel K. Plumbing • $45.00 / visit",
            availabilitySummary = "Mon–Sat • 08:00 AM – 06:00 PM"
        )
        stateController.onDatePicked("2026-12-22")
        stateController.onTimePicked("09:00 AM")

        var confirmClicked = false
        var dismissClicked = false
        val callbacks = object : BookingComposeHost.Callbacks {
            override fun onBackClick() {}
            override fun onDateClick() {}
            override fun onTimeClick() {}
            override fun onSlotSelected(slot: String) {}
            override fun onLocationChange(location: String) {}
            override fun onNotesChange(notes: String) {}
            override fun onSubmitClick() {}
            override fun onConfirmSubmit() {
                confirmClicked = true
            }

            override fun onDismissConfirm() {
                dismissClicked = true
                stateController.setShowConfirmDialog(false)
            }
        }

        activity.setContentView(BookingComposeHost.createComposeView(activity, stateController, callbacks))
        stateController.setShowConfirmDialog(true)
        settleCompose()

        try {
            composeTestRule.onNodeWithText(activity.getString(R.string.booking_confirm_title))
                .assertIsDisplayed()
            composeTestRule.onNodeWithText(activity.getString(R.string.action_dismiss))
                .performClick()
            settleCompose()
            assertTrue(dismissClicked)
            assertFalse(stateController.currentState.showConfirmDialog)

            stateController.setShowConfirmDialog(true)
            settleCompose()
            composeTestRule.onNodeWithText(activity.getString(R.string.confirm_action_yes))
                .performClick()
            assertTrue(confirmClicked)

            stateController.setSubmitting(true)
            settleCompose()
            assertFalse(stateController.currentState.showConfirmDialog)
            composeTestRule.onNodeWithText(activity.getString(R.string.submit_booking))
                .performScrollTo()
                .assertIsNotEnabled()
        } finally {
            controller.pause().stop().destroy()
        }
    }

    private fun settleCompose() {
        ShadowLooper.idleMainLooper()
        composeTestRule.waitForIdle()
        ShadowLooper.idleMainLooper()
    }

    private fun buildBookingIntent(): Intent {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val service = Service(
            "srv-1",
            "Emergency Pipe & Leak Repair",
            "Plumbing",
            "Fix leaking kitchen and bathroom pipes",
            45.0,
            "/ visit",
            4.8,
            24,
            "Samuel K. Plumbing",
            "Master Plumber",
            "Central District",
            true,
            "Mon–Sat • 08:00 AM – 06:00 PM",
            true,
            0
        )
        return Intent(context, BookingActivity::class.java).apply {
            putExtra(Constants.EXTRA_SERVICE, service)
            putExtra(Constants.EXTRA_SERVICE_ID, service.id)
        }
    }

    private fun seedCustomerSession() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val exp = (System.currentTimeMillis() / 1000L) + 3600L
        val header = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".toByteArray(StandardCharsets.UTF_8))
        val payload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("{\"sub\":\"cust-1\",\"exp\":$exp}".toByteArray(StandardCharsets.UTF_8))
        val jwt = "$header.$payload.sig"
        val user = User(
            "cust-1",
            "Test Customer",
            "customer@example.com",
            "0912345678",
            Constants.ROLE_CUSTOMER,
            true
        )
        assertTrue(SessionManager(context).saveAuthSession(jwt, user))
    }
}

@Suppress("unused")
@Implements(CryptoUtils::class)
class ShadowCryptoUtils {
    companion object {
        @JvmStatic
        @Implementation
        fun encrypt(plaintext: String?): String? = plaintext

        @JvmStatic
        @Implementation
        fun decrypt(encryptedBase64: String?): String? = encryptedBase64
    }
}
