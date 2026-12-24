package com.servicelink.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.servicelink.app.ui.booking.BookingComposeHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
class VisualBaselineTest {

    companion object {
        @JvmStatic
        @BeforeClass
        fun clearScreenshotDirOnce() {
            val dir = File("build/outputs/screenshots/${VisualBaselineTest::class.java.simpleName}")
            if (dir.exists()) {
                dir.deleteRecursively()
            }
        }
    }

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @Test
    fun testBookingForm_initialAndPopulatedStates_compose() {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        val activity = controller.get()
        val stateController = BookingComposeHost.createInitialController(
            serviceTitle = "Emergency Pipe & Leak Repair",
            providerName = "Samuel K. Plumbing",
            providerSummary = "Samuel K. Plumbing • $45.00 / visit",
            availabilitySummary = "Mon–Sat • 08:00 AM – 06:00 PM"
        )
        val composeView = BookingComposeHost.createComposeView(activity, stateController, noopCallbacks())
        activity.setContentView(composeView)
        settleCompose()

        val root = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
        assertTrue(root is ComposeView)
        assertEquals(View.VISIBLE, root.visibility)
        assertEquals("Emergency Pipe & Leak Repair", stateController.currentState.serviceTitle)

        captureView(root, "testBookingForm_initialAndPopulatedStates_01_initial")

        stateController.onDatePicked("2026-12-20")
        stateController.setAvailableSlots(listOf("09:00 AM", "11:00 AM", "02:00 PM", "04:30 PM"))
        stateController.onSlotSelected("11:00 AM")
        stateController.onLocationChanged("221B Baker Street, Central District")
        stateController.onNotesChanged("Kitchen sink pipe leaking under cabinet.\nPlease bring replacement washer.")
        settleCompose()

        assertEquals(4, stateController.currentState.availableSlots.size)
        assertEquals("11:00 AM", stateController.currentState.time)

        captureView(root, "testBookingForm_initialAndPopulatedStates_02_slotsAndFilledForm")
        controller.pause().stop().destroy()
    }

    @Test
    fun testBookingForm_errorAndUnavailableStates_compose() {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java).setup()
        val activity = controller.get()
        val stateController = BookingComposeHost.createInitialController(
            serviceTitle = "Emergency Pipe & Leak Repair",
            providerName = "Samuel K. Plumbing",
            providerSummary = "Samuel K. Plumbing • $45.00 / visit",
            availabilitySummary = "Mon–Sat • 08:00 AM – 06:00 PM"
        )
        val composeView = BookingComposeHost.createComposeView(activity, stateController, noopCallbacks())
        activity.setContentView(composeView)

        stateController.onDatePicked("2026-12-21")
        stateController.onTimePicked("10:00 AM")
        stateController.onNotesChanged("Inspect bathroom shower pressure valve")
        stateController.setFieldErrors(
            dateError = activity.getString(R.string.error_date_required),
            timeError = null,
            locationError = activity.getString(R.string.error_location_required),
            notesError = null
        )
        stateController.setSubmissionError("Selected slot is no longer available. Please choose another time.")
        settleCompose()

        val root = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
        assertTrue(root is ComposeView)
        assertFalse(stateController.currentState.locationError.isNullOrEmpty())

        captureView(root, "testBookingForm_errorAndUnavailableStates_03_validationAndErrorBanner")

        stateController.clearValidationAndErrorBanner()
        stateController.onLocationChanged("45 Oakwood Avenue, Apt 3B")
        stateController.setDateUnavailable(activity.getString(R.string.availability_unavailable))
        settleCompose()

        assertEquals(
            activity.getString(R.string.availability_unavailable),
            stateController.currentState.availabilityStatusMessage
        )

        captureView(root, "testBookingForm_errorAndUnavailableStates_04_unavailableDate")
        controller.pause().stop().destroy()
    }

    private fun settleCompose() {
        ShadowLooper.idleMainLooper()
        composeTestRule.waitForIdle()
        ShadowLooper.idleMainLooper()
    }

    private fun noopCallbacks(): BookingComposeHost.Callbacks = object : BookingComposeHost.Callbacks {
        override fun onBackClick() {}
        override fun onDateClick() {}
        override fun onTimeClick() {}
        override fun onSlotSelected(slot: String) {}
        override fun onLocationChange(location: String) {}
        override fun onNotesChange(notes: String) {}
        override fun onSubmitClick() {}
        override fun onConfirmSubmit() {}
        override fun onDismissConfirm() {}
    }

    private fun captureView(view: View, fileName: String) {
        val width = if (view.width > 0) view.width else 1080
        val height = if (view.height > 0) view.height else 2400
        if (view.width == 0 || view.height == 0) {
            view.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, width, height)
        }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        view.draw(canvas)
        saveScreenshot(bitmap, fileName)
    }

    private fun saveScreenshot(bitmap: Bitmap, fileName: String) {
        val localDir = File("build/outputs/screenshots/${this::class.java.simpleName}/after")
        if (!localDir.exists()) {
            localDir.mkdirs()
        }
        val file = File(localDir, "$fileName.png")
        try {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            println("SCREENSHOT_DIR: ${localDir.absolutePath}")
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }
}
