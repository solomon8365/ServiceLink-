package com.servicelink.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.servicelink.app.R;
import com.servicelink.app.models.ServicePackage;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reusable adapter for Customer, Provider, and Admin Service Package lists.
 */
public class PackageAdapter extends RecyclerView.Adapter<PackageAdapter.ViewHolder> {

    public enum Mode {
        CUSTOMER,
        PROVIDER,
        ADMIN
    }

    public interface Listener {
        void onPackageClick(ServicePackage pkg);

        default void onPrimaryAction(ServicePackage pkg) {
        }

        default void onSecondaryAction(ServicePackage pkg) {
        }
    }

    private final List<ServicePackage> items = new ArrayList<>();
    private final Mode mode;
    private final Listener listener;

    public PackageAdapter(Mode mode, Listener listener) {
        this.mode = mode;
        this.listener = listener;
    }

    public void submitList(List<ServicePackage> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_service_package, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ServicePackage pkg = items.get(position);
        holder.tvTitle.setText(pkg.getTitle());

        StringBuilder servicesLine = new StringBuilder();
        for (int i = 0; i < pkg.getServices().size(); i++) {
            if (i > 0) servicesLine.append(" • ");
            servicesLine.append(pkg.getServices().get(i).getTitle());
        }
        holder.tvServicesSummary.setText(servicesLine.length() > 0 ? servicesLine.toString() : pkg.getDescription());

        String priceText = String.format(Locale.US, "%.2f", pkg.getPackagePrice());
        if (pkg.getDiscountPercent() > 0) {
            priceText += String.format(Locale.US, " (%.0f%% off)", pkg.getDiscountPercent());
        }
        holder.tvPrice.setText(priceText);
        holder.tvDuration.setText(String.format(Locale.US, "%d min", pkg.getDurationMinutes()));

        if (mode == Mode.CUSTOMER) {
            String providerLine = pkg.getProviderName();
            if (pkg.isProviderVerified()) {
                providerLine += " • Verified";
            }
            if (!pkg.getProviderLocation().isEmpty()) {
                providerLine += " • " + pkg.getProviderLocation();
            }
            holder.tvProvider.setText(providerLine);
            holder.tvBadge.setText(String.format(Locale.US, "%d Services", pkg.getServices().size()));
            holder.layoutActions.setVisibility(View.GONE);
        } else if (mode == Mode.PROVIDER) {
            holder.tvProvider.setText(String.format(Locale.US, "Moderation: %s", pkg.getModerationStatus()));
            holder.tvBadge.setText(pkg.isActive() ? "Active" : "Inactive");
            holder.layoutActions.setVisibility(View.VISIBLE);
            holder.btnSecondary.setText(pkg.isActive() ? "Pause" : "Activate");
            holder.btnPrimary.setText(R.string.action_edit);
            holder.btnSecondary.setOnClickListener(v -> listener.onSecondaryAction(pkg));
            holder.btnPrimary.setOnClickListener(v -> listener.onPrimaryAction(pkg));
        } else {
            holder.tvProvider.setText(pkg.getProviderName());
            holder.tvBadge.setText(pkg.getModerationStatus().toUpperCase(Locale.US));
            holder.layoutActions.setVisibility(View.VISIBLE);
            holder.btnSecondary.setText(R.string.packages_moderate_flag);
            holder.btnPrimary.setText(R.string.packages_moderate_remove);
            holder.btnSecondary.setOnClickListener(v -> listener.onSecondaryAction(pkg));
            holder.btnPrimary.setOnClickListener(v -> listener.onPrimaryAction(pkg));
        }

        holder.itemView.setOnClickListener(v -> listener.onPackageClick(pkg));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvTitle;
        final TextView tvBadge;
        final TextView tvProvider;
        final TextView tvServicesSummary;
        final TextView tvPrice;
        final TextView tvDuration;
        final LinearLayout layoutActions;
        final MaterialButton btnSecondary;
        final MaterialButton btnPrimary;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tvPackageTitle);
            tvBadge = itemView.findViewById(R.id.tvPackageBadge);
            tvProvider = itemView.findViewById(R.id.tvPackageProvider);
            tvServicesSummary = itemView.findViewById(R.id.tvPackageServicesSummary);
            tvPrice = itemView.findViewById(R.id.tvPackagePrice);
            tvDuration = itemView.findViewById(R.id.tvPackageDuration);
            layoutActions = itemView.findViewById(R.id.layoutPackageActions);
            btnSecondary = itemView.findViewById(R.id.btnPackageSecondaryAction);
            btnPrimary = itemView.findViewById(R.id.btnPackagePrimaryAction);
        }
    }
}
