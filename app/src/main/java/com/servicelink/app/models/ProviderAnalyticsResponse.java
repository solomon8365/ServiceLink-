package com.servicelink.app.models;

import com.google.gson.annotations.SerializedName;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Response DTO for GET /api/provider/analytics.
 */
public class ProviderAnalyticsResponse {

    @SerializedName("success")
    private boolean success;

    @SerializedName("analytics")
    private AnalyticsData analytics;

    public boolean isSuccess() {
        return success;
    }

    public AnalyticsData getAnalytics() {
        return analytics;
    }

    public static class AnalyticsData {
        @SerializedName("period")
        private PeriodInfo period;

        @SerializedName("summary")
        private Summary summary;

        @SerializedName("comparison")
        private Comparison comparison;

        @SerializedName("trends")
        private List<TrendPoint> trends;

        @SerializedName("service_performance")
        private List<ServicePerformance> servicePerformance;

        @SerializedName("satisfaction")
        private Satisfaction satisfaction;

        @SerializedName("insights")
        private List<InsightItem> insights;

        public PeriodInfo getPeriod() {
            return period;
        }

        public Summary getSummary() {
            return summary != null ? summary : new Summary();
        }

        public Comparison getComparison() {
            return comparison;
        }

        public List<TrendPoint> getTrends() {
            return trends != null ? trends : Collections.emptyList();
        }

        public List<ServicePerformance> getServicePerformance() {
            return servicePerformance != null ? servicePerformance : Collections.emptyList();
        }

        public Satisfaction getSatisfaction() {
            return satisfaction != null ? satisfaction : new Satisfaction();
        }

        public List<InsightItem> getInsights() {
            return insights != null ? insights : Collections.emptyList();
        }
    }

    public static class PeriodInfo {
        @SerializedName("type")
        private String type;

        @SerializedName("start_date")
        private String startDate;

        @SerializedName("end_date")
        private String endDate;

        public String getType() {
            return type != null ? type : "month";
        }

        public String getStartDate() {
            return startDate != null ? startDate : "";
        }

        public String getEndDate() {
            return endDate != null ? endDate : "";
        }
    }

    public static class Summary {
        @SerializedName("total_bookings")
        private int totalBookings;

        @SerializedName("completed_bookings")
        private int completedBookings;

        @SerializedName("pending_bookings")
        private int pendingBookings;

        @SerializedName("cancelled_bookings")
        private int cancelledBookings;

        @SerializedName("rejected_bookings")
        private int rejectedBookings;

        @SerializedName("completion_rate")
        private double completionRate;

        @SerializedName("cancellation_rate")
        private double cancellationRate;

        @SerializedName("acceptance_rate")
        private double acceptanceRate;

        @SerializedName("rejection_rate")
        private double rejectionRate;

        @SerializedName("avg_response_minutes")
        private Double avgResponseMinutes;

        @SerializedName("response_sample_size")
        private int responseSampleSize;

        public int getTotalBookings() {
            return totalBookings;
        }

        public int getCompletedBookings() {
            return completedBookings;
        }

        public int getPendingBookings() {
            return pendingBookings;
        }

        public int getCancelledBookings() {
            return cancelledBookings;
        }

        public int getRejectedBookings() {
            return rejectedBookings;
        }

        public double getCompletionRate() {
            return completionRate;
        }

        public double getCancellationRate() {
            return cancellationRate;
        }

        public double getAcceptanceRate() {
            return acceptanceRate;
        }

        public double getRejectionRate() {
            return rejectionRate;
        }

        public Double getAvgResponseMinutes() {
            return avgResponseMinutes;
        }

        public int getResponseSampleSize() {
            return responseSampleSize;
        }
    }

    public static class Comparison {
        @SerializedName("bookings_delta_pct")
        private Double bookingsDeltaPct;

        @SerializedName("completion_rate_delta")
        private Double completionRateDelta;

        @SerializedName("avg_rating_delta")
        private Double avgRatingDelta;

        public Double getBookingsDeltaPct() {
            return bookingsDeltaPct;
        }
    }

    public static class TrendPoint {
        @SerializedName("bucket_label")
        private String bucketLabel;

        @SerializedName("total")
        private int total;

        @SerializedName("completed")
        private int completed;

        public String getBucketLabel() {
            return bucketLabel != null ? bucketLabel : "";
        }

        public int getTotal() {
            return total;
        }

        public int getCompleted() {
            return completed;
        }
    }

    public static class ServicePerformance {
        @SerializedName("service_id")
        private String serviceId;

        @SerializedName("title")
        private String title;

        @SerializedName("total_requests")
        private int totalRequests;

        @SerializedName("completed_count")
        private int completedCount;

        @SerializedName("cancelled_count")
        private int cancelledCount;

        @SerializedName("completion_rate")
        private double completionRate;

        @SerializedName("cancellation_rate")
        private double cancellationRate;

        @SerializedName("avg_rating")
        private Double avgRating;

        public String getTitle() {
            return title != null ? title : "";
        }

        public int getTotalRequests() {
            return totalRequests;
        }

        public double getCompletionRate() {
            return completionRate;
        }

        public double getCancellationRate() {
            return cancellationRate;
        }

        public Double getAvgRating() {
            return avgRating;
        }
    }

    public static class Satisfaction {
        @SerializedName("average_rating")
        private double averageRating;

        @SerializedName("total_reviews")
        private int totalReviews;

        @SerializedName("distribution")
        private Map<String, Integer> distribution;

        public double getAverageRating() {
            return averageRating;
        }

        public int getTotalReviews() {
            return totalReviews;
        }

        public int getStarCount(int star) {
            if (distribution == null) {
                return 0;
            }
            Integer v = distribution.get(String.valueOf(star));
            return v != null ? v : 0;
        }
    }

    public static class InsightItem {
        @SerializedName("type")
        private String type;

        @SerializedName("title")
        private String title;

        @SerializedName("message")
        private String message;

        public String getType() {
            return type != null ? type : "info";
        }

        public String getTitle() {
            return title != null ? title : "";
        }

        public String getMessage() {
            return message != null ? message : "";
        }
    }
}
