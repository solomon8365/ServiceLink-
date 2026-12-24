package com.servicelink.app;

import android.content.Intent;
import android.view.View;

import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.android.material.textfield.TextInputLayout;
import com.google.gson.Gson;
import com.servicelink.app.activities.ChatActivity;
import com.servicelink.app.adapters.ChatMessageAdapter;
import com.servicelink.app.models.ChatMessage;
import com.servicelink.app.models.MessagingApiDtos;
import com.servicelink.app.models.User;
import com.servicelink.app.network.ChatWebSocketClient;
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
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
@Config(sdk = {35}, shadows = {ShadowCryptoUtils.class})
public class Stage3MessagingTest {

    private final Gson gson = new Gson();

    @After
    public void tearDown() {
        new SessionManager(ApplicationProvider.getApplicationContext()).clearSession();
    }

    @Test
    public void messagingDtos_parseConversationsMessagesAndUnreadCount() {
        String convJson = "{\n"
                + "  \"success\": true,\n"
                + "  \"conversations\": [\n"
                + "    {\n"
                + "      \"id\": \"conv-1\",\n"
                + "      \"customer_id\": \"cust-1\",\n"
                + "      \"provider_id\": \"prov-1\",\n"
                + "      \"booking_id\": \"book-1\",\n"
                + "      \"booking_code\": \"BK-100\",\n"
                + "      \"other_participant_name\": \"Samuel K. Plumbing\",\n"
                + "      \"last_message_preview\": \"Hello\",\n"
                + "      \"last_message_at\": \"2026-12-22T12:00:00Z\",\n"
                + "      \"unread_count\": 2\n"
                + "    }\n"
                + "  ]\n"
                + "}";

        MessagingApiDtos.ConversationsResponse convResp =
                gson.fromJson(convJson, MessagingApiDtos.ConversationsResponse.class);
        assertNotNull(convResp);
        assertTrue(convResp.isSuccess());
        assertEquals(1, convResp.getConversations().size());
        assertEquals("Samuel K. Plumbing", convResp.getConversations().get(0).getOtherParticipantName());
        assertEquals(2, convResp.getConversations().get(0).getUnreadCount());

        String msgJson = "{\n"
                + "  \"success\": true,\n"
                + "  \"messages\": [\n"
                + "    {\n"
                + "      \"id\": \"msg-1\",\n"
                + "      \"conversation_id\": \"conv-1\",\n"
                + "      \"sender_id\": \"cust-1\",\n"
                + "      \"message_text\": \"Hi there\",\n"
                + "      \"is_read\": false,\n"
                + "      \"created_at\": \"2026-12-22T12:01:00Z\"\n"
                + "    }\n"
                + "  ]\n"
                + "}";
        MessagingApiDtos.MessagesResponse msgResp =
                gson.fromJson(msgJson, MessagingApiDtos.MessagesResponse.class);
        assertNotNull(msgResp);
        assertEquals(1, msgResp.getMessages().size());
        assertEquals("Hi there", msgResp.getMessages().get(0).getMessageText());
    }

    @Test
    public void chatWebSocketClient_resolvesWsAndWssUrls() {
        assertEquals(
                "ws://192.168.137.1:3000/ws/chat",
                ChatWebSocketClient.resolveWebSocketUrl("http://192.168.137.1:3000/api/")
        );
        assertEquals(
                "wss://api.servicelink.example.com/ws/chat",
                ChatWebSocketClient.resolveWebSocketUrl("https://api.servicelink.example.com/api/")
        );
    }

    @Test
    public void chatMessageAdapter_deduplicatesByMessageId() {
        ChatMessage m1 = gson.fromJson(
                "{\"id\":\"m1\",\"conversation_id\":\"c1\",\"sender_id\":\"u1\",\"message_text\":\"One\"}",
                ChatMessage.class
        );
        ChatMessageAdapter adapter = new ChatMessageAdapter(Collections.singletonList(m1), "u1");
        assertEquals(1, adapter.getItemCount());

        adapter.addOrUpdateMessage(m1);
        assertEquals(1, adapter.getItemCount());

        ChatMessage m2 = gson.fromJson(
                "{\"id\":\"m2\",\"conversation_id\":\"c1\",\"sender_id\":\"u2\",\"message_text\":\"Two\"}",
                ChatMessage.class
        );
        adapter.addOrUpdateMessage(m2);
        assertEquals(2, adapter.getItemCount());
    }

    @Test
    public void chatActivity_validatesEmptyInput() {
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

        Intent intent = new Intent(ApplicationProvider.getApplicationContext(), ChatActivity.class);
        intent.putExtra(Constants.EXTRA_CONVERSATION_ID, "66666666-6666-4666-8666-666666666666");
        intent.putExtra(Constants.EXTRA_CONVERSATION_TITLE, "Samuel K. Plumbing");

        ActivityController<ChatActivity> controller =
                Robolectric.buildActivity(ChatActivity.class, intent).setup();
        ChatActivity activity = controller.get();
        ShadowLooper.idleMainLooper();

        try {
            RecyclerView rv = activity.findViewById(R.id.rvChatMessages);
            assertNotNull(rv);
            assertEquals(View.GONE, activity.findViewById(R.id.cardChatError).getVisibility());

            activity.findViewById(R.id.btnChatSend).performClick();
            ShadowLooper.idleMainLooper();

            TextInputLayout tilInput = activity.findViewById(R.id.tilChatInput);
            assertEquals(activity.getString(R.string.messaging_empty_message_error), tilInput.getError().toString());
        } finally {
            controller.pause().stop().destroy();
        }
    }
}
