package com.servicelink.app.activities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.servicelink.app.R;
import com.servicelink.app.models.ModerationApiDtos;
import com.servicelink.app.repositories.ModerationRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Admin moderation queue for flagged and suspended service listings.
 */
public class AdminModerationActivity extends AppCompatActivity {

    private ModerationRepository moderationRepository;
    private SwipeRefreshLayout swipeRefreshLayout;
    private LinearProgressIndicator progressBar;
    private TextView tvEmpty;
    private ModerationQueueAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_ADMIN) == null) {
            return;
        }
        setContentView(R.layout.activity_admin_moderation);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        moderationRepository = new ModerationRepository(this);
        ImageButton btnBack = findViewById(R.id.btnBackAdminModeration);
        swipeRefreshLayout = findViewById(R.id.swipeAdminModeration);
        progressBar = findViewById(R.id.progressAdminModeration);
        tvEmpty = findViewById(R.id.tvAdminModerationEmpty);
        RecyclerView rv = findViewById(R.id.rvAdminModeration);

        btnBack.setOnClickListener(v -> finish());
        swipeRefreshLayout.setOnRefreshListener(this::loadQueue);

        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ModerationQueueAdapter();
        rv.setAdapter(adapter);
        loadQueue();
    }

    private void loadQueue() {
        progressBar.setVisibility(View.VISIBLE);
        moderationRepository.getAdminModerationQueue(null, new ModerationRepository.AdminQueueCallback() {
            @Override
            public void onSuccess(List<ModerationApiDtos.ModeratedServiceItem> services) {
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                adapter.submitList(services);
                tvEmpty.setVisibility(services.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message, int statusCode) {
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                Toast.makeText(AdminModerationActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void confirmDecision(ModerationApiDtos.ModeratedServiceItem item, String action) {
        EditText input = new EditText(this);
        input.setHint(R.string.moderation_reason_deactivate_hint);
        new MaterialAlertDialogBuilder(this)
                .setTitle(action.toUpperCase(Locale.US) + ": " + item.getTitle())
                .setView(input)
                .setPositiveButton(R.string.action_confirm, (d, w) -> {
                    String reason = input.getText().toString().trim();
                    progressBar.setVisibility(View.VISIBLE);
                    moderationRepository.decideAdminServiceModeration(item.getId(), action, reason, new ModerationRepository.BasicCallback() {
                        @Override
                        public void onSuccess(String message) {
                            progressBar.setVisibility(View.GONE);
                            Toast.makeText(AdminModerationActivity.this, message, Toast.LENGTH_SHORT).show();
                            loadQueue();
                        }

                        @Override
                        public void onError(String message, int statusCode) {
                            progressBar.setVisibility(View.GONE);
                            Toast.makeText(AdminModerationActivity.this, message, Toast.LENGTH_LONG).show();
                        }
                    });
                })
                .setNegativeButton(R.string.packages_cancel, null)
                .show();
    }

    private class ModerationQueueAdapter extends RecyclerView.Adapter<ModerationQueueAdapter.ViewHolder> {
        private final List<ModerationApiDtos.ModeratedServiceItem> items = new ArrayList<>();

        void submitList(List<ModerationApiDtos.ModeratedServiceItem> list) {
            items.clear();
            if (list != null) items.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_moderation_service, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            ModerationApiDtos.ModeratedServiceItem item = items.get(position);
            holder.tvTitle.setText(item.getTitle());
            holder.tvStatus.setText(item.getModerationStatus().toUpperCase(Locale.US));
            holder.tvMeta.setText(String.format(Locale.US, "%s • %d reports • %d pending appeals",
                    item.getProviderName(), item.getActiveReportCount(), item.getPendingAppealCount()));
            holder.tvReason.setText(item.getModerationReason());
            holder.btnRestore.setOnClickListener(v -> confirmDecision(item, "restore"));
            holder.btnDeactivate.setOnClickListener(v -> confirmDecision(item, "deactivate"));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            final TextView tvTitle, tvStatus, tvMeta, tvReason;
            final MaterialButton btnRestore, btnDeactivate;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvTitle = itemView.findViewById(R.id.tvModItemTitle);
                tvStatus = itemView.findViewById(R.id.tvModItemStatus);
                tvMeta = itemView.findViewById(R.id.tvModItemMeta);
                tvReason = itemView.findViewById(R.id.tvModItemReason);
                btnRestore = itemView.findViewById(R.id.btnModItemRestore);
                btnDeactivate = itemView.findViewById(R.id.btnModItemDeactivate);
            }
        }
    }
}
