package com.servicelink.app;

import android.text.InputType;
import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.servicelink.app.activities.LoginActivity;
import com.servicelink.app.activities.RegisterActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
@Config(sdk = {35})
public class StageAuthUiTest {

    @Test
    public void loginActivity_hasVisibleTextColorMaskedPasswordAndValidation() {
        ActivityController<LoginActivity> controller = Robolectric.buildActivity(LoginActivity.class).setup();
        LoginActivity activity = controller.get();
        ShadowLooper.idleMainLooper();

        try {
            TextInputEditText etUsername = activity.findViewById(R.id.etLoginUsername);
            TextInputEditText etPassword = activity.findViewById(R.id.etLoginPassword);
            assertNotNull(etUsername);
            assertNotNull(etPassword);

            int expectedTextColor = activity.getColor(R.color.forest_charcoal);
            assertEquals(expectedTextColor, etUsername.getCurrentTextColor());
            assertEquals(expectedTextColor, etPassword.getCurrentTextColor());

            int passwordType = etPassword.getInputType() & InputType.TYPE_MASK_VARIATION;
            assertEquals(InputType.TYPE_TEXT_VARIATION_PASSWORD, passwordType);

            activity.findViewById(R.id.btnLogin).performClick();
            ShadowLooper.idleMainLooper();

            TextInputLayout tilUsername = activity.findViewById(R.id.tilLoginUsername);
            TextInputLayout tilPassword = activity.findViewById(R.id.tilLoginPassword);
            assertEquals(activity.getString(R.string.error_username_invalid), tilUsername.getError().toString());
            assertEquals(activity.getString(R.string.error_password_short), tilPassword.getError().toString());
        } finally {
            controller.pause().stop().destroy();
        }
    }

    @Test
    public void registerActivity_rendersRoleCardsAndVisibleInputs() {
        ActivityController<RegisterActivity> controller = Robolectric.buildActivity(RegisterActivity.class).setup();
        RegisterActivity activity = controller.get();
        ShadowLooper.idleMainLooper();

        try {
            View cardCustomer = activity.findViewById(R.id.cardRoleCustomer);
            View cardProvider = activity.findViewById(R.id.cardRoleProvider);
            assertNotNull(cardCustomer);
            assertNotNull(cardProvider);
            assertTrue(cardCustomer.isClickable());
            assertTrue(cardProvider.isClickable());

            cardProvider.performClick();
            ShadowLooper.idleMainLooper();

            TextInputEditText etEmail = activity.findViewById(R.id.etRegisterEmail);
            assertEquals(activity.getColor(R.color.forest_charcoal), etEmail.getCurrentTextColor());
        } finally {
            controller.pause().stop().destroy();
        }
    }
}
