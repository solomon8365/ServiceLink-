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
import com.servicelink.app.models.Complaint;
import com.servicelink.app.utils.Constants;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter for Administrator complaints list.
 */
public class AdminComplaintAdapter extends RecyclerView.Adapter<AdminComplaintAdapter.ViewHolder> {

    public interface OnComplaintClickListener {
        void onComplaintClick(Complaint complaint);
    }

    private final List<Complaint> complaints = new ArrayList<>();
    private final OnComplaintClickListener listener;

    public AdminComplaintAdapter(List<Complaint> initialItems, OnComplaintClickListener listener) {
        if (initialItems != null) {
            complaints.addAll(initialItems);
        }
        this.listener = listener;
    }

    public void updateItems(List<Complaint> newItems) {
        complaints.clear();
        if (newItems != null) {
            complaints.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    public void appendItems(List<Complaint> moreItems) {
        if (moreItems == null || moreItems.isEmpty()) {
            return;
        }
        int start = complaints.size();
        complaints.addAll(moreItems);
        notifyItemRangeInserted(start, moreItems.size());
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_admin_complaint, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Complaint complaint = complaints.get(position);
        Context context = holder.itemView.getContext();

        holder.tvCode.setText(complaint.getComplaintCode());
        String subject = !complaint.getSubject().isEmpty()
                ? complaint.getSubject()
                : complaint.getDescription();
        holder.tvSubject.setText(subject);

        String customer = complaint.getCustomerName().isEmpty() ? "-" : complaint.getCustomerName();
        String provider = complaint.getProviderName().isEmpty() ? "-" : complaint.getProviderName();
        holder.tvParties.setText(context.getString(R.string.admin_complaint_parties_format, customer, provider));

        String date = complaint.getCreatedAt();
        if (date.length() >= 10) {
            date = date.substring(0, 10);
        }
        String booking = complaint.getBookingId().isEmpty() ? "-" : complaint.getBookingId();
        holder.tvDate.setText(context.getString(R.string.admin_complaint_booking_format, booking) + (date.isEmpty() ? "" : (" • " + date)));

        String status = complaint.getStatus();
        holder.tvStatus.setText(status);
        applyStatusStyle(context, holder.tvStatus, status);

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onComplaintClick(complaint);
            }
        });
    }

    private void applyStatusStyle(Context context, TextView badge, String status) {
        int bgColor;
        int textColor;
        if (Constants.COMPLAINT_RESOLVED.equalsIgnoreCase(status)) {
            bgColor = R.color.status_completed_bg;
            textColor = R.color.status_completed_text;
        } else if (Constants.COMPLAINT_REJECTED.equalsIgnoreCase(status)) {
            bgColor = R.color.status_rejected_bg;
            textColor = R.color.status_rejected_text;
        } else if (Constants.COMPLAINT_UNDER_REVIEW.equalsIgnoreCase(status)) {
            bgColor = R.color.status_in_progress_bg;
            textColor = R.color.status_in_progress_text;
        } else {
            bgColor = R.color.status_pending_bg;
            textColor = R.color.status_pending_text;
        }
        ViewCompat.setBackgroundTintList(badge, ColorStateList.valueOf(ContextCompat.getColor(context, bgColor)));
        badge.setTextColor(ContextCompat.getColor(context, textColor));
    }

    @Override
    public int getItemCount() {
        return complaints.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvCode;
        final TextView tvStatus;
        final TextView tvSubject;
        final TextView tvParties;
        final TextView tvDate;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvCode = itemView.findViewById(R.id.tvAdminComplaintCode);
            tvStatus = itemView.findViewById(R.id.tvAdminComplaintStatus);
            tvSubject = itemView.findViewById(R.id.tvAdminComplaintSubject);
            tvParties = itemView.findViewById(R.id.tvAdminComplaintParties);
            tvDate = itemView.findViewById(R.id.tvAdminComplaintDate);
        }
    }
}
