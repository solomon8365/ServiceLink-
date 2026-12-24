package com.servicelink.app.adapters;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.servicelink.app.R;
import com.servicelink.app.models.Booking;
import com.servicelink.app.utils.Constants;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter for incoming provider booking requests with customer details,
 * location, notes, status badge, and Pending Accept/Reject actions.
 */
public class ProviderBookingAdapter extends RecyclerView.Adapter<ProviderBookingAdapter.ViewHolder> {

    public interface OnProviderBookingListener {
        void onViewDetails(Booking booking);

        void onAcceptBooking(Booking booking);

        void onRejectBooking(Booking booking);
    }

    private final List<Booking> bookings = new ArrayList<>();
    private final OnProviderBookingListener listener;

    public ProviderBookingAdapter(List<Booking> initialItems, OnProviderBookingListener listener) {
        if (initialItems != null) {
            bookings.addAll(initialItems);
        }
        this.listener = listener;
    }

    public void updateItems(List<Booking> newItems) {
        bookings.clear();
        if (newItems != null) {
            bookings.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    public void appendItems(List<Booking> moreItems) {
        if (moreItems == null || moreItems.isEmpty()) {
            return;
        }
        int start = bookings.size();
        bookings.addAll(moreItems);
        notifyItemRangeInserted(start, moreItems.size());
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_provider_booking, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Booking booking = bookings.get(position);
        Context context = holder.itemView.getContext();

        holder.tvService.setText(booking.getServiceTitle());
        String customerName = booking.getCustomerName().isEmpty() ? "-" : booking.getCustomerName();
        holder.tvCustomer.setText(context.getString(R.string.customer_contact_note, customerName));
        holder.tvDateTime.setText(booking.getBookingDate() + " • " + booking.getPreferredTime());
        holder.tvPrice.setText(com.servicelink.app.utils.CurrencyFormatter.format(booking.getPrice(), booking.getCurrency()));
        holder.tvLocation.setText(booking.getLocation().isEmpty() ? "-" : booking.getLocation());

        if (booking.getNotes().isEmpty()) {
            holder.tvNotes.setVisibility(View.GONE);
        } else {
            holder.tvNotes.setVisibility(View.VISIBLE);
            holder.tvNotes.setText(booking.getNotes());
        }

        holder.tvStatus.setText(booking.getStatus());
        applyStatusStyle(context, holder.tvStatus, booking.getStatus());

        boolean pending = booking.canProviderAcceptOrReject();
        holder.btnAccept.setVisibility(pending ? View.VISIBLE : View.GONE);
        holder.btnReject.setVisibility(pending ? View.VISIBLE : View.GONE);

        holder.btnViewDetails.setOnClickListener(v -> {
            if (listener != null) {
                listener.onViewDetails(booking);
            }
        });
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onViewDetails(booking);
            }
        });
        holder.btnAccept.setOnClickListener(v -> {
            if (listener != null) {
                listener.onAcceptBooking(booking);
            }
        });
        holder.btnReject.setOnClickListener(v -> {
            if (listener != null) {
                listener.onRejectBooking(booking);
            }
        });
    }

    private void applyStatusStyle(Context context, TextView badge, String status) {
        int bgColorRes;
        int textColorRes;

        if (Constants.STATUS_ACCEPTED.equalsIgnoreCase(status)) {
            bgColorRes = R.color.status_accepted_bg;
            textColorRes = R.color.status_accepted_text;
        } else if (Constants.STATUS_REJECTED.equalsIgnoreCase(status)) {
            bgColorRes = R.color.status_rejected_bg;
            textColorRes = R.color.status_rejected_text;
        } else if (Constants.STATUS_IN_PROGRESS.equalsIgnoreCase(status)) {
            bgColorRes = R.color.status_in_progress_bg;
            textColorRes = R.color.status_in_progress_text;
        } else if (Constants.STATUS_COMPLETED.equalsIgnoreCase(status)) {
            bgColorRes = R.color.status_completed_bg;
            textColorRes = R.color.status_completed_text;
        } else if (Constants.STATUS_CANCELLED.equalsIgnoreCase(status)) {
            bgColorRes = R.color.status_cancelled_bg;
            textColorRes = R.color.status_cancelled_text;
        } else {
            bgColorRes = R.color.status_pending_bg;
            textColorRes = R.color.status_pending_text;
        }

        ViewCompat.setBackgroundTintList(badge, ColorStateList.valueOf(ContextCompat.getColor(context, bgColorRes)));
        badge.setTextColor(ContextCompat.getColor(context, textColorRes));
    }

    @Override
    public int getItemCount() {
        return bookings.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvService;
        final TextView tvStatus;
        final TextView tvCustomer;
        final TextView tvDateTime;
        final TextView tvPrice;
        final TextView tvLocation;
        final TextView tvNotes;
        final MaterialButton btnReject;
        final MaterialButton btnAccept;
        final MaterialButton btnViewDetails;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvService = itemView.findViewById(R.id.tvProviderBookingService);
            tvStatus = itemView.findViewById(R.id.tvProviderBookingStatus);
            tvCustomer = itemView.findViewById(R.id.tvProviderBookingCustomer);
            tvDateTime = itemView.findViewById(R.id.tvProviderBookingDateTime);
            tvPrice = itemView.findViewById(R.id.tvProviderBookingPrice);
            tvLocation = itemView.findViewById(R.id.tvProviderBookingLocation);
            tvNotes = itemView.findViewById(R.id.tvProviderBookingNotes);
            btnReject = itemView.findViewById(R.id.btnProviderBookingReject);
            btnAccept = itemView.findViewById(R.id.btnProviderBookingAccept);
            btnViewDetails = itemView.findViewById(R.id.btnProviderBookingDetails);
        }
    }
}
