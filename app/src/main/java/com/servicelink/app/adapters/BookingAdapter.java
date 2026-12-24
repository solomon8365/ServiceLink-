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
 * RecyclerView adapter for booking cards with distinct status styling and role actions.
 */
public class BookingAdapter extends RecyclerView.Adapter<BookingAdapter.BookingViewHolder> {

    public interface OnBookingActionListener {
        void onViewDetails(Booking booking);

        void onAcceptBooking(Booking booking);

        void onRejectBooking(Booking booking);
    }

    private final List<Booking> bookings = new ArrayList<>();
    private final boolean providerMode;
    private final OnBookingActionListener listener;

    public BookingAdapter(List<Booking> initialItems, boolean providerMode, OnBookingActionListener listener) {
        if (initialItems != null) {
            bookings.addAll(initialItems);
        }
        this.providerMode = providerMode;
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
    public BookingViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_booking, parent, false);
        return new BookingViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull BookingViewHolder holder, int position) {
        Booking booking = bookings.get(position);
        Context context = holder.itemView.getContext();

        holder.tvServiceName.setText(booking.getServiceTitle());
        holder.tvProvider.setText(
                providerMode
                        ? "Customer: " + booking.getCustomerName()
                        : "Provider: " + booking.getProviderName()
        );
        holder.tvDate.setText(booking.getBookingDate() + " • " + booking.getPreferredTime());
        holder.tvPrice.setText(com.servicelink.app.utils.CurrencyFormatter.format(booking.getPrice(), booking.getCurrency()));
        holder.tvStatus.setText(booking.getStatus());

        applyStatusStyle(context, holder.tvStatus, booking.getStatus());

        boolean showProviderActions = providerMode && Constants.STATUS_PENDING.equals(booking.getStatus());
        holder.btnAccept.setVisibility(showProviderActions ? View.VISIBLE : View.GONE);
        holder.btnReject.setVisibility(showProviderActions ? View.VISIBLE : View.GONE);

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

    static class BookingViewHolder extends RecyclerView.ViewHolder {
        final TextView tvServiceName;
        final TextView tvStatus;
        final TextView tvProvider;
        final TextView tvDate;
        final TextView tvPrice;
        final MaterialButton btnReject;
        final MaterialButton btnAccept;
        final MaterialButton btnViewDetails;

        BookingViewHolder(@NonNull View itemView) {
            super(itemView);
            tvServiceName = itemView.findViewById(R.id.tvBookingServiceName);
            tvStatus = itemView.findViewById(R.id.tvBookingStatus);
            tvProvider = itemView.findViewById(R.id.tvBookingProvider);
            tvDate = itemView.findViewById(R.id.tvBookingDate);
            tvPrice = itemView.findViewById(R.id.tvBookingPrice);
            btnReject = itemView.findViewById(R.id.btnBookingReject);
            btnAccept = itemView.findViewById(R.id.btnBookingAccept);
            btnViewDetails = itemView.findViewById(R.id.btnViewBookingDetails);
        }
    }
}
