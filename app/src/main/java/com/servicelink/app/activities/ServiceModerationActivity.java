package com.servicelink.app.activities;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.servicelink.app.R;
import com.servicelink.app.models.ModerationApiDtos;
import com.servicelink.app.repositories.ModerationRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.Locale;

/**
 * Provider screen for viewing service moderation status, events, and submitting appeals.
 */
public class ServiceModerationActivity extends AppCompatActivity {

    private ModerationRepository moderationRepository;
    private LinearProgressIndicator progressBar;
    private TextView tvTitle;
    private TextView tvStatus;
    private TextView tvReason;
    private MaterialCardView cardAppealForm;
    private TextInputEditText etAppealMessage;
    private MaterialButton btnSubmitAppeal;
    private TextView tvHistory;
    private String serviceId = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_PROVIDER) == null) {
            return;
        }
        setContentView(R.layout.activity_service_moderation);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        moderationRepository = new ModerationRepository(this);
        serviceId = getIntent().getStringExtra(Constants.EXTRA_SERVICE_ID);
        if (serviceId == null || serviceId.trim().isEmpty()) {
            finish();
            return;
        }

        ImageButton btnBack = findViewById(R.id.btnBackServiceModeration);
        progressBar = findViewById(R.id.progressServiceModeration);
        tvTitle = findViewById(R.id.tvModerationServiceTitle);
        tvStatus = findViewById(R.id.tvModerationStatus);
        tvReason = findViewById(R.id.tvModerationReason);
        cardAppealForm = findViewById(R.id.cardAppealForm);
        etAppealMessage = findViewById(R.id.etAppealMessage);
        btnSubmitAppeal = findViewById(R.id.btnSubmitAppeal);
        tvHistory = findViewById(R.id.tvModerationHistory);

        btnBack.setOnClickListener(v -> finish());
        btnSubmitAppeal.setOnClickListener(v -> submitAppeal());

        loadModeration();
    }

    private void loadModeration() {
        progressBar.setVisibility(View.VISIBLE);
        moderationRepository.getProviderServiceModeration(serviceId, new ModerationRepository.ProviderModerationCallback() {
            @Override
            public void onSuccess(ModerationApiDtos.ProviderModerationResponse response) {
                progressBar.setVisibility(View.GONE);
                ModerationApiDtos.ModeratedServiceItem svc = response.getService();
                if (svc != null) {
                    tvTitle.setText(svc.getTitle());
                    String status = svc.getModerationStatus();
                    tvStatus.setText(status.toUpperCase(Locale.US));
                    tvReason.setText(svc.getModerationReason().isEmpty() ? "No active moderation issues." : svc.getModerationReason());
                    boolean canAppeal = "flagged".equals(status) || "temporarily_suspended".equals(status);
                    cardAppealForm.setVisibility(canAppeal ? View.VISIBLE : View.GONE);
                }

                StringBuilder history = new StringBuilder();
                for (ModerationApiDtos.ModerationAppeal appeal : response.getAppeals()) {
                    history.append("Appeal [").append(appeal.getStatus()).append("]: ").append(appeal.getMessage()).append("\n");
                }
                for (ModerationApiDtos.ModerationEvent ev : response.getEvents()) {
                    history.append("• ").append(ev.getAction()).append(" — ").append(ev.getReason()).append("\n");
                }
                tvHistory.setText(history.toString().trim());
            }

            @Override
            public void onError(String message, int statusCode) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(ServiceModerationActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void submitAppeal() {
        String msg = etAppealMessage.getText() == null ? "" : etAppealMessage.getText().toString().trim();
        if (msg.length() < 10) {
            etAppealMessage.setError("Enter at least 10 characters");
            return;
        }
        progressBar.setVisibility(View.VISIBLE);
        btnSubmitAppeal.setEnabled(false);
        moderationRepository.submitAppeal(serviceId, msg, new ModerationRepository.BasicCallback() {
            @Override
            public void onSuccess(String message) {
                progressBar.setVisibility(View.GONE);
                btnSubmitAppeal.setEnabled(true);
                etAppealMessage.setText("");
                Toast.makeText(ServiceModerationActivity.this, message, Toast.LENGTH_SHORT).show();
                loadModeration();
            }

            @Override
            public void onError(String message, int statusCode) {
                progressBar.setVisibility(View.GONE);
                btnSubmitAppeal.setEnabled(true);
                Toast.makeText(ServiceModerationActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }
}
