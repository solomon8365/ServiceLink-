package com.servicelink.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.servicelink.app.BuildConfig;
import com.servicelink.app.R;
import com.servicelink.app.models.AuthResponse;
import com.servicelink.app.models.SettingsApiDtos;
import com.servicelink.app.models.User;
import com.servicelink.app.repositories.SettingsRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;
import com.servicelink.app.utils.PreferencesManager;

import retrofit2.Call;

/**
 * Role-aware Settings & Personalization screen supporting Account, Notifications,
 * Modern Forest Appearance (Light/Dark/System), Language & Region, Privacy & Security, and Support.
 */
public class SettingsActivity extends AppCompatActivity {

    private SettingsRepository settingsRepository;
    private PreferencesManager preferencesManager;
    private User currentUser;
    private String normalizedRole = "";

    private LinearProgressIndicator progressBar;
    private MaterialCardView cardError;
    private TextView tvError;
    private TextView tvAccountInfo;
    private TextView tvActiveDevices;
    private TextView tvDeletionPending;
    private MaterialButton btnDeleteAccount;

    private SwitchMaterial switchBookings;
    private SwitchMaterial switchProviderResponses;
    private SwitchMaterial switchMessages;
    private SwitchMaterial switchReminders;
    private SwitchMaterial switchPromotions;

    private ChipGroup chipGroupTheme;
    private ChipGroup chipGroupLanguage;
    private ChipGroup chipGroupCurrency;
    private ChipGroup chipGroupDateFormat;
    private MaterialButton btnSaveSettings;

    private Call<SettingsApiDtos.UserSettingsResponse> loadCall;
    private Call<SettingsApiDtos.UserSettingsResponse> saveCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        currentUser = NavigationHelper.requireAuthenticatedRole(this);
        if (currentUser == null) {
            return;
        }
        setContentView(R.layout.activity_settings);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        settingsRepository = new SettingsRepository(this);
        preferencesManager = new PreferencesManager(this);
        normalizedRole = Constants.normalizeRole(currentUser.getRole());

        bindViews();
        bindRoleVisibility();
        bindLocalDefaults();
        bindListeners();
        loadRemoteSettings();
    }

    private void bindViews() {
        ImageButton btnBack = findViewById(R.id.btnSettingsBack);
        btnBack.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        progressBar = findViewById(R.id.progressSettings);
        cardError = findViewById(R.id.cardSettingsError);
        tvError = findViewById(R.id.tvSettingsError);
        tvAccountInfo = findViewById(R.id.tvSettingsAccountInfo);
        tvActiveDevices = findViewById(R.id.tvSettingsActiveDevices);
        tvDeletionPending = findViewById(R.id.tvSettingsDeletionPending);
        btnDeleteAccount = findViewById(R.id.btnSettingsDeleteAccount);

        switchBookings = findViewById(R.id.switchNotifBookings);
        switchProviderResponses = findViewById(R.id.switchNotifProviderResponses);
        switchMessages = findViewById(R.id.switchNotifMessages);
        switchReminders = findViewById(R.id.switchNotifReminders);
        switchPromotions = findViewById(R.id.switchNotifPromotions);

        chipGroupTheme = findViewById(R.id.chipGroupTheme);
        chipGroupLanguage = findViewById(R.id.chipGroupLanguage);
        chipGroupCurrency = findViewById(R.id.chipGroupCurrency);
        chipGroupDateFormat = findViewById(R.id.chipGroupDateFormat);
        btnSaveSettings = findViewById(R.id.btnSaveSettings);

        TextView tvAppVersion = findViewById(R.id.tvSettingsAppVersion);
        tvAppVersion.setText(getString(R.string.settings_app_version, BuildConfig.VERSION_NAME));
    }

    private void bindRoleVisibility() {
        String usernameSuffix = currentUser.getUsername().isEmpty() ? "" : " (@" + currentUser.getUsername() + ")";
        tvAccountInfo.setText(currentUser.getFullName() + usernameSuffix + " • " + currentUser.getEmail() + " (" + normalizedRole + ")");
        tvActiveDevices.setText(getString(R.string.settings_active_devices, 1));

        boolean isAdmin = Constants.ROLE_ADMIN.equals(normalizedRole);
        boolean isProvider = Constants.ROLE_PROVIDER.equals(normalizedRole);
        btnDeleteAccount.setVisibility(isAdmin ? View.GONE : View.VISIBLE);
        switchProviderResponses.setVisibility(isProvider || isAdmin ? View.GONE : View.VISIBLE);

        MaterialButton btnSupport = findViewById(R.id.btnSettingsContactSupport);
        btnSupport.setVisibility(isAdmin ? View.GONE : View.VISIBLE);
    }

    private void bindLocalDefaults() {
        switchBookings.setChecked(preferencesManager.isNotifBookingUpdates());
        switchProviderResponses.setChecked(preferencesManager.isNotifProviderResponses());
        switchMessages.setChecked(preferencesManager.isNotifMessages());
        switchReminders.setChecked(preferencesManager.isNotifReminders());
        switchPromotions.setChecked(preferencesManager.isNotifPromotions());

        checkThemeChip(preferencesManager.getThemeMode());
        checkLanguageChip(preferencesManager.getLanguage());
        checkCurrencyChip(preferencesManager.getCurrencyDisplay());
        checkDateFormatChip(preferencesManager.getDateFormat());
    }

    private void bindListeners() {
        findViewById(R.id.btnSettingsEditProfile).setOnClickListener(v -> {
            if (Constants.ROLE_PROVIDER.equals(normalizedRole)) {
                startActivity(new Intent(this, EditProviderProfileActivity.class));
            } else if (Constants.ROLE_ADMIN.equals(normalizedRole)) {
                startActivity(new Intent(this, AdminProfileActivity.class));
            } else {
                startActivity(new Intent(this, ProfileActivity.class));
            }
        });

        findViewById(R.id.btnSettingsChangeEmail).setOnClickListener(v -> showChangeEmailDialog());
        findViewById(R.id.btnSettingsChangePassword).setOnClickListener(v -> showChangePasswordDialog());
        chipGroupTheme.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds == null || checkedIds.isEmpty()) {
                return;
            }
            String chosen = getSelectedThemeMode();
            if (!chosen.equals(preferencesManager.getThemeMode())) {
                preferencesManager.setThemeMode(chosen);
            }
        });
        chipGroupLanguage.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds == null || checkedIds.isEmpty()) {
                return;
            }
            String chosen = getSelectedLanguage();
            if (!chosen.equals(preferencesManager.getLanguage())) {
                preferencesManager.setLanguage(chosen);
            }
        });
        btnSaveSettings.setOnClickListener(v -> savePreferences());
        findViewById(R.id.btnSettingsLogoutAll).setOnClickListener(v -> confirmLogoutAll());
        btnDeleteAccount.setOnClickListener(v -> showDeletionRequestDialog());

        findViewById(R.id.btnSettingsFaqs).setOnClickListener(v -> showInfoDialog(
                getString(R.string.settings_faqs),
                getString(R.string.settings_faqs_body)
        ));
        findViewById(R.id.btnSettingsContactSupport).setOnClickListener(v -> showInfoDialog(
                getString(R.string.settings_contact_support),
                getString(R.string.settings_contact_support_body)
        ));
        findViewById(R.id.btnSettingsTerms).setOnClickListener(v -> showInfoDialog(
                getString(R.string.settings_terms),
                getString(R.string.settings_terms_body)
        ));
        findViewById(R.id.btnSettingsPrivacyPolicy).setOnClickListener(v -> showInfoDialog(
                getString(R.string.settings_privacy_policy),
                getString(R.string.settings_privacy_policy_body)
        ));
    }

    private void loadRemoteSettings() {
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);
        loadCall = settingsRepository.getSettings(new SettingsRepository.SettingsCallback() {
            @Override
            public void onSuccess(SettingsApiDtos.UserSettings settings, String message) {
                loadCall = null;
                progressBar.setVisibility(View.GONE);
                if (isFinishing() || isDestroyed() || settings == null) {
                    return;
                }
                SettingsApiDtos.NotificationPreferences np = settings.getNotificationPreferences();
                switchBookings.setChecked(np.isBookingUpdates());
                switchProviderResponses.setChecked(np.isProviderResponses());
                switchMessages.setChecked(np.isMessages());
                switchReminders.setChecked(np.isReminders());
                switchPromotions.setChecked(np.isPromotions());

                checkThemeChip(settings.getThemeMode());
                checkLanguageChip(preferencesManager.getLanguage());
                checkCurrencyChip(settings.getCurrencyDisplay());
                checkDateFormatChip(settings.getDateFormat());

                tvActiveDevices.setText(getString(R.string.settings_active_devices, settings.getActiveDevices()));
                boolean pendingDel = "pending".equalsIgnoreCase(settings.getDeletionRequestStatus());
                tvDeletionPending.setVisibility(pendingDel ? View.VISIBLE : View.GONE);
                if (pendingDel) {
                    btnDeleteAccount.setEnabled(false);
                }
            }

            @Override
            public void onError(String message, int statusCode) {
                loadCall = null;
                progressBar.setVisibility(View.GONE);
            }
        });
    }

    private void savePreferences() {
        if (saveCall != null) {
            return;
        }
        String theme = getSelectedThemeMode();
        String lang = getSelectedLanguage();
        String currency = getSelectedCurrency();
        String dateFormat = getSelectedDateFormat();

        SettingsApiDtos.NotificationPreferences np = new SettingsApiDtos.NotificationPreferences(
                switchBookings.isChecked(),
                switchProviderResponses.isChecked(),
                switchMessages.isChecked(),
                switchReminders.isChecked(),
                switchPromotions.isChecked()
        );

        btnSaveSettings.setEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        cardError.setVisibility(View.GONE);

        saveCall = settingsRepository.updateSettings(
                new SettingsApiDtos.UpdateSettingsRequest(np, theme, lang, dateFormat, currency),
                new SettingsRepository.SettingsCallback() {
                    @Override
                    public void onSuccess(SettingsApiDtos.UserSettings settings, String message) {
                        saveCall = null;
                        btnSaveSettings.setEnabled(true);
                        progressBar.setVisibility(View.GONE);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        preferencesManager.saveNotificationPrefs(
                                np.isBookingUpdates(),
                                np.isProviderResponses(),
                                np.isMessages(),
                                np.isReminders(),
                                np.isPromotions()
                        );
                        preferencesManager.setCurrencyDisplay(currency);
                        preferencesManager.setDateFormat(dateFormat);
                        preferencesManager.setThemeMode(theme);
                        preferencesManager.setLanguage(lang);
                        Toast.makeText(SettingsActivity.this, message, Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String message, int statusCode) {
                        saveCall = null;
                        btnSaveSettings.setEnabled(true);
                        progressBar.setVisibility(View.GONE);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        tvError.setText(message);
                        cardError.setVisibility(View.VISIBLE);
                    }
                }
        );
    }

    private void showChangePasswordDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = getResources().getDimensionPixelSize(R.dimen.spacing_lg);
        layout.setPadding(pad, pad / 2, pad, 0);

        EditText etCur = createPasswordInput(getString(R.string.current_password_label));
        EditText etNew = createPasswordInput(getString(R.string.new_password_label));
        EditText etConf = createPasswordInput(getString(R.string.confirm_password_label));
        layout.addView(etCur);
        layout.addView(etNew);
        layout.addView(etConf);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settings_change_password)
                .setView(layout)
                .setPositiveButton(R.string.action_save, (d, w) -> {
                    String cur = textOf(etCur);
                    String nw = textOf(etNew);
                    String cf = textOf(etConf);
                    progressBar.setVisibility(View.VISIBLE);
                    settingsRepository.changePassword(cur, nw, cf, new SettingsRepository.ActionCallback() {
                        @Override
                        public void onSuccess(String message) {
                            progressBar.setVisibility(View.GONE);
                            Toast.makeText(SettingsActivity.this, message, Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(String message, int statusCode) {
                            progressBar.setVisibility(View.GONE);
                            tvError.setText(message);
                            cardError.setVisibility(View.VISIBLE);
                        }
                    });
                })
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    private void showChangeEmailDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = getResources().getDimensionPixelSize(R.dimen.spacing_lg);
        layout.setPadding(pad, pad / 2, pad, 0);

        EditText etEmail = new EditText(this);
        etEmail.setHint(R.string.settings_email_hint);
        etEmail.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText etCur = createPasswordInput(getString(R.string.current_password_label));
        layout.addView(etEmail);
        layout.addView(etCur);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settings_change_email)
                .setView(layout)
                .setPositiveButton(R.string.action_save, (d, w) -> {
                    progressBar.setVisibility(View.VISIBLE);
                    settingsRepository.changeEmail(textOf(etCur), textOf(etEmail), new SettingsRepository.UserUpdateCallback() {
                        @Override
                        public void onSuccess(AuthResponse response) {
                            progressBar.setVisibility(View.GONE);
                            if (response.getUser() != null) {
                                currentUser = response.getUser();
                                bindRoleVisibility();
                            }
                            Toast.makeText(SettingsActivity.this, response.getMessage(), Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(String message, int statusCode) {
                            progressBar.setVisibility(View.GONE);
                            tvError.setText(message);
                            cardError.setVisibility(View.VISIBLE);
                        }
                    });
                })
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    private void confirmLogoutAll() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settings_sign_out_all)
                .setMessage(R.string.logout_confirm_message)
                .setPositiveButton(R.string.confirm_action_yes, (d, w) -> {
                    progressBar.setVisibility(View.VISIBLE);
                    settingsRepository.logoutAllDevices(new SettingsRepository.ActionCallback() {
                        @Override
                        public void onSuccess(String message) {
                            progressBar.setVisibility(View.GONE);
                            tvActiveDevices.setText(getString(R.string.settings_active_devices, 0));
                            Toast.makeText(SettingsActivity.this, message, Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(String message, int statusCode) {
                            progressBar.setVisibility(View.GONE);
                            tvError.setText(message);
                            cardError.setVisibility(View.VISIBLE);
                        }
                    });
                })
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    private void showDeletionRequestDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = getResources().getDimensionPixelSize(R.dimen.spacing_lg);
        layout.setPadding(pad, pad / 2, pad, 0);

        EditText etPass = createPasswordInput(getString(R.string.current_password_label));
        EditText etReason = new EditText(this);
        etReason.setHint(R.string.reschedule_reason_hint);
        layout.addView(etPass);
        layout.addView(etReason);

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settings_delete_account)
                .setView(layout)
                .setPositiveButton(R.string.settings_delete_account, (d, w) -> {
                    progressBar.setVisibility(View.VISIBLE);
                    settingsRepository.requestAccountDeletion(textOf(etPass), textOf(etReason), new SettingsRepository.ActionCallback() {
                        @Override
                        public void onSuccess(String message) {
                            progressBar.setVisibility(View.GONE);
                            tvDeletionPending.setVisibility(View.VISIBLE);
                            btnDeleteAccount.setEnabled(false);
                            Toast.makeText(SettingsActivity.this, message, Toast.LENGTH_LONG).show();
                        }

                        @Override
                        public void onError(String message, int statusCode) {
                            progressBar.setVisibility(View.GONE);
                            tvError.setText(message);
                            cardError.setVisibility(View.VISIBLE);
                        }
                    });
                })
                .setNegativeButton(R.string.action_dismiss, null)
                .show();
    }

    private void showInfoDialog(String title, String body) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setMessage(body)
                .setPositiveButton(R.string.action_dismiss, null)
                .show();
    }

    private EditText createPasswordInput(String hint) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        return et;
    }

    private String textOf(EditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }

    private void checkThemeChip(String mode) {
        if ("light".equals(mode)) {
            chipGroupTheme.check(R.id.chipThemeLight);
        } else if ("dark".equals(mode)) {
            chipGroupTheme.check(R.id.chipThemeDark);
        } else {
            chipGroupTheme.check(R.id.chipThemeSystem);
        }
    }

    private String getSelectedThemeMode() {
        int id = chipGroupTheme.getCheckedChipId();
        if (id == R.id.chipThemeLight) return "light";
        if (id == R.id.chipThemeDark) return "dark";
        return "system";
    }

    private void checkLanguageChip(String lang) {
        chipGroupLanguage.check("am".equals(lang) ? R.id.chipLangAm : R.id.chipLangEn);
    }

    private String getSelectedLanguage() {
        return chipGroupLanguage.getCheckedChipId() == R.id.chipLangAm ? "am" : "en";
    }

    private void checkCurrencyChip(String currency) {
        chipGroupCurrency.check("USD".equalsIgnoreCase(currency) ? R.id.chipCurrencyUsd : R.id.chipCurrencyEtb);
    }

    private String getSelectedCurrency() {
        return chipGroupCurrency.getCheckedChipId() == R.id.chipCurrencyUsd ? "USD" : "ETB";
    }

    private void checkDateFormatChip(String fmt) {
        chipGroupDateFormat.check("dd/MM/yyyy".equals(fmt) ? R.id.chipDateDmy : R.id.chipDateIso);
    }

    private String getSelectedDateFormat() {
        return chipGroupDateFormat.getCheckedChipId() == R.id.chipDateDmy ? "dd/MM/yyyy" : "yyyy-MM-dd";
    }

    @Override
    protected void onDestroy() {
        if (loadCall != null) {
            loadCall.cancel();
        }
        if (saveCall != null) {
            saveCall.cancel();
        }
        super.onDestroy();
    }
}
