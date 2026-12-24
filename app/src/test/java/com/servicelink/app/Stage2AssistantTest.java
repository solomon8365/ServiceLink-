package com.servicelink.app;

import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.android.material.textfield.TextInputLayout;
import com.google.gson.Gson;
import com.servicelink.app.activities.ServiceAssistantActivity;
import com.servicelink.app.models.AssistantChatRequest;
import com.servicelink.app.models.AssistantChatResponse;
import com.servicelink.app.models.User;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.SessionManager;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
@Config(sdk = {35}, shadows = {ShadowCryptoUtils.class})
public class Stage2AssistantTest {

    private final Gson gson = new Gson();

    @After
    public void tearDown() {
        new SessionManager(ApplicationProvider.getApplicationContext()).clearSession();
    }

    @Test
    public void assistantDtos_serializeAndDeserializeSafely() {
        AssistantChatRequest request = new AssistantChatRequest("I need a plumber", "conv-1", false);
        String reqJson = gson.toJson(request);
        assertTrue(reqJson.contains("\"message\":\"I need a plumber\""));
        assertTrue(reqJson.contains("\"conversation_id\":\"conv-1\""));

        String responseJson = "{\n"
                + "  \"success\": true,\n"
                + "  \"message\": \"I found 1 verified Electrical service in Debre Birhan.\",\n"
                + "  \"needs_clarification\": false,\n"
                + "  \"intent\": {\n"
                + "    \"category\": \"Electrical\",\n"
                + "    \"location\": \"Debre Birhan\",\n"
                + "    \"maxPrice\": 2000,\n"
                + "    \"currency\": \"ETB\"\n"
                + "  },\n"
                + "  \"recommendations\": [],\n"
                + "  \"suggestions\": [\"Show me cheaper ones\"]\n"
                + "}";

        AssistantChatResponse response = gson.fromJson(responseJson, AssistantChatResponse.class);
        assertNotNull(response);
        assertTrue(response.isSuccess());
        assertFalse(response.isNeedsClarification());
        assertEquals("Electrical", response.getIntent().getCategory());
        assertEquals("Debre Birhan", response.getIntent().getLocation());
        assertEquals(2000.0, response.getIntent().getMaxPrice(), 0.01);
        assertEquals("ETB", response.getIntent().getCurrency());
        assertTrue(response.getRecommendations().isEmpty());
        assertEquals(1, response.getSuggestions().size());
    }

    @Test
    public void serviceAssistantActivity_rendersWelcomeAndValidatesEmptyInput() {
        SessionManager sessionManager = new SessionManager(ApplicationProvider.getApplicationContext());
        long exp = (System.currentTimeMillis() / 1000L) + 3600L;
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"sub\":\"cust-1\",\"exp\":" + exp + "}").getBytes(StandardCharsets.UTF_8));
        String jwt = header + "." + payload + ".sig";
        User customer = new User(
                "cust-1",
                "Abebe Kebede",
                "abebe@example.com",
                "0912345678",
                Constants.ROLE_CUSTOMER,
                true
        );
        assertTrue(sessionManager.saveAuthSession(jwt, customer));

        ActivityController<ServiceAssistantActivity> controller =
                Robolectric.buildActivity(ServiceAssistantActivity.class).setup();
        ServiceAssistantActivity activity = controller.get();
        ShadowLooper.idleMainLooper();

        try {
            RecyclerView rv = activity.findViewById(R.id.rvAssistantMessages);
            assertNotNull(rv);
            assertNotNull(rv.getAdapter());
            assertEquals(1, rv.getAdapter().getItemCount());

            RecyclerView.ViewHolder vh = rv.findViewHolderForAdapterPosition(0);
            assertNotNull(vh);
            TextView tvAssistant = vh.itemView.findViewById(R.id.tvAssistantMessage);
            assertEquals(activity.getString(R.string.assistant_welcome_message), tvAssistant.getText().toString());

            activity.findViewById(R.id.btnAssistantSend).performClick();
            ShadowLooper.idleMainLooper();

            TextInputLayout tilInput = activity.findViewById(R.id.tilAssistantInput);
            assertEquals(activity.getString(R.string.assistant_error_empty_message), tilInput.getError().toString());
            assertEquals(View.GONE, activity.findViewById(R.id.cardAssistantError).getVisibility());
        } finally {
            controller.pause().stop().destroy();
        }
    }
}
