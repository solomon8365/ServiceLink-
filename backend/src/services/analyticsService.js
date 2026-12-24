const db = require('../config/db');
const { isValidIsoDate } = require('../utils/bookingValidation');

const ALLOWED_PERIODS = new Set(['week', 'month', 'year', 'custom']);
const MAX_CUSTOM_SPAN_DAYS = 730;

function addDaysUtc(dateStr, deltaDays) {
  const dt = new Date(`${dateStr}T00:00:00Z`);
  dt.setUTCDate(dt.getUTCDate() + deltaDays);
  return dt.toISOString().slice(0, 10);
}

function diffDaysInclusive(startStr, endStr) {
  const s = new Date(`${startStr}T00:00:00Z`).getTime();
  const e = new Date(`${endStr}T00:00:00Z`).getTime();
  return Math.floor((e - s) / (24 * 60 * 60 * 1000)) + 1;
}

function resolveAnalyticsPeriod({ period = 'month', startDate = '', endDate = '', todayStr = null } = {}) {
  const type = String(period || 'month').trim().toLowerCase();
  if (!ALLOWED_PERIODS.has(type)) {
    const err = new Error('period must be one of week, month, year, or custom.');
    err.statusCode = 400;
    throw err;
  }

  const today = todayStr && isValidIsoDate(todayStr) ? todayStr : new Date().toISOString().slice(0, 10);
  let resolvedStart;
  let resolvedEnd;

  if (type === 'custom') {
    resolvedStart = String(startDate || '').trim().slice(0, 10);
    resolvedEnd = String(endDate || '').trim().slice(0, 10);
    if (!isValidIsoDate(resolvedStart) || !isValidIsoDate(resolvedEnd)) {
      const err = new Error('Valid start_date and end_date (YYYY-MM-DD) are required for custom period.');
      err.statusCode = 400;
      throw err;
    }
    if (resolvedStart > resolvedEnd) {
      const err = new Error('start_date cannot be after end_date.');
      err.statusCode = 400;
      throw err;
    }
    const span = diffDaysInclusive(resolvedStart, resolvedEnd);
    if (span > MAX_CUSTOM_SPAN_DAYS) {
      const err = new Error(`Custom date range cannot exceed ${MAX_CUSTOM_SPAN_DAYS} days.`);
      err.statusCode = 400;
      throw err;
    }
  } else if (type === 'week') {
    resolvedEnd = today;
    resolvedStart = addDaysUtc(today, -6);
  } else if (type === 'year') {
    resolvedEnd = today;
    resolvedStart = addDaysUtc(today, -364);
  } else {
    resolvedEnd = today;
    resolvedStart = addDaysUtc(today, -29);
  }

  const spanDays = diffDaysInclusive(resolvedStart, resolvedEnd);
  const previousEnd = addDaysUtc(resolvedStart, -1);
  const previousStart = addDaysUtc(previousEnd, -(spanDays - 1));
  const truncUnit = spanDays <= 35 ? 'day' : spanDays <= 180 ? 'week' : 'month';

  return {
    type,
    start_date: resolvedStart,
    end_date: resolvedEnd,
    previous_start_date: previousStart,
    previous_end_date: previousEnd,
    trunc_unit: truncUnit,
    span_days: spanDays,
  };
}

function round1(value) {
  return Math.round(Number(value || 0) * 10) / 10;
}

function buildBusinessInsights({ summary, comparison, servicePerformance, satisfaction }) {
  const insights = [];

  if (!summary || summary.total_bookings === 0) {
    insights.push({
      type: 'info',
      title: 'No Period Activity',
      message: 'No booking requests were recorded in this period. Keep availability updated to attract customers.',
    });
    return insights;
  }

  if (comparison && comparison.bookings_delta_pct !== null) {
    const delta = comparison.bookings_delta_pct;
    if (delta >= 15) {
      insights.push({
        type: 'positive',
        title: 'Growing Demand',
        message: `Booking volume increased by ${round1(delta)}% compared to the previous period.`,
      });
    } else if (delta <= -15) {
      insights.push({
        type: 'warning',
        title: 'Booking Volume Dip',
        message: `Booking volume decreased by ${round1(Math.abs(delta))}% compared to the previous period.`,
      });
    }
  }

  if (Array.isArray(servicePerformance) && servicePerformance.length > 0) {
    const top = servicePerformance[0];
    if (top.total_requests > 0) {
      insights.push({
        type: 'positive',
        title: 'Top Service',
        message: `"${top.title}" led with ${top.total_requests} request(s) and a ${round1(top.completion_rate)}% completion rate.`,
      });
    }

    const highCancel = servicePerformance.find(
      (s) => s.total_requests >= 2 && s.cancellation_rate >= 25
    );
    if (highCancel) {
      insights.push({
        type: 'warning',
        title: 'High Cancellation Rate',
        message: `"${highCancel.title}" has a ${round1(highCancel.cancellation_rate)}% cancellation rate. Review slot availability or expectations.`,
      });
    }
  }

  if (summary.response_sample_size > 0 && summary.avg_response_minutes !== null) {
    if (summary.avg_response_minutes <= 60) {
      insights.push({
        type: 'positive',
        title: 'Fast Responsiveness',
        message: `Average response time is ${Math.round(summary.avg_response_minutes)} min across ${summary.response_sample_size} booking(s).`,
      });
    } else if (summary.avg_response_minutes > 240) {
      const hours = round1(summary.avg_response_minutes / 60);
      insights.push({
        type: 'warning',
        title: 'Slow Response Time',
        message: `Average response time is ${hours} hrs. Faster acceptance improves customer conversion.`,
      });
    }
  }

  if (satisfaction && satisfaction.total_reviews > 0) {
    if (satisfaction.average_rating >= 4.5) {
      insights.push({
        type: 'positive',
        title: 'Strong Customer Rating',
        message: `Customers rated your services ${round1(satisfaction.average_rating)}/5 across ${satisfaction.total_reviews} review(s).`,
      });
    } else if (satisfaction.average_rating < 3.5) {
      insights.push({
        type: 'warning',
        title: 'Rating Needs Attention',
        message: `Average rating is ${round1(satisfaction.average_rating)}/5. Review recent feedback for service quality improvements.`,
      });
    }
  }

  if (insights.length === 0) {
    insights.push({
      type: 'info',
      title: 'Steady Performance',
      message: `${summary.completed_bookings} of ${summary.total_bookings} booking(s) completed (${round1(summary.completion_rate)}%).`,
    });
  }

  return insights;
}

async function getProviderAnalytics(providerId, query = {}) {
  const periodInfo = resolveAnalyticsPeriod({
    period: query.period,
    startDate: query.start_date,
    endDate: query.end_date,
  });

  const [summaryRes, prevRes, trendsRes, serviceRes, satRes, ratingTrendRes] = await Promise.all([
    db.query(
      `WITH period_bookings AS (
         SELECT id, status, created_at
         FROM bookings
         WHERE provider_id = $1
           AND created_at::date BETWEEN $2::date AND $3::date
       ),
       first_decisions AS (
         SELECT b.id AS booking_id,
                EXTRACT(EPOCH FROM (MIN(h.created_at) - b.created_at)) / 60.0 AS response_minutes
         FROM period_bookings b
         JOIN booking_status_history h
           ON h.booking_id = b.id
          AND h.status IN ('Accepted', 'Rejected')
         GROUP BY b.id, b.created_at
       )
       SELECT
         COUNT(*)::int AS total_bookings,
         COUNT(*) FILTER (WHERE status = 'Completed')::int AS completed_bookings,
         COUNT(*) FILTER (WHERE status = 'Pending')::int AS pending_bookings,
         COUNT(*) FILTER (WHERE status = 'Accepted')::int AS accepted_bookings,
         COUNT(*) FILTER (WHERE status = 'In Progress')::int AS in_progress_bookings,
         COUNT(*) FILTER (WHERE status = 'Cancelled')::int AS cancelled_bookings,
         COUNT(*) FILTER (WHERE status = 'Rejected')::int AS rejected_bookings,
         COUNT(*) FILTER (WHERE status IN ('Accepted', 'In Progress', 'Completed'))::int AS accepted_total,
         (SELECT ROUND(AVG(response_minutes)::numeric, 1)::float
          FROM first_decisions WHERE response_minutes >= 0) AS avg_response_minutes,
         (SELECT COUNT(*)::int FROM first_decisions WHERE response_minutes >= 0) AS response_sample_size
       FROM period_bookings`,
      [providerId, periodInfo.start_date, periodInfo.end_date]
    ),
    db.query(
      `SELECT
         COUNT(*)::int AS total_bookings,
         COUNT(*) FILTER (WHERE status = 'Completed')::int AS completed_bookings,
         (SELECT ROUND(AVG(rating)::numeric, 2)::float
          FROM reviews
          WHERE provider_id = $1
            AND created_at::date BETWEEN $2::date AND $3::date) AS avg_rating
       FROM bookings
       WHERE provider_id = $1
         AND created_at::date BETWEEN $2::date AND $3::date`,
      [providerId, periodInfo.previous_start_date, periodInfo.previous_end_date]
    ),
    db.query(
      `SELECT
         to_char(DATE_TRUNC($4, created_at), 'YYYY-MM-DD') AS bucket_label,
         COUNT(*)::int AS total,
         COUNT(*) FILTER (WHERE status = 'Completed')::int AS completed,
         COUNT(*) FILTER (WHERE status = 'Cancelled')::int AS cancelled,
         COUNT(*) FILTER (WHERE status = 'Rejected')::int AS rejected
       FROM bookings
       WHERE provider_id = $1
         AND created_at::date BETWEEN $2::date AND $3::date
       GROUP BY DATE_TRUNC($4, created_at)
       ORDER BY DATE_TRUNC($4, created_at) ASC`,
      [providerId, periodInfo.start_date, periodInfo.end_date, periodInfo.trunc_unit]
    ),
    db.query(
      `SELECT
         s.id AS service_id,
         s.title,
         COUNT(b.id)::int AS total_requests,
         COUNT(b.id) FILTER (WHERE b.status = 'Completed')::int AS completed_count,
         COUNT(b.id) FILTER (WHERE b.status = 'Cancelled')::int AS cancelled_count,
         ROUND(AVG(r.rating)::numeric, 2)::float AS avg_rating
       FROM services s
       LEFT JOIN bookings b
         ON b.service_id = s.id
        AND b.created_at::date BETWEEN $2::date AND $3::date
       LEFT JOIN reviews r
         ON r.booking_id = b.id
       WHERE s.provider_id = $1
       GROUP BY s.id, s.title
       ORDER BY total_requests DESC, completed_count DESC, s.title ASC
       LIMIT 20`,
      [providerId, periodInfo.start_date, periodInfo.end_date]
    ),
    db.query(
      `SELECT
         COUNT(*)::int AS total_reviews,
         COALESCE(ROUND(AVG(rating)::numeric, 2), 0)::float AS average_rating,
         COUNT(*) FILTER (WHERE rating = 5)::int AS star_5,
         COUNT(*) FILTER (WHERE rating = 4)::int AS star_4,
         COUNT(*) FILTER (WHERE rating = 3)::int AS star_3,
         COUNT(*) FILTER (WHERE rating = 2)::int AS star_2,
         COUNT(*) FILTER (WHERE rating = 1)::int AS star_1
       FROM reviews
       WHERE provider_id = $1
         AND created_at::date BETWEEN $2::date AND $3::date`,
      [providerId, periodInfo.start_date, periodInfo.end_date]
    ),
    db.query(
      `SELECT
         to_char(DATE_TRUNC($4, created_at), 'YYYY-MM-DD') AS bucket_label,
         ROUND(AVG(rating)::numeric, 2)::float AS avg_rating,
         COUNT(*)::int AS review_count
       FROM reviews
       WHERE provider_id = $1
         AND created_at::date BETWEEN $2::date AND $3::date
       GROUP BY DATE_TRUNC($4, created_at)
       ORDER BY DATE_TRUNC($4, created_at) ASC`,
      [providerId, periodInfo.start_date, periodInfo.end_date, periodInfo.trunc_unit]
    ),
  ]);

  const rawSum = summaryRes.rows[0] || {};
  const total = Number(rawSum.total_bookings || 0);
  const completed = Number(rawSum.completed_bookings || 0);
  const cancelled = Number(rawSum.cancelled_bookings || 0);
  const rejected = Number(rawSum.rejected_bookings || 0);
  const acceptedTotal = Number(rawSum.accepted_total || 0);
  const decidedTotal = acceptedTotal + rejected;

  const summary = {
    total_bookings: total,
    completed_bookings: completed,
    pending_bookings: Number(rawSum.pending_bookings || 0),
    accepted_bookings: Number(rawSum.accepted_bookings || 0),
    in_progress_bookings: Number(rawSum.in_progress_bookings || 0),
    cancelled_bookings: cancelled,
    rejected_bookings: rejected,
    completion_rate: total > 0 ? round1((completed / total) * 100) : 0,
    cancellation_rate: total > 0 ? round1((cancelled / total) * 100) : 0,
    acceptance_rate: decidedTotal > 0 ? round1((acceptedTotal / decidedTotal) * 100) : 0,
    rejection_rate: decidedTotal > 0 ? round1((rejected / decidedTotal) * 100) : 0,
    avg_response_minutes:
      rawSum.avg_response_minutes !== null && rawSum.avg_response_minutes !== undefined
        ? Number(rawSum.avg_response_minutes)
        : null,
    response_sample_size: Number(rawSum.response_sample_size || 0),
  };

  const prev = prevRes.rows[0] || {};
  const prevTotal = Number(prev.total_bookings || 0);
  const prevCompleted = Number(prev.completed_bookings || 0);
  const prevCompletionRate = prevTotal > 0 ? (prevCompleted / prevTotal) * 100 : null;

  const satRow = satRes.rows[0] || {};
  const satisfaction = {
    average_rating: Number(satRow.average_rating || 0),
    total_reviews: Number(satRow.total_reviews || 0),
    distribution: {
      '5': Number(satRow.star_5 || 0),
      '4': Number(satRow.star_4 || 0),
      '3': Number(satRow.star_3 || 0),
      '2': Number(satRow.star_2 || 0),
      '1': Number(satRow.star_1 || 0),
    },
    rating_trends: ratingTrendRes.rows,
  };

  const comparison = {
    bookings_delta_pct: prevTotal > 0 ? round1(((total - prevTotal) / prevTotal) * 100) : null,
    completion_rate_delta:
      prevCompletionRate !== null ? round1(summary.completion_rate - prevCompletionRate) : null,
    avg_rating_delta:
      prev.avg_rating !== null && prev.avg_rating !== undefined && satisfaction.total_reviews > 0
        ? round1(satisfaction.average_rating - Number(prev.avg_rating))
        : null,
  };

  const servicePerformance = serviceRes.rows.map((s) => {
    const reqs = Number(s.total_requests || 0);
    const comp = Number(s.completed_count || 0);
    const canc = Number(s.cancelled_count || 0);
    return {
      service_id: s.service_id,
      title: s.title,
      total_requests: reqs,
      completed_count: comp,
      cancelled_count: canc,
      completion_rate: reqs > 0 ? round1((comp / reqs) * 100) : 0,
      cancellation_rate: reqs > 0 ? round1((canc / reqs) * 100) : 0,
      avg_rating: s.avg_rating !== null && s.avg_rating !== undefined ? Number(s.avg_rating) : null,
    };
  });

  const insights = buildBusinessInsights({
    summary,
    comparison,
    servicePerformance,
    satisfaction,
  });

  return {
    period: periodInfo,
    summary,
    comparison,
    trends: trendsRes.rows,
    service_performance: servicePerformance,
    satisfaction,
    insights,
  };
}

module.exports = {
  ALLOWED_PERIODS,
  resolveAnalyticsPeriod,
  buildBusinessInsights,
  getProviderAnalytics,
};
