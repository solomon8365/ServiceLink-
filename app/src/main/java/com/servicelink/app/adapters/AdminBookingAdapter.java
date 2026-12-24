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

import com.servicelink.app.R;
import com.servicelink.app.models.Booking;
import com.servicelink.app.utils.Constants;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Read-only RecyclerView adapter for Administrator system-wide booking monitoring.
 */
public class AdminBookingAdapter extends RecyclerView.Adapter<AdminBookingAdapter.ViewHolder> {

    public interface OnBookingClickListener {
        void onBookingClick(Booking booking);
    }

    private final List<Booking> bookings = new ArrayList<>();
    private final OnBookingClickListener listener;

    public AdminBookingAdapter(List<Booking> initialItems, OnBookingClickListener listener) {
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
                .inflate(R.layout.item_admin_booking, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Booking booking = bookings.get(position);
        Context context = holder.itemView.getContext();

        holder.tvBookingId.setText(booking.getDisplayBookingId());
        holder.tvService.setText(booking.getServiceTitle());

        String customer = booking.getCustomerName().isEmpty() ? "-" : booking.getCustomerName();
        String provider = booking.getProviderName().isEmpty() ? "-" : booking.getProviderName();
        holder.tvParties.setText(context.getString(R.string.admin_booking_parties_format, customer, provider));
        holder.tvDate.setText(booking.getBookingDate() + " • " + booking.getPreferredTime());
        holder.tvPrice.setText(com.servicelink.app.utils.CurrencyFormatter.format(booking.getPrice(), booking.getCurrency()));

        holder.tvStatus.setText(booking.getStatus());
        applyStatusStyle(context, holder.tvStatus, booking.getStatus());

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onBookingClick(booking);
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
        final TextView tvBookingId;
        final TextView tvStatus;
        final TextView tvService;
        final TextView tvParties;
        final TextView tvDate;
        final TextView tvPrice;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvBookingId = itemView.findViewById(R.id.tvAdminBookingId);
            tvStatus = itemView.findViewById(R.id.tvAdminBookingStatus);
            tvService = itemView.findViewById(R.id.tvAdminBookingService);
            tvParties = itemView.findViewById(R.id.tvAdminBookingParties);
            tvDate = itemView.findViewById(R.id.tvAdminBookingDate);
            tvPrice = itemView.findViewById(R.id.tvAdminBookingPrice);
        }
    }
}
