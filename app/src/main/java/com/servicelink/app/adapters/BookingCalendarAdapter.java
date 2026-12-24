package com.servicelink.app.adapters;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.servicelink.app.R;
import com.servicelink.app.models.CustomerApiResponses;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Interactive 7-column month calendar adapter showing availability states in Modern Forest styling.
 */
public class BookingCalendarAdapter extends RecyclerView.Adapter<BookingCalendarAdapter.DayViewHolder> {

    public interface OnDateClickListener {
        void onDateSelected(String isoDate);
    }

    public static class DayCell {
        public final int dayNumber; // 0 for leading empty cell
        public final String isoDate;
        public final String status; // available, fully_booked, blocked, off_day, past, unavailable
        public final int availableSlotsCount;

        public DayCell(int dayNumber, String isoDate, String status, int availableSlotsCount) {
            this.dayNumber = dayNumber;
            this.isoDate = isoDate;
            this.status = status;
            this.availableSlotsCount = availableSlotsCount;
        }
    }

    private final List<DayCell> cells = new ArrayList<>();
    private final OnDateClickListener listener;
    private String selectedDate = "";

    public BookingCalendarAdapter(OnDateClickListener listener) {
        this.listener = listener;
    }

    public void setSelectedDate(String isoDate) {
        this.selectedDate = isoDate != null ? isoDate : "";
        notifyDataSetChanged();
    }

    public void setMonthData(int year, int monthZeroBased, List<CustomerApiResponses.CalendarDay> apiDays) {
        cells.clear();
        Map<String, CustomerApiResponses.CalendarDay> map = new HashMap<>();
        if (apiDays != null) {
            for (CustomerApiResponses.CalendarDay d : apiDays) {
                if (d != null && !d.getDate().isEmpty()) {
                    map.put(d.getDate(), d);
                }
            }
        }

        Calendar cal = Calendar.getInstance(Locale.US);
        cal.set(Calendar.YEAR, year);
        cal.set(Calendar.MONTH, monthZeroBased);
        cal.set(Calendar.DAY_OF_MONTH, 1);

        int firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK); // Sun=1, Mon=2..Sat=7
        int leadingEmpty = (firstDayOfWeek == Calendar.SUNDAY) ? 6 : (firstDayOfWeek - Calendar.MONDAY);
        for (int i = 0; i < leadingEmpty; i++) {
            cells.add(new DayCell(0, "", "empty", 0));
        }

        int daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
        for (int day = 1; day <= daysInMonth; day++) {
            String iso = String.format(Locale.US, "%04d-%02d-%02d", year, monthZeroBased + 1, day);
            CustomerApiResponses.CalendarDay apiDay = map.get(iso);
            String status = apiDay != null ? apiDay.getStatus() : "available";
            int count = apiDay != null ? apiDay.getAvailableSlotsCount() : 0;
            cells.add(new DayCell(day, iso, status, count));
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public DayViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_calendar_day, parent, false);
        return new DayViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull DayViewHolder holder, int position) {
        DayCell cell = cells.get(position);
        Context ctx = holder.itemView.getContext();

        if (cell.dayNumber <= 0) {
            holder.tvDay.setText("");
            holder.tvDay.setBackground(null);
            holder.tvDay.setPaintFlags(holder.tvDay.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
            holder.dot.setVisibility(View.INVISIBLE);
            holder.itemView.setOnClickListener(null);
            holder.itemView.setClickable(false);
            return;
        }

        holder.tvDay.setText(String.valueOf(cell.dayNumber));
        boolean isSelected = cell.isoDate.equals(selectedDate);
        boolean isAvailable = "available".equals(cell.status);
        boolean isFullyBooked = "fully_booked".equals(cell.status);
        boolean isSelectable = isAvailable || isFullyBooked;

        int brandGreen = ContextCompat.getColor(ctx, R.color.brand_teal);
        int textPrimary = ContextCompat.getColor(ctx, R.color.text_primary);
        int textMuted = ContextCompat.getColor(ctx, R.color.text_secondary);
        int white = ContextCompat.getColor(ctx, R.color.white);
        int mintBg = ContextCompat.getColor(ctx, R.color.surface_subtle);

        if (isSelected) {
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(brandGreen);
            holder.tvDay.setBackground(bg);
            holder.tvDay.setTextColor(white);
            holder.tvDay.setAlpha(1f);
            holder.tvDay.setPaintFlags(holder.tvDay.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
        } else if (isAvailable) {
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(mintBg);
            holder.tvDay.setBackground(bg);
            holder.tvDay.setTextColor(textPrimary);
            holder.tvDay.setAlpha(1f);
            holder.tvDay.setPaintFlags(holder.tvDay.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
        } else if (isFullyBooked) {
            holder.tvDay.setBackground(null);
            holder.tvDay.setTextColor(textMuted);
            holder.tvDay.setAlpha(0.75f);
            holder.tvDay.setPaintFlags(holder.tvDay.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        } else {
            holder.tvDay.setBackground(null);
            holder.tvDay.setTextColor(textMuted);
            holder.tvDay.setAlpha(0.38f);
            holder.tvDay.setPaintFlags(holder.tvDay.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
        }

        if (isAvailable && !isSelected) {
            GradientDrawable dotBg = new GradientDrawable();
            dotBg.setShape(GradientDrawable.OVAL);
            dotBg.setColor(brandGreen);
            holder.dot.setBackground(dotBg);
            holder.dot.setVisibility(View.VISIBLE);
        } else {
            holder.dot.setVisibility(View.INVISIBLE);
        }

        holder.itemView.setClickable(isSelectable);
        holder.itemView.setOnClickListener(isSelectable ? v -> {
            if (listener != null) {
                listener.onDateSelected(cell.isoDate);
            }
        } : null);
    }

    @Override
    public int getItemCount() {
        return cells.size();
    }

    static class DayViewHolder extends RecyclerView.ViewHolder {
        final TextView tvDay;
        final View dot;

        DayViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDay = itemView.findViewById(R.id.tvCalendarDayNumber);
            dot = itemView.findViewById(R.id.viewCalendarDot);
        }
    }
}
