package com.servicelink.app.utils;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.servicelink.app.R;
import com.servicelink.app.activities.AdminComplaintsActivity;
import com.servicelink.app.activities.AdminDashboardActivity;
import com.servicelink.app.activities.AdminProfileActivity;
import com.servicelink.app.activities.AdminProvidersActivity;
import com.servicelink.app.activities.AdminUsersActivity;
import com.servicelink.app.activities.BookingHistoryActivity;
import com.servicelink.app.activities.CustomerDashboardActivity;
import com.servicelink.app.activities.ServiceListActivity;
import com.servicelink.app.activities.LoginActivity;
import com.servicelink.app.activities.ManageServicesActivity;
import com.servicelink.app.activities.NotificationsActivity;
import com.servicelink.app.activities.ProfileActivity;
import com.servicelink.app.activities.ProviderBookingsActivity;
import com.servicelink.app.activities.ProviderDashboardActivity;
import com.servicelink.app.activities.ProviderMapActivity;
import com.servicelink.app.activities.ProviderProfileActivity;
import com.servicelink.app.models.User;
import com.servicelink.app.network.ApiClient;

/**
 * Centralized navigation, edge-to-edge layout, session expiration, and role-based access guards.
 */
public final class NavigationHelper {

    private NavigationHelper() {
    }

    public static void enableEdgeToEdge(AppCompatActivity activity, int rootViewId) {
        WindowCompat.enableEdgeToEdge(activity.getWindow());
        View root = activity.findViewById(rootViewId);
        if (root != null) {
            ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
                return insets;
            });
        }
    }

    /**
     * Enables edge-to-edge while keeping bottom-anchored composers above both navigation bars and the soft keyboard (IME).
     */
    public static void enableEdgeToEdgeWithIme(AppCompatActivity activity, int rootViewId) {
        WindowCompat.enableEdgeToEdge(activity.getWindow());
        View root = activity.findViewById(rootViewId);
        if (root != null) {
            ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
                int bottom = Math.max(systemBars.bottom, ime.bottom);
                v.setPadding(systemBars.left, systemBars.top, systemBars.right, bottom);
                return insets;
            });
        }
    }

    /**
     * Enforces authenticated session + role authorization before allowing a protected Activity to run.
     * Returns the authenticated User if authorized, or null after redirecting safely.
     */
    public static User requireAuthenticatedRole(Activity activity, String... allowedRoles) {
        SessionManager sessionManager = new SessionManager(activity);
        if (!sessionManager.isLoggedIn()) {
            sessionManager.clearSession();
            redirectToLoginWithNotice(activity, activity.getString(R.string.error_session_expired));
            return null;
        }

        User user = sessionManager.getCurrentUser();
        if (user == null) {
            sessionManager.clearSession();
            redirectToLoginWithNotice(activity, activity.getString(R.string.error_session_expired));
            return null;
        }

        registerSessionExpirationHandler(activity);

        if (allowedRoles == null || allowedRoles.length == 0) {
            return user;
        }

        String currentRole = Constants.normalizeRole(user.getRole());
        for (String allowed : allowedRoles) {
            if (currentRole.equals(Constants.normalizeRole(allowed))) {
                return user;
            }
        }

        Toast.makeText(activity, R.string.error_access_denied, Toast.LENGTH_LONG).show();
        openDashboardForRole(activity, currentRole, true);
        return null;
    }

    public static void registerSessionExpirationHandler(Activity activity) {
        ApiClient.getInstance(activity).getAuthInterceptor().setSessionExpiredListener(() -> {
            if (!activity.isFinishing() && !activity.isDestroyed()) {
                redirectToLoginWithNotice(activity, activity.getString(R.string.error_session_expired));
            }
        });
    }

    public static void redirectToLoginWithNotice(Activity activity, String notice) {
        Intent intent = new Intent(activity, LoginActivity.class);
        if (notice != null && !notice.isEmpty()) {
            intent.putExtra(Constants.EXTRA_AUTH_NOTICE, notice);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(intent);
        activity.finish();
    }

    public static void openDashboardForRole(Activity activity, String role, boolean clearBackStack) {
        String normalizedRole = Constants.normalizeRole(role);
        Intent intent;
        if (Constants.ROLE_PROVIDER.equals(normalizedRole)) {
            intent = new Intent(activity, ProviderDashboardActivity.class);
        } else if (Constants.ROLE_ADMIN.equals(normalizedRole)) {
            intent = new Intent(activity, AdminDashboardActivity.class);
        } else if (Constants.ROLE_CUSTOMER.equals(normalizedRole)) {
            intent = new Intent(activity, CustomerDashboardActivity.class);
        } else {
            redirectToLoginWithNotice(activity, activity.getString(R.string.error_unsupported_role));
            return;
        }
        if (clearBackStack) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        } else {
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        }
        activity.startActivity(intent);
        if (clearBackStack) {
            activity.finish();
        }
    }

    public static void logoutToLogin(Activity activity) {
        new SessionManager(activity).clearSession();
        Intent intent = new Intent(activity, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(intent);
        activity.finish();
    }

    public static void setupBottomNavigation(
            Activity activity,
            BottomNavigationView bottomNav,
            String role,
            int selectedItemId
    ) {
        if (bottomNav == null) {
            return;
        }
        String normalizedRole = Constants.normalizeRole(role);
        bottomNav.getMenu().clear();
        if (Constants.ROLE_PROVIDER.equals(normalizedRole)) {
            bottomNav.inflateMenu(R.menu.menu_bottom_provider);
        } else if (Constants.ROLE_ADMIN.equals(normalizedRole)) {
            bottomNav.inflateMenu(R.menu.menu_bottom_admin);
        } else {
            bottomNav.inflateMenu(R.menu.menu_bottom_customer);
        }

        if (selectedItemId != 0 && bottomNav.getMenu().findItem(selectedItemId) != null) {
            bottomNav.setSelectedItemId(selectedItemId);
        }
        bottomNav.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == selectedItemId) {
                return true;
            }
            Intent target = resolveTargetIntent(activity, normalizedRole, itemId);
            if (target == null) {
                return false;
            }
            target.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivity(target);
            if (!(activity instanceof CustomerDashboardActivity
                    || activity instanceof ProviderDashboardActivity
                    || activity instanceof AdminDashboardActivity)) {
                activity.finish();
            }
            return true;
        });
    }

    private static Intent resolveTargetIntent(Activity activity, String role, int itemId) {
        if (Constants.ROLE_PROVIDER.equals(role)) {
            if (itemId == R.id.nav_provider_dashboard) {
                return new Intent(activity, ProviderDashboardActivity.class);
            } else if (itemId == R.id.nav_provider_services) {
                return new Intent(activity, ManageServicesActivity.class);
            } else if (itemId == R.id.nav_provider_bookings) {
                return new Intent(activity, ProviderBookingsActivity.class);
            } else if (itemId == R.id.nav_provider_notifications) {
                return new Intent(activity, NotificationsActivity.class);
            } else if (itemId == R.id.nav_provider_profile) {
                Intent intent = new Intent(activity, ProviderProfileActivity.class);
                intent.putExtra(Constants.EXTRA_PROVIDER_SELF_MODE, true);
                return intent;
            }
        } else if (Constants.ROLE_ADMIN.equals(role)) {
            if (itemId == R.id.nav_admin_dashboard) {
                return new Intent(activity, AdminDashboardActivity.class);
            } else if (itemId == R.id.nav_admin_users) {
                return new Intent(activity, AdminUsersActivity.class);
            } else if (itemId == R.id.nav_admin_providers) {
                return new Intent(activity, AdminProvidersActivity.class);
            } else if (itemId == R.id.nav_admin_complaints) {
                return new Intent(activity, AdminComplaintsActivity.class);
            } else if (itemId == R.id.nav_admin_profile) {
                return new Intent(activity, AdminProfileActivity.class);
            }
        } else {
            if (itemId == R.id.nav_customer_home) {
                return new Intent(activity, CustomerDashboardActivity.class);
            } else if (itemId == R.id.nav_customer_map) {
                Intent mapIntent = new Intent(activity, ProviderMapActivity.class);
                mapIntent.putExtra(Constants.EXTRA_MAP_MODE, Constants.MAP_MODE_CUSTOMER_NEARBY);
                return mapIntent;
            } else if (itemId == R.id.nav_customer_bookings) {
                Intent intent = new Intent(activity, BookingHistoryActivity.class);
                intent.putExtra(Constants.EXTRA_BOOKING_MODE, Constants.MODE_CUSTOMER_BOOKINGS);
                return intent;
            } else if (itemId == R.id.nav_customer_notifications) {
                return new Intent(activity, NotificationsActivity.class);
            } else if (itemId == R.id.nav_customer_profile) {
                return new Intent(activity, ProfileActivity.class);
            }
        }
        return null;
    }
}
