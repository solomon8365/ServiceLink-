package com.servicelink.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.servicelink.app.R;
import com.servicelink.app.models.ServicePackage;
import com.servicelink.app.repositories.PackageRepository;
import com.servicelink.app.utils.Constants;
import com.servicelink.app.utils.NavigationHelper;

import java.util.Locale;

/**
 * Customer detail view for a Service Package, showing included services and Book Package action.
 */
public class PackageDetailsActivity extends AppCompatActivity {

    private PackageRepository packageRepository;
    private LinearProgressIndicator progressBar;
    private TextView tvTitle;
    private TextView tvProvider;
    private TextView tvPrice;
    private TextView tvDuration;
    private TextView tvDescription;
    private LinearLayout containerItems;
    private MaterialButton btnBook;
    private ServicePackage currentPackage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NavigationHelper.requireAuthenticatedRole(this, Constants.ROLE_CUSTOMER) == null) {
            return;
        }
        setContentView(R.layout.activity_package_details);
        NavigationHelper.enableEdgeToEdge(this, R.id.main);

        packageRepository = new PackageRepository(this);
        ImageButton btnBack = findViewById(R.id.btnBackPackageDetails);
        progressBar = findViewById(R.id.progressPackageDetails);
        tvTitle = findViewById(R.id.tvPackageDetailTitle);
        tvProvider = findViewById(R.id.tvPackageDetailProvider);
        tvPrice = findViewById(R.id.tvPackageDetailPrice);
        tvDuration = findViewById(R.id.tvPackageDetailDuration);
        tvDescription = findViewById(R.id.tvPackageDetailDescription);
        containerItems = findViewById(R.id.containerPackageDetailItems);
        btnBook = findViewById(R.id.btnBookPackage);

        btnBack.setOnClickListener(v -> finish());
        btnBook.setOnClickListener(v -> {
            if (currentPackage == null) return;
            Intent intent = new Intent(this, BookingActivity.class);
            intent.putExtra(Constants.EXTRA_PACKAGE_ID, currentPackage.getId());
            intent.putExtra(Constants.EXTRA_PACKAGE, currentPackage);
            startActivity(intent);
        });

        currentPackage = (ServicePackage) getIntent().getSerializableExtra(Constants.EXTRA_PACKAGE);
        String packageId = getIntent().getStringExtra(Constants.EXTRA_PACKAGE_ID);
        if (currentPackage != null) {
            bindPackage(currentPackage);
            packageId = currentPackage.getId();
        }
        if (packageId != null && !packageId.isEmpty()) {
            loadPackageDetails(packageId);
        }
    }

    private void loadPackageDetails(String packageId) {
        progressBar.setVisibility(View.VISIBLE);
        packageRepository.getPackageDetails(packageId, new PackageRepository.PackageDetailCallback() {
            @Override
            public void onSuccess(ServicePackage servicePackage, String message) {
                progressBar.setVisibility(View.GONE);
                currentPackage = servicePackage;
                bindPackage(servicePackage);
            }

            @Override
            public void onError(String message, int statusCode) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(PackageDetailsActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void bindPackage(ServicePackage pkg) {
        tvTitle.setText(pkg.getTitle());
        String providerLine = pkg.getProviderName();
        if (pkg.isProviderVerified()) providerLine += " • Verified";
        if (!pkg.getProviderLocation().isEmpty()) providerLine += " • " + pkg.getProviderLocation();
        tvProvider.setText(providerLine);

        String priceLine = com.servicelink.app.utils.CurrencyFormatter.format(pkg.getPackagePrice(), pkg.getCurrency());
        if (pkg.getDiscountPercent() > 0) {
            priceLine += String.format(
                    Locale.US,
                    " (Save %s / %.0f%% off)",
                    com.servicelink.app.utils.CurrencyFormatter.format(pkg.getSavingsAmount(), pkg.getCurrency()),
                    pkg.getDiscountPercent()
            );
        }
        tvPrice.setText(priceLine);
        tvDuration.setText(String.format(Locale.US, "Estimated Duration: %d min", pkg.getDurationMinutes()));
        tvDescription.setText(pkg.getDescription());

        containerItems.removeAllViews();
        for (ServicePackage.PackageItem item : pkg.getServices()) {
            TextView tv = new TextView(this);
            String qtyPrefix = item.getQuantity() > 1 ? item.getQuantity() + "× " : "";
            tv.setText(String.format(
                    Locale.US,
                    "• %s%s (%s) — %s",
                    qtyPrefix,
                    item.getTitle(),
                    item.getCategoryName(),
                    com.servicelink.app.utils.CurrencyFormatter.format(item.getPrice(), item.getCurrency())
            ));
            tv.setTextColor(getColor(R.color.text_primary));
            tv.setTextSize(14f);
            tv.setPadding(0, 6, 0, 6);
            containerItems.addView(tv);
        }
    }
}
