package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Provider working schedule, unavailable dates, and global booking acceptance state.
 */
public class Availability implements Serializable {

    @SerializedName("is_accepting_bookings")
    private boolean acceptingBookings;

    @SerializedName("availability_summary")
    private String availabilitySummary;

    @SerializedName("slot_duration_minutes")
    private int slotDurationMinutes = 120;

    @SerializedName("weekly_schedule")
    private List<DaySchedule> weeklySchedule;

    @SerializedName("unavailable_dates")
    private List<String> unavailableDates;

    @SerializedName("active_booking_dates")
    private List<String> activeBookingDates;

    public Availability() {
    }

    public Availability(
            boolean acceptingBookings,
            List<DaySchedule> weeklySchedule,
            List<String> unavailableDates
    ) {
        this.acceptingBookings = acceptingBookings;
        this.weeklySchedule = weeklySchedule;
        this.unavailableDates = unavailableDates;
    }

    public boolean isAcceptingBookings() {
        return acceptingBookings;
    }

    public void setAcceptingBookings(boolean acceptingBookings) {
        this.acceptingBookings = acceptingBookings;
    }

    public String getAvailabilitySummary() {
        return availabilitySummary != null ? availabilitySummary : "";
    }

    public int getSlotDurationMinutes() {
        return slotDurationMinutes > 0 ? slotDurationMinutes : 120;
    }

    public void setSlotDurationMinutes(int slotDurationMinutes) {
        this.slotDurationMinutes = slotDurationMinutes;
    }

    public List<String> getActiveBookingDates() {
        return activeBookingDates != null ? activeBookingDates : Collections.emptyList();
    }

    public List<DaySchedule> getWeeklySchedule() {
        return weeklySchedule != null ? weeklySchedule : Collections.emptyList();
    }

    public void setWeeklySchedule(List<DaySchedule> weeklySchedule) {
        this.weeklySchedule = weeklySchedule;
    }

    public List<String> getUnavailableDates() {
        return unavailableDates != null ? unavailableDates : Collections.emptyList();
    }

    public void setUnavailableDates(List<String> unavailableDates) {
        this.unavailableDates = unavailableDates;
    }

    /**
     * Creates an unconfigured 7-day template (all days unavailable by default so
     * availability is never assumed when backend returns no schedule rows).
     */
    public static List<DaySchedule> createDefaultUnconfiguredWeek() {
        String[] labels = new String[]{
                "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"
        };
        List<DaySchedule> week = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) {
            week.add(new DaySchedule(i + 1, labels[i], false, "09:00", "17:00"));
        }
        return week;
    }

    public boolean hasConfiguredAvailableDay() {
        for (DaySchedule day : getWeeklySchedule()) {
            if (day != null && day.isAvailable()) {
                return true;
            }
        }
        return false;
    }

    public static class DaySchedule implements Serializable {

        @SerializedName("day_of_week")
        private int dayOfWeek;

        @SerializedName("day_label")
        private String dayLabel;

        @SerializedName("is_available")
        private boolean available;

        @SerializedName("start_time")
        private String startTime;

        @SerializedName("end_time")
        private String endTime;

        public DaySchedule() {
        }

        public DaySchedule(int dayOfWeek, String dayLabel, boolean available, String startTime, String endTime) {
            this.dayOfWeek = dayOfWeek;
            this.dayLabel = dayLabel;
            this.available = available;
            this.startTime = startTime;
            this.endTime = endTime;
        }

        public int getDayOfWeek() {
            return dayOfWeek;
        }

        public String getDayLabel() {
            return dayLabel != null ? dayLabel : "";
        }

        public boolean isAvailable() {
            return available;
        }

        public void setAvailable(boolean available) {
            this.available = available;
        }

        public String getStartTime() {
            return startTime != null ? startTime : "";
        }

        public void setStartTime(String startTime) {
            this.startTime = startTime;
        }

        public String getEndTime() {
            return endTime != null ? endTime : "";
        }

        public void setEndTime(String endTime) {
            this.endTime = endTime;
        }
    }
}
