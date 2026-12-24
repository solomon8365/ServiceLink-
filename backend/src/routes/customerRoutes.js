const express = require('express');
const db = require('../config/db');
const { authenticateJWT, requireRole } = require('../middleware/auth');
const { createAndSendNotification } = require('../services/notificationService');
const { getSignedDocumentUrl } = require('../services/mediaService');
const {
  DEFAULT_BOOKING_SLOTS,
  assertBookingDateNotPast,
  assertBookingTimeAllowed,
  assertValidSlotFormat,
  assertCancellationAllowed,
  assertNoDuplicateCustomerBooking,
  assertProviderBookableForSlot,
  buildVerifiedProviderSql,
  generateSlotsForWindow,
  getIsoWeekday,
  getLocalNow,
  getServiceBookingContext,
  isAllowedBookingSlot,
  isPubliclyVisibleProviderRow,
  isSlotInPastForDate,
  isValidIsoDate,
  normalizeSlotLabel,
  validateComplaintPayload,
} = require('../utils/bookingValidation');

const {
  getRecommendationWeights,
  scoreRecommendationCandidate,
} = require('../services/recommendationService');
const { findNearbyProviders } = require('../services/locationService');

const router = express.Router();

const DEFAULT_SLOTS = DEFAULT_BOOKING_SLOTS;

function buildPagination(page, limit, total) {
  const safeLimit = Math.max(1, limit);
  return {
    page,
    limit: safeLimit,
    total,
    total_pages: Math.max(1, Math.ceil(total / safeLimit)),
  };
}

function formatServiceRow(row) {
  return {
    id: row.id,
    title: row.title,
    category_id: row.category_id,
    category_name: row.category_name || '',
    description: row.description || '',
    price: Number(row.price || 0),
    currency: row.currency || 'ETB',
    price_unit: row.price_unit || '/ visit',
    rating: Number(row.rating || 0),
    review_count: Number(row.review_count || 0),
    image_url: row.image_url || null,
    image_public_id: row.image_public_id || null,
    gallery_urls: Array.isArray(row.gallery_urls) ? row.gallery_urls : [],
    provider_id: row.provider_id,
    provider_name: row.provider_name || '',
    provider_avatar_url: row.provider_avatar_url || null,
    provider_description: row.provider_description || '',
    provider_specialty: row.provider_specialty || '',
    provider_location: row.provider_location || '',
    provider_verified: Boolean(row.provider_verified),
    availability_summary: row.availability_summary || '',
    is_active: Boolean(row.is_active),
  };
}

function formatBookingRow(row, statusHistory = undefined) {
  const status = row.status || 'Pending';
  const hasReview = Boolean(row.has_review);
  const canCancel = status === 'Pending' || status === 'Accepted';
  const canReschedule = status === 'Pending' || status === 'Accepted';
  const canReview = status === 'Completed' && !hasReview;
  const qualityStatus = row.quality_status || 'none';
  const canConfirmCompletion = status === 'Completed' && qualityStatus === 'awaiting_confirmation';
  const canReportIssue = ['In Progress', 'Completed'].includes(status) && qualityStatus !== 'disputed';

  const booking = {
    id: row.id,
    booking_code: row.booking_code,
    service_id: row.service_id,
    package_id: row.package_id || null,
    service_title: row.service_title || '',
    category_name: row.category_name || '',
    customer_id: row.customer_id,
    customer_name: row.customer_name || '',
    provider_id: row.provider_id,
    provider_name: row.provider_name || '',
    booking_date:
      row.booking_date instanceof Date
        ? row.booking_date.toISOString().slice(0, 10)
        : String(row.booking_date || '').slice(0, 10),
    preferred_time: row.preferred_time || '',
    rescheduled_from_date: row.rescheduled_from_date
      ? (row.rescheduled_from_date instanceof Date
          ? row.rescheduled_from_date.toISOString().slice(0, 10)
          : String(row.rescheduled_from_date).slice(0, 10))
      : '',
    rescheduled_from_time: row.rescheduled_from_time || '',
    location: row.location || '',
    notes: row.notes || '',
    rejection_reason: row.rejection_reason || '',
    cancellation_reason: row.cancellation_reason || '',
    price: Number(row.price || 0),
    currency: row.currency || 'ETB',
    status,
    quality_status: qualityStatus,
    completion_note: row.completion_note || '',
    completion_submitted_at: row.completion_submitted_at || null,
    customer_confirmed_at: row.customer_confirmed_at || null,
    active_complaint_id: row.active_complaint_id || '',
    can_cancel: canCancel,
    can_reschedule: canReschedule,
    can_confirm_completion: canConfirmCompletion,
    can_report_issue: canReportIssue,
    can_review: canReview,
    has_review: hasReview,
    created_at: row.created_at,
  };

  if (row.completion_evidence !== undefined) {
    booking.completion_evidence = row.completion_evidence;
  }

  if (statusHistory !== undefined) {
    booking.status_history = statusHistory;
  }
  return booking;
}

router.get('/categories', async (req, res) => {
  try {
    const { rows } = await db.query(
      `SELECT c.id, c.name, c.description, c.icon_key, c.image_url, c.image_public_id, c.is_active,
              COUNT(s.id) FILTER (WHERE s.is_active = TRUE AND COALESCE(s.moderation_status, 'approved') IN ('approved', 'flagged'))::int AS service_count
       FROM categories c
       LEFT JOIN services s ON s.category_id = c.id
       WHERE c.is_active = TRUE
       GROUP BY c.id
       ORDER BY c.name ASC`
    );

    return res.json({
      success: true,
      categories: rows,
    });
  } catch (err) {
    console.error('[Customer] Categories error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load categories.' });
  }
});

router.get('/recommendations', authenticateJWT, requireRole('customer'), async (req, res) => {
  try {
    const categoryId = String(req.query.categoryId || req.query.category_id || '').trim();
    const categoryName = String(req.query.category || req.query.category_name || '').trim();
    const requestedLocation = String(req.query.location || '').trim();
    const minPrice = req.query.minPrice !== undefined ? Number(req.query.minPrice)
      : (req.query.min_price !== undefined ? Number(req.query.min_price) : null);
    const maxPrice = req.query.maxPrice !== undefined ? Number(req.query.maxPrice)
      : (req.query.max_price !== undefined ? Number(req.query.max_price) : null);
    const limit = Math.min(Math.max(1, Number(req.query.limit || 10)), 20);

    if (minPrice !== null && (!Number.isFinite(minPrice) || minPrice < 0)) {
      return res.status(400).json({ success: false, message: 'minPrice must be a non-negative number.' });
    }
    if (maxPrice !== null && (!Number.isFinite(maxPrice) || maxPrice < 0)) {
      return res.status(400).json({ success: false, message: 'maxPrice must be a non-negative number.' });
    }
    if (minPrice !== null && maxPrice !== null && minPrice > maxPrice) {
      return res.status(400).json({ success: false, message: 'minPrice cannot be greater than maxPrice.' });
    }

    const weights = getRecommendationWeights();
    const verifiedProviderSql = buildVerifiedProviderSql('pp', 'u');

    let historyRows = [];
    try {
      const historyRes = await db.query(
        `SELECT b.location, s.category_id, c.name AS category_name, COALESCE(s.price, b.total_price) AS price
         FROM bookings b
         LEFT JOIN services s ON s.id = b.service_id
         LEFT JOIN categories c ON c.id = s.category_id
         WHERE b.customer_id = $1
         ORDER BY b.created_at DESC
         LIMIT 20`,
        [req.user.id]
      );
      historyRows = historyRes.rows || [];
    } catch (historyErr) {
      console.warn('[Customer] Recommendation history lookup skipped:', historyErr.message);
      historyRows = [];
    }

    const preferredCategoryIds = new Set();
    let historyPriceTotal = 0;
    let historyPriceCount = 0;
    let fallbackLocation = '';
    for (const row of historyRows) {
      if (row.category_id) preferredCategoryIds.add(String(row.category_id));
      const price = Number(row.price);
      if (Number.isFinite(price) && price > 0) {
        historyPriceTotal += price;
        historyPriceCount += 1;
      }
      if (!fallbackLocation && String(row.location || '').trim()) {
        fallbackLocation = String(row.location || '').trim();
      }
    }
    const historyAvgPrice = historyPriceCount > 0 ? (historyPriceTotal / historyPriceCount) : null;
    const effectiveLocation = requestedLocation || fallbackLocation;

    const conditions = [
      's.is_active = TRUE',
      "COALESCE(s.moderation_status, 'approved') IN ('approved', 'flagged')",
      'u.is_active = TRUE',
      'c.is_active = TRUE',
      "u.role = 'provider'",
      verifiedProviderSql,
      'COALESCE(pp.is_accepting_bookings, TRUE) = TRUE',
    ];
    const params = [];
    if (categoryId) { params.push(categoryId); conditions.push('s.category_id = $' + params.length); }
    if (categoryName) { params.push(categoryName); conditions.push('LOWER(c.name) = LOWER($' + params.length + ')'); }
    if (minPrice !== null && Number.isFinite(minPrice)) { params.push(minPrice); conditions.push('s.price >= $' + params.length); }
    if (maxPrice !== null && Number.isFinite(maxPrice)) { params.push(maxPrice); conditions.push('s.price <= $' + params.length); }
    const whereClause = 'WHERE ' + conditions.join(' AND ');

    const { rows } = await db.query(
      `SELECT s.id, s.title, s.description, s.price, s.price_unit, s.rating, s.review_count,
              s.image_url, s.image_public_id, s.gallery_urls, s.availability_summary, s.is_active,
              s.category_id, c.name AS category_name, c.is_active AS category_is_active,
              s.provider_id, u.is_active AS provider_is_active, u.is_verified AS provider_user_verified,
              COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS provider_name,
              COALESCE(pp.avatar_url, u.avatar_url) AS provider_avatar_url,
              pp.bio AS provider_description,
              pp.specialty AS provider_specialty,
              pp.location AS provider_location,
              pp.public_contact AS provider_public_contact,
              pp.verification_status,
              pp.average_rating AS provider_rating,
              pp.total_reviews AS provider_review_count,
              pp.completed_jobs AS provider_completed_jobs,
              COALESCE(pp.is_accepting_bookings, TRUE) AS provider_accepting_bookings,
              (pp.verification_status = 'verified' OR u.is_verified = TRUE) AS provider_verified,
              COALESCE(av.available_day_count, 0)::int AS available_day_count,
              EXISTS(
                SELECT 1 FROM provider_unavailable_dates pud
                WHERE pud.provider_id = s.provider_id AND pud.unavailable_date = CURRENT_DATE
              ) AS is_unavailable_today
       FROM services s
       JOIN users u ON u.id = s.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = u.id
       JOIN categories c ON c.id = s.category_id
       LEFT JOIN (
         SELECT provider_id, COUNT(*) FILTER (WHERE is_available = TRUE)::int AS available_day_count
         FROM provider_availability
         GROUP BY provider_id
       ) av ON av.provider_id = s.provider_id
       ${whereClause}
       ORDER BY s.rating DESC, s.review_count DESC, s.created_at DESC
       LIMIT 100`,
      params
    );

    const recommendations = [];
    for (const row of rows) {
      const candidate = {
        ...row,
        rating: Number(row.rating || 0),
        review_count: Number(row.review_count || 0),
        price: Number(row.price || 0),
        provider_verified: row.provider_verified === true,
        provider_is_active: row.provider_is_active !== false,
        service_is_active: row.is_active !== false,
        category_is_active: row.category_is_active !== false,
        provider_accepting_bookings: row.provider_accepting_bookings !== false,
      };
      const scored = scoreRecommendationCandidate(candidate, {
        weights,
        categoryId,
        categoryName,
        location: requestedLocation,
        preferredLocation: requestedLocation ? '' : fallbackLocation,
        minPrice: minPrice !== null && Number.isFinite(minPrice) ? minPrice : undefined,
        maxPrice: maxPrice !== null && Number.isFinite(maxPrice) ? maxPrice : undefined,
        preferredCategoryIds,
        historyAvgPrice,
      });
      if (!scored.eligible) continue;

      recommendations.push({
        recommendation_score: scored.score,
        recommendation_reason: scored.reason,
        recommendation_factors: scored.factors,
        service: formatServiceRow(row),
        provider: {
          id: row.provider_id,
          name: row.provider_name || '',
          avatar_url: row.provider_avatar_url || null,
          location: row.provider_location || '',
          specialty: row.provider_specialty || '',
          verification_status: row.verification_status || (row.provider_verified ? 'verified' : 'pending'),
          is_verified: row.provider_verified === true,
          rating: Number(row.provider_rating || 0),
          review_count: Number(row.provider_review_count || 0),
          completed_jobs: Number(row.provider_completed_jobs || 0),
          is_accepting_bookings: row.provider_accepting_bookings !== false,
        },
        category: { id: row.category_id, name: row.category_name || '' },
        price: Number(row.price || 0),
        price_unit: row.price_unit || '/ visit',
        provider_rating: Number(row.provider_rating || row.rating || 0),
        provider_review_count: Number(row.provider_review_count || row.review_count || 0),
        verification_status: row.verification_status || (row.provider_verified ? 'verified' : 'pending'),
        is_verified: row.provider_verified === true,
        availability_summary: row.availability_summary || '',
        availability: {
          is_accepting_bookings: row.provider_accepting_bookings !== false,
          has_schedule: Number(row.available_day_count || 0) > 0,
          available_day_count: Number(row.available_day_count || 0),
          is_unavailable_today: row.is_unavailable_today === true,
        },
      });
    }

    recommendations.sort((a, b) => {
      if (b.recommendation_score !== a.recommendation_score) return b.recommendation_score - a.recommendation_score;
      const ratingDiff = Number(b.provider_rating || 0) - Number(a.provider_rating || 0);
      if (ratingDiff !== 0) return ratingDiff;
      return Number(b.service?.review_count || 0) - Number(a.service?.review_count || 0);
    });

    const limited = recommendations.slice(0, limit);
    return res.json({
      success: true,
      recommendations: limited,
      meta: {
        count: limited.length,
        limit,
        personalized: preferredCategoryIds.size > 0 || Boolean(effectiveLocation) || historyPriceCount > 0,
        filters: {
          category_id: categoryId || null,
          category: categoryName || null,
          location: requestedLocation || null,
          preferred_location: (!requestedLocation && fallbackLocation) ? fallbackLocation : null,
          effective_location: effectiveLocation || null,
          min_price: minPrice,
          max_price: maxPrice,
        },
        weights: {
          category_relevance: Number(weights.categoryRelevance.toFixed(2)),
          location_relevance: Number(weights.locationRelevance.toFixed(2)),
          availability: Number(weights.availability.toFixed(2)),
          customer_rating: Number(weights.customerRating.toFixed(2)),
          price_suitability: Number(weights.priceSuitability.toFixed(2)),
          provider_reliability: Number(weights.providerReliability.toFixed(2)),
        },
      },
    });
  } catch (err) {
    console.error('[Customer] Recommendations error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load recommendations.' });
  }
});

router.get('/services', async (req, res) => {
  try {
    const search = String(req.query.search || '').trim();
    const categoryId = String(req.query.category_id || '').trim();
    const categoryName = String(req.query.category || '').trim();
    const minPrice = req.query.min_price !== undefined ? Number(req.query.min_price) : null;
    const maxPrice = req.query.max_price !== undefined ? Number(req.query.max_price) : null;
    const sort = String(req.query.sort || 'popular').trim().toLowerCase();
    const page = Math.max(1, Number(req.query.page || 1));
    const limit = Math.min(Math.max(1, Number(req.query.limit || 20)), 50);
    const offset = (page - 1) * limit;

    const verifiedProviderSql = buildVerifiedProviderSql('pp', 'u');
    const conditions = [
      's.is_active = TRUE',
      "COALESCE(s.moderation_status, 'approved') IN ('approved', 'flagged')",
      'u.is_active = TRUE',
      'c.is_active = TRUE',
      verifiedProviderSql,
      'COALESCE(pp.is_accepting_bookings, TRUE) = TRUE',
    ];
    const params = [];

    if (search) {
      params.push(`%${search}%`);
      const pIdx = params.length;
      conditions.push(
        `(s.title ILIKE $${pIdx} OR s.description ILIKE $${pIdx} OR c.name ILIKE $${pIdx} OR COALESCE(pp.business_name, u.full_name) ILIKE $${pIdx})`
      );
    }
    if (categoryId) {
      params.push(categoryId);
      conditions.push(`s.category_id = $${params.length}`);
    }
    if (categoryName) {
      params.push(categoryName);
      conditions.push(`LOWER(c.name) = LOWER($${params.length})`);
    }
    if (minPrice !== null && !Number.isNaN(minPrice)) {
      params.push(minPrice);
      conditions.push(`s.price >= $${params.length}`);
    }
    if (maxPrice !== null && !Number.isNaN(maxPrice)) {
      params.push(maxPrice);
      conditions.push(`s.price <= $${params.length}`);
    }

    const whereClause = conditions.length > 0 ? `WHERE ${conditions.join(' AND ')}` : '';
    let orderBy = 's.review_count DESC, s.rating DESC, s.created_at DESC';
    if (sort === 'price_asc') {
      orderBy = 's.price ASC, s.rating DESC';
    } else if (sort === 'price_desc') {
      orderBy = 's.price DESC, s.rating DESC';
    } else if (sort === 'rating') {
      orderBy = 's.rating DESC, s.review_count DESC';
    }

    const countRes = await db.query(
      `SELECT COUNT(*)::int AS total
       FROM services s
       JOIN users u ON u.id = s.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = u.id
       JOIN categories c ON c.id = s.category_id
       ${whereClause}`,
      params
    );
    const total = countRes.rows[0]?.total || 0;

    const dataParams = [...params, limit, offset];
    const { rows } = await db.query(
      `SELECT s.*, c.name AS category_name,
              COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS provider_name,
              COALESCE(pp.avatar_url, u.avatar_url) AS provider_avatar_url,
              pp.bio AS provider_description,
              pp.specialty AS provider_specialty,
              pp.location AS provider_location,
              (pp.verification_status = 'verified' OR u.is_verified = TRUE) AS provider_verified
       FROM services s
       JOIN users u ON u.id = s.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = u.id
       JOIN categories c ON c.id = s.category_id
       ${whereClause}
       ORDER BY ${orderBy}
       LIMIT $${params.length + 1} OFFSET $${params.length + 2}`,
      dataParams
    );

    return res.json({
      success: true,
      services: rows.map(formatServiceRow),
      pagination: buildPagination(page, limit, total),
    });
  } catch (err) {
    console.error('[Customer] Services list error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load services.' });
  }
});

router.get('/services/:id', async (req, res) => {
  try {
    const verifiedProviderSql = buildVerifiedProviderSql('pp', 'u');
    const { rows } = await db.query(
      `SELECT s.*, c.name AS category_name,
              COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS provider_name,
              COALESCE(pp.avatar_url, u.avatar_url) AS provider_avatar_url,
              pp.bio AS provider_description,
              pp.specialty AS provider_specialty,
              pp.location AS provider_location,
              pp.public_contact AS provider_public_contact,
              pp.average_rating AS provider_rating,
              pp.total_reviews AS provider_review_count,
              (pp.verification_status = 'verified' OR u.is_verified = TRUE) AS provider_verified,
              COALESCE(pp.is_accepting_bookings, TRUE) AS provider_accepting_bookings
       FROM services s
       JOIN users u ON u.id = s.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = u.id
       JOIN categories c ON c.id = s.category_id
       WHERE s.id = $1
         AND s.is_active = TRUE
         AND COALESCE(s.moderation_status, 'approved') IN ('approved', 'flagged')
         AND u.is_active = TRUE
         AND c.is_active = TRUE
         AND ${verifiedProviderSql}
         AND COALESCE(pp.is_accepting_bookings, TRUE) = TRUE`,
      [req.params.id]
    );

    if (rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Service not found.' });
    }

    return res.json({
      success: true,
      service: formatServiceRow(rows[0]),
    });
  } catch (err) {
    console.error('[Customer] Service detail error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load service details.' });
  }
});

router.get('/services/:id/availability', async (req, res) => {
  try {
    const localNow = getLocalNow();
    const dateStr = String(req.query.date || localNow.dateStr).slice(0, 10);
    if (!isValidIsoDate(dateStr)) {
      return res.status(400).json({ success: false, message: 'Invalid date format (YYYY-MM-DD).' });
    }

    const serviceRes = await db.query(
      `SELECT s.id, s.provider_id, s.availability_summary, s.is_active,
              c.is_active AS category_is_active,
              u.is_active AS provider_is_active,
              COALESCE(pp.is_accepting_bookings, TRUE) AS is_accepting_bookings,
              (pp.verification_status = 'verified' OR u.is_verified = TRUE) AS provider_verified
       FROM services s
       JOIN users u ON u.id = s.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = u.id
       JOIN categories c ON c.id = s.category_id
       WHERE s.id = $1`,
      [req.params.id]
    );

    if (serviceRes.rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Service not found.' });
    }

    const svc = serviceRes.rows[0];
    const publiclyBookable =
      svc.is_active &&
      svc.category_is_active &&
      svc.provider_is_active &&
      svc.provider_verified &&
      svc.is_accepting_bookings;

    if (!publiclyBookable) {
      return res.json({
        success: true,
        date: dateStr,
        is_available: false,
        availability_summary: svc.availability_summary || 'Currently not accepting bookings',
        slots: [],
        slot_details: [],
      });
    }

    if (dateStr < localNow.dateStr) {
      return res.json({
        success: true,
        date: dateStr,
        is_available: false,
        availability_summary: 'Selected date is in the past',
        slots: [],
        slot_details: [],
      });
    }

    const blockedRes = await db.query(
      `SELECT 1 FROM provider_unavailable_dates WHERE provider_id = $1 AND unavailable_date = $2`,
      [svc.provider_id, dateStr]
    );
    if (blockedRes.rows.length > 0) {
      return res.json({
        success: true,
        date: dateStr,
        is_available: false,
        availability_summary: 'Provider is unavailable on selected date',
        slots: [],
        slot_details: [],
      });
    }

    const isoDay = getIsoWeekday(dateStr);
    const dayRes = await db.query(
      `SELECT is_available, start_time, end_time,
              COALESCE(slot_duration_minutes, 120) AS slot_duration_minutes
       FROM provider_availability
       WHERE provider_id = $1 AND day_of_week = $2`,
      [svc.provider_id, isoDay]
    );

    if (dayRes.rows.length === 0 || !dayRes.rows[0].is_available) {
      return res.json({
        success: true,
        date: dateStr,
        is_available: false,
        availability_summary: svc.availability_summary || 'No working hours configured for this day',
        slots: [],
        slot_details: [],
      });
    }

    const day = dayRes.rows[0];
    const generatedSlots = generateSlotsForWindow(day.start_time, day.end_time, day.slot_duration_minutes);

    const bookedRes = await db.query(
      `SELECT preferred_time
       FROM bookings
       WHERE provider_id = $1
         AND booking_date = $2
         AND status IN ('Pending', 'Accepted', 'In Progress')`,
      [svc.provider_id, dateStr]
    );
    const booked = new Set(bookedRes.rows.map((r) => normalizeSlotLabel(r.preferred_time)));

    const slotDetails = generatedSlots.map((slot) => {
      const normalized = normalizeSlotLabel(slot);
      if (booked.has(normalized)) {
        return { time: slot, available: false, reason: 'booked' };
      }
      if (isSlotInPastForDate(dateStr, slot, localNow)) {
        return { time: slot, available: false, reason: 'elapsed' };
      }
      return { time: slot, available: true, reason: 'open' };
    });
    const slots = slotDetails.filter((item) => item.available).map((item) => item.time);

    return res.json({
      success: true,
      date: dateStr,
      is_available: slots.length > 0,
      slot_duration_minutes: Number(day.slot_duration_minutes || 120),
      availability_summary:
        slots.length > 0
          ? (svc.availability_summary || `${day.start_time} - ${day.end_time}`)
          : 'No available slots for the selected date',
      slots,
      slot_details: slotDetails,
    });
  } catch (err) {
    console.error('[Customer] Availability error:', err);
    return res.status(500).json({ success: false, message: 'Failed to check service availability.' });
  }
});

router.get('/services/:id/availability/calendar', async (req, res) => {
  try {
    const localNow = getLocalNow();
    const monthStr = String(req.query.month || localNow.dateStr.slice(0, 7)).trim();
    if (!/^\d{4}-\d{2}$/.test(monthStr)) {
      return res.status(400).json({ success: false, message: 'Invalid month format (YYYY-MM).' });
    }
    const [yearNum, monthNum] = monthStr.split('-').map(Number);
    if (monthNum < 1 || monthNum > 12) {
      return res.status(400).json({ success: false, message: 'Invalid month value.' });
    }

    const serviceRes = await db.query(
      `SELECT s.id, s.provider_id, s.is_active,
              c.is_active AS category_is_active,
              u.is_active AS provider_is_active,
              COALESCE(pp.is_accepting_bookings, TRUE) AS is_accepting_bookings,
              (pp.verification_status = 'verified' OR u.is_verified = TRUE) AS provider_verified
       FROM services s
       JOIN users u ON u.id = s.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = u.id
       JOIN categories c ON c.id = s.category_id
       WHERE s.id = $1`,
      [req.params.id]
    );
    if (serviceRes.rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Service not found.' });
    }

    const svc = serviceRes.rows[0];
    const publiclyBookable =
      svc.is_active &&
      svc.category_is_active &&
      svc.provider_is_active &&
      svc.provider_verified &&
      svc.is_accepting_bookings;

    const daysInMonth = new Date(Date.UTC(yearNum, monthNum, 0)).getUTCDate();
    const startDate = `${monthStr}-01`;
    const endDate = `${monthStr}-${String(daysInMonth).padStart(2, '0')}`;

    const [weekRes, blockedRes, bookingsRes] = await Promise.all([
      db.query(
        `SELECT day_of_week, is_available, start_time, end_time,
                COALESCE(slot_duration_minutes, 120) AS slot_duration_minutes
         FROM provider_availability
         WHERE provider_id = $1`,
        [svc.provider_id]
      ),
      db.query(
        `SELECT to_char(unavailable_date, 'YYYY-MM-DD') AS date_str
         FROM provider_unavailable_dates
         WHERE provider_id = $1
           AND unavailable_date BETWEEN $2 AND $3`,
        [svc.provider_id, startDate, endDate]
      ),
      db.query(
        `SELECT to_char(booking_date, 'YYYY-MM-DD') AS date_str, preferred_time
         FROM bookings
         WHERE provider_id = $1
           AND booking_date BETWEEN $2 AND $3
           AND status IN ('Pending', 'Accepted', 'In Progress')`,
        [svc.provider_id, startDate, endDate]
      ),
    ]);

    const dayMap = new Map();
    for (const row of weekRes.rows) {
      dayMap.set(Number(row.day_of_week), row);
    }
    const blockedSet = new Set(blockedRes.rows.map((r) => r.date_str));
    const bookedByDate = new Map();
    for (const row of bookingsRes.rows) {
      if (!bookedByDate.has(row.date_str)) bookedByDate.set(row.date_str, new Set());
      bookedByDate.get(row.date_str).add(normalizeSlotLabel(row.preferred_time));
    }

    const days = [];
    for (let d = 1; d <= daysInMonth; d += 1) {
      const dateStr = `${monthStr}-${String(d).padStart(2, '0')}`;
      if (!publiclyBookable) {
        days.push({ date: dateStr, status: 'unavailable', available_slots_count: 0 });
        continue;
      }
      if (dateStr < localNow.dateStr) {
        days.push({ date: dateStr, status: 'past', available_slots_count: 0 });
        continue;
      }
      if (blockedSet.has(dateStr)) {
        days.push({ date: dateStr, status: 'blocked', available_slots_count: 0 });
        continue;
      }
      const isoDay = getIsoWeekday(dateStr);
      const dayCfg = dayMap.get(isoDay);
      if (!dayCfg || !dayCfg.is_available) {
        days.push({ date: dateStr, status: 'off_day', available_slots_count: 0 });
        continue;
      }
      const generated = generateSlotsForWindow(
        dayCfg.start_time,
        dayCfg.end_time,
        dayCfg.slot_duration_minutes
      );
      const bookedSet = bookedByDate.get(dateStr) || new Set();
      const openCount = generated.filter(
        (slot) => !bookedSet.has(normalizeSlotLabel(slot)) && !isSlotInPastForDate(dateStr, slot, localNow)
      ).length;
      days.push({
        date: dateStr,
        status: openCount > 0 ? 'available' : 'fully_booked',
        available_slots_count: openCount,
      });
    }

    return res.json({
      success: true,
      month: monthStr,
      is_bookable: publiclyBookable,
      days,
    });
  } catch (err) {
    console.error('[Customer] Calendar availability error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load availability calendar.' });
  }
});

router.get('/providers', async (req, res) => {
  try {
    const recommended = req.query.recommended === 'true';
    const verifiedProviderSql = buildVerifiedProviderSql('pp', 'u');
    const { rows } = await db.query(
      `SELECT u.id, u.id AS user_id,
              COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS name,
              COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS business_name,
              COALESCE(pp.avatar_url, u.avatar_url) AS avatar_url,
              pp.bio AS description, pp.specialty, pp.location, pp.latitude, pp.longitude, pp.public_contact,
              pp.years_of_experience, pp.verification_status,
              (pp.verification_status = 'verified' OR u.is_verified = TRUE) AS is_verified,
              pp.average_rating AS rating, pp.completed_jobs, pp.total_reviews AS review_count,
              pp.is_accepting_bookings
       FROM users u
       JOIN provider_profiles pp ON pp.user_id = u.id
       WHERE u.role = 'provider'
         AND u.is_active = TRUE
         AND ${verifiedProviderSql}
         AND COALESCE(pp.is_accepting_bookings, TRUE) = TRUE
       ORDER BY pp.average_rating DESC, pp.completed_jobs DESC, u.created_at DESC
       LIMIT $1`,
      [recommended ? 10 : 30]
    );

    return res.json({
      success: true,
      providers: rows,
    });
  } catch (err) {
    console.error('[Customer] Providers error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load providers.' });
  }
});

router.get('/providers/nearby', authenticateJWT, async (req, res) => {
  try {
    const result = await findNearbyProviders({
      latitude: req.query.latitude ?? req.query.lat,
      longitude: req.query.longitude ?? req.query.lng,
      radiusKm: req.query.radius ?? req.query.radius_km,
      categoryId: req.query.category_id || req.query.categoryId || '',
      search: req.query.search || '',
      limit: req.query.limit,
    });

    return res.json({
      success: true,
      ...result,
    });
  } catch (err) {
    if (err.statusCode) {
      return res.status(err.statusCode).json({ success: false, message: err.message });
    }
    console.error('[Customer] Nearby providers error:', err.message);
    return res.status(500).json({ success: false, message: 'Failed to load nearby providers.' });
  }
});

router.get('/providers/:id', async (req, res) => {
  try {
    const verifiedProviderSql = buildVerifiedProviderSql('pp', 'u');
    const provRes = await db.query(
      `SELECT u.id, u.id AS user_id,
              COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS name,
              COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS business_name,
              COALESCE(pp.avatar_url, u.avatar_url) AS avatar_url,
              pp.bio AS description, pp.specialty, pp.location, pp.latitude, pp.longitude, pp.public_contact,
              pp.years_of_experience, pp.verification_status,
              (pp.verification_status = 'verified' OR u.is_verified = TRUE) AS is_verified,
              pp.average_rating AS rating, pp.completed_jobs, pp.total_reviews AS review_count,
              pp.is_accepting_bookings
       FROM users u
       JOIN provider_profiles pp ON pp.user_id = u.id
       WHERE u.id = $1
         AND u.role = 'provider'
         AND u.is_active = TRUE
         AND ${verifiedProviderSql}`,
      [req.params.id]
    );

    if (provRes.rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Service provider not found.' });
    }

    const servicesRes = await db.query(
      `SELECT s.*, c.name AS category_name,
              COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS provider_name,
              COALESCE(pp.avatar_url, u.avatar_url) AS provider_avatar_url,
              pp.bio AS provider_description,
              pp.specialty AS provider_specialty,
              pp.location AS provider_location,
              (pp.verification_status = 'verified' OR u.is_verified = TRUE) AS provider_verified
       FROM services s
       JOIN users u ON u.id = s.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = u.id
       JOIN categories c ON c.id = s.category_id
       WHERE s.provider_id = $1
         AND s.is_active = TRUE
         AND COALESCE(s.moderation_status, 'approved') IN ('approved', 'flagged')
         AND u.is_active = TRUE
         AND c.is_active = TRUE
         AND ${verifiedProviderSql}
         AND COALESCE(pp.is_accepting_bookings, TRUE) = TRUE
       ORDER BY s.created_at DESC`,
      [req.params.id]
    );

    const reviewsRes = await db.query(
      `SELECT r.id, r.booking_id, r.service_id, s.title AS service_title, r.provider_id,
              u.full_name AS customer_name, r.rating, r.comment, r.created_at
       FROM reviews r
       JOIN users u ON u.id = r.customer_id
       JOIN services s ON s.id = r.service_id
       WHERE r.provider_id = $1
       ORDER BY r.created_at DESC
       LIMIT 20`,
      [req.params.id]
    );

    return res.json({
      success: true,
      provider: provRes.rows[0],
      services: servicesRes.rows.map(formatServiceRow),
      reviews: reviewsRes.rows,
    });
  } catch (err) {
    console.error('[Customer] Provider detail error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load provider profile.' });
  }
});

router.post('/bookings', authenticateJWT, requireRole('customer'), async (req, res) => {
  try {
    const serviceId = String(req.body.service_id || '').trim();
    const bookingDate = String(req.body.booking_date || '').trim();
    const preferredTime = String(req.body.preferred_time || '').trim();
    const location = String(req.body.location || '').trim();
    const notes = String(req.body.notes || '').trim();

    if (!serviceId || !bookingDate || !preferredTime || !location) {
      return res.status(400).json({
        success: false,
        message: 'service_id, booking_date, preferred_time, and location are required.',
      });
    }

    const localNow = getLocalNow();
    assertBookingDateNotPast(bookingDate, localNow.dateStr);
    assertValidSlotFormat(preferredTime);
    if (isSlotInPastForDate(bookingDate, preferredTime, localNow)) {
      return res.status(400).json({
        success: false,
        message: 'Selected time slot has already passed for today.',
      });
    }
    if (location.length < 3 || location.length > 255) {
      return res.status(400).json({ success: false, message: 'Location must be between 3 and 255 characters.' });
    }
    if (notes.length > 2000) {
      return res.status(400).json({ success: false, message: 'Notes must be 2000 characters or less.' });
    }

    const result = await db.withTransaction(async (client) => {
      const svc = await getServiceBookingContext(client, serviceId);
      if (!svc) {
        const err = new Error('Selected service does not exist.');
        err.statusCode = 404;
        throw err;
      }
      if (!isPubliclyVisibleProviderRow(svc) || !svc.is_active || !svc.is_accepting_bookings) {
        const err = new Error('This service is not currently accepting new bookings.');
        err.statusCode = 409;
        throw err;
      }
      if (svc.provider_id === req.user.id) {
        const err = new Error('You cannot book your own service.');
        err.statusCode = 400;
        throw err;
      }

      await assertProviderBookableForSlot(client, {
        providerId: svc.provider_id,
        bookingDate,
        preferredTime,
      });
      await assertNoDuplicateCustomerBooking(client, {
        customerId: req.user.id,
        serviceId: svc.id,
        bookingDate,
        preferredTime,
      });

      const bookingCode = `SL-${Date.now().toString().slice(-6)}`;
      const { rows } = await client.query(
        `INSERT INTO bookings (
           booking_code, customer_id, provider_id, service_id, booking_date, preferred_time,
           location, notes, price, currency, status
         )
         VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, 'Pending')
         RETURNING *`,
        [
          bookingCode,
          req.user.id,
          svc.provider_id,
          svc.id,
          bookingDate,
          preferredTime,
          location,
          notes,
          svc.price,
          svc.currency || 'ETB',
        ]
      );

      const booking = rows[0];
      await client.query(
        `INSERT INTO booking_status_history (booking_id, status, note, changed_by)
         VALUES ($1, 'Pending', 'Booking created by customer', $2)`,
        [booking.id, req.user.id]
      );

      return { booking, svc };
    });

    createAndSendNotification({
      userId: result.svc.provider_id,
      title: 'New Booking Request',
      message: `${req.user.full_name} requested "${result.svc.title}" for ${bookingDate} at ${preferredTime}.`,
      type: 'booking_created',
      categoryTag: 'Booking Request',
      referenceId: result.booking.id,
      data: { booking_id: result.booking.id, service_id: result.svc.id },
    }).catch((err) => console.warn('[Notify] Booking created notify failed:', err.message));

    return res.status(201).json({
      success: true,
      message: 'Booking request submitted.',
      booking: formatBookingRow({
        ...result.booking,
        service_title: result.svc.title,
        category_name: result.svc.category_name,
        customer_name: req.user.full_name,
        provider_name: result.svc.provider_name,
        has_review: false,
      }),
    });
  } catch (err) {
    if (err && err.code === '23505') {
      return res.status(409).json({
        success: false,
        message: 'Selected time slot is no longer available.',
      });
    }
    const status = Number(err.statusCode || 500);
    if (status >= 400 && status < 500) {
      return res.status(status).json({ success: false, message: err.message || 'Invalid booking request.' });
    }
    console.error('[Customer] Create booking error:', err);
    return res.status(500).json({ success: false, message: 'Failed to submit booking request.' });
  }
});

router.get('/bookings/my', authenticateJWT, requireRole('customer'), async (req, res) => {
  try {
    const status = String(req.query.status || '').trim();
    const page = Math.max(1, Number(req.query.page || 1));
    const limit = Math.min(Math.max(1, Number(req.query.limit || 20)), 50);
    const offset = (page - 1) * limit;

    const params = [req.user.id];
    let statusCondition = '';
    if (status && status.toLowerCase() !== 'all') {
      params.push(status);
      statusCondition = `AND LOWER(b.status) = LOWER($${params.length})`;
    }

    const countRes = await db.query(
      `SELECT COUNT(*)::int AS total FROM bookings b WHERE b.customer_id = $1 ${statusCondition}`,
      params
    );
    const total = countRes.rows[0]?.total || 0;

    const { rows } = await db.query(
      `SELECT b.*, COALESCE(s.title, sp.title) AS service_title, COALESCE(c.name, 'Package') AS category_name,
              cu.full_name AS customer_name,
              COALESCE(NULLIF(pp.business_name, ''), pu.full_name) AS provider_name,
              EXISTS(SELECT 1 FROM reviews r WHERE r.booking_id = b.id) AS has_review
       FROM bookings b
       LEFT JOIN services s ON s.id = b.service_id
       LEFT JOIN categories c ON c.id = s.category_id
       LEFT JOIN service_packages sp ON sp.id = b.package_id
       JOIN users cu ON cu.id = b.customer_id
       JOIN users pu ON pu.id = b.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = pu.id
       WHERE b.customer_id = $1 ${statusCondition}
       ORDER BY b.created_at DESC
       LIMIT $${params.length + 1} OFFSET $${params.length + 2}`,
      [...params, limit, offset]
    );

    return res.json({
      success: true,
      bookings: rows.map((row) => formatBookingRow(row)),
      pagination: buildPagination(page, limit, total),
    });
  } catch (err) {
    console.error('[Customer] My bookings error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load bookings.' });
  }
});

router.get('/bookings/:id', authenticateJWT, async (req, res) => {
  try {
    const { rows } = await db.query(
      `SELECT b.*, COALESCE(s.title, sp.title) AS service_title, COALESCE(c.name, 'Package') AS category_name,
              cu.full_name AS customer_name,
              COALESCE(NULLIF(pp.business_name, ''), pu.full_name) AS provider_name,
              EXISTS(SELECT 1 FROM reviews r WHERE r.booking_id = b.id) AS has_review
       FROM bookings b
       LEFT JOIN services s ON s.id = b.service_id
       LEFT JOIN categories c ON c.id = s.category_id
       LEFT JOIN service_packages sp ON sp.id = b.package_id
       JOIN users cu ON cu.id = b.customer_id
       JOIN users pu ON pu.id = b.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = pu.id
       WHERE b.id = $1`,
      [req.params.id]
    );

    if (rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Booking not found.' });
    }

    const row = rows[0];
    const isOwner =
      req.user.role === 'admin' ||
      row.customer_id === req.user.id ||
      row.provider_id === req.user.id;
    if (!isOwner) {
      return res.status(403).json({ success: false, message: 'Access denied for this booking.' });
    }

    const [historyRes, evRes, activeCompRes] = await Promise.all([
      db.query(
        `SELECT status, note, created_at
         FROM booking_status_history
         WHERE booking_id = $1
         ORDER BY created_at ASC`,
        [row.id]
      ),
      db.query(
        `SELECT id, file_url, public_id, mime_type, caption, created_at
         FROM booking_completion_evidence
         WHERE booking_id = $1
         ORDER BY created_at DESC`,
        [row.id]
      ),
      db.query(
        `SELECT id FROM complaints
         WHERE booking_id = $1 AND status IN ('Open', 'Under Review')
         LIMIT 1`,
        [row.id]
      ),
    ]);

    const completionEvidence = evRes.rows.map((ev) => ({
      id: ev.id,
      url: getSignedDocumentUrl(ev.public_id, 'image', ev.file_url),
      mime_type: ev.mime_type || '',
      caption: ev.caption || '',
      created_at: ev.created_at,
    }));

    return res.json({
      success: true,
      booking: formatBookingRow(
        {
          ...row,
          completion_evidence: completionEvidence,
          active_complaint_id: activeCompRes.rows[0]?.id || '',
        },
        historyRes.rows
      ),
    });
  } catch (err) {
    console.error('[Customer] Booking detail error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load booking details.' });
  }
});

router.post('/bookings/:id/confirm-completion', authenticateJWT, requireRole('customer'), async (req, res) => {
  try {
    const updated = await db.withTransaction(async (client) => {
      const { rows } = await client.query(
        `SELECT b.*, COALESCE(s.title, sp.title) AS service_title, COALESCE(c.name, 'Package') AS category_name,
                cu.full_name AS customer_name,
                COALESCE(NULLIF(pp.business_name, ''), pu.full_name) AS provider_name
         FROM bookings b
         LEFT JOIN services s ON s.id = b.service_id
         LEFT JOIN categories c ON c.id = s.category_id
         LEFT JOIN service_packages sp ON sp.id = b.package_id
         JOIN users cu ON cu.id = b.customer_id
         JOIN users pu ON pu.id = b.provider_id
         LEFT JOIN provider_profiles pp ON pp.user_id = pu.id
         WHERE b.id = $1
         FOR UPDATE OF b`,
        [req.params.id]
      );
      if (rows.length === 0) {
        const err = new Error('Booking not found.');
        err.statusCode = 404;
        throw err;
      }
      const existing = rows[0];
      if (existing.customer_id !== req.user.id) {
        const err = new Error('You do not own this booking.');
        err.statusCode = 403;
        throw err;
      }
      if (existing.status !== 'Completed') {
        const err = new Error('Only Completed bookings can be confirmed.');
        err.statusCode = 409;
        throw err;
      }
      if (existing.quality_status !== 'awaiting_confirmation') {
        const err = new Error('Completion has already been confirmed or is under dispute.');
        err.statusCode = 409;
        throw err;
      }

      const upd = await client.query(
        `UPDATE bookings
         SET quality_status = 'confirmed', customer_confirmed_at = NOW(), updated_at = NOW()
         WHERE id = $1
         RETURNING *`,
        [existing.id]
      );
      await client.query(
        `INSERT INTO booking_status_history (booking_id, status, note, changed_by)
         VALUES ($1, 'Completed', 'Customer confirmed service completion', $2)`,
        [existing.id, req.user.id]
      );
      return { row: upd.rows[0], existing };
    });

    createAndSendNotification({
      userId: updated.existing.provider_id,
      title: 'Completion Confirmed',
      message: `${updated.existing.customer_name} confirmed completion for "${updated.existing.service_title}".`,
      type: 'booking_completion_confirmed',
      categoryTag: 'Quality Confirmed',
      referenceId: updated.existing.id,
      data: { booking_id: updated.existing.id },
    }).catch((err) => console.warn('[Notify] Completion confirm notify failed:', err.message));

    return res.json({
      success: true,
      message: 'Service completion confirmed.',
      booking: formatBookingRow({
        ...updated.row,
        service_title: updated.existing.service_title,
        category_name: updated.existing.category_name,
        customer_name: updated.existing.customer_name,
        provider_name: updated.existing.provider_name,
        has_review: false,
      }),
    });
  } catch (err) {
    const status = Number(err.statusCode || 500);
    if (status >= 400 && status < 500) {
      return res.status(status).json({ success: false, message: err.message });
    }
    console.error('[Customer] Confirm completion error:', err);
    return res.status(500).json({ success: false, message: 'Failed to confirm service completion.' });
  }
});

router.get('/bookings/:id/evidence/:evidenceId/access', authenticateJWT, async (req, res) => {
  try {
    const { rows } = await db.query(
      `SELECT e.id, e.file_url, e.public_id, e.caption, b.customer_id, b.provider_id
       FROM booking_completion_evidence e
       JOIN bookings b ON b.id = e.booking_id
       WHERE e.id = $1 AND e.booking_id = $2`,
      [req.params.evidenceId, req.params.id]
    );
    if (rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Evidence not found.' });
    }
    const row = rows[0];
    const allowed = req.user.role === 'admin' || row.customer_id === req.user.id || row.provider_id === req.user.id;
    if (!allowed) {
      return res.status(403).json({ success: false, message: 'Access denied for this evidence.' });
    }
    return res.json({
      success: true,
      access_url: getSignedDocumentUrl(row.public_id, 'image', row.file_url),
      caption: row.caption || '',
    });
  } catch (err) {
    console.error('[Booking] Evidence access error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load evidence URL.' });
  }
});

router.patch('/bookings/:id/cancel', authenticateJWT, requireRole('customer'), async (req, res) => {
  try {
    const reason = String(req.body?.reason || 'Cancelled by customer').trim();

    const { rows } = await db.query(
      `SELECT b.*, COALESCE(s.title, sp.title) AS service_title, COALESCE(c.name, 'Package') AS category_name,
              cu.full_name AS customer_name,
              COALESCE(NULLIF(pp.business_name, ''), pu.full_name) AS provider_name
       FROM bookings b
       LEFT JOIN services s ON s.id = b.service_id
       LEFT JOIN categories c ON c.id = s.category_id
       LEFT JOIN service_packages sp ON sp.id = b.package_id
       JOIN users cu ON cu.id = b.customer_id
       JOIN users pu ON pu.id = b.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = pu.id
       WHERE b.id = $1`,
      [req.params.id]
    );

    if (rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Booking not found.' });
    }
    const existing = rows[0];
    if (existing.customer_id !== req.user.id) {
      return res.status(403).json({ success: false, message: 'You cannot cancel another user booking.' });
    }
    try {
      assertCancellationAllowed(existing, { role: 'customer' });
    } catch (policyErr) {
      return res.status(policyErr.statusCode || 409).json({
        success: false,
        message: policyErr.message,
      });
    }

    const updated = await db.withTransaction(async (client) => {
      const updRes = await client.query(
        `UPDATE bookings
         SET status = 'Cancelled', cancellation_reason = $1, updated_at = NOW()
         WHERE id = $2
         RETURNING *`,
        [reason, existing.id]
      );
      await client.query(
        `INSERT INTO booking_status_history (booking_id, status, note, changed_by)
         VALUES ($1, 'Cancelled', $2, $3)`,
        [existing.id, reason, req.user.id]
      );
      return updRes.rows[0];
    });

    createAndSendNotification({
      userId: existing.provider_id,
      title: 'Booking Cancelled',
      message: `${req.user.full_name} cancelled booking for "${existing.service_title}".`,
      type: 'booking_cancelled',
      categoryTag: 'Booking Cancelled',
      referenceId: existing.id,
      data: { booking_id: existing.id },
    }).catch((err) => console.warn('[Notify] Booking cancel notify failed:', err.message));

    return res.json({
      success: true,
      message: 'Booking cancelled.',
      booking: formatBookingRow({
        ...updated,
        service_title: existing.service_title,
        category_name: existing.category_name,
        customer_name: existing.customer_name,
        provider_name: existing.provider_name,
        has_review: false,
      }),
    });
  } catch (err) {
    console.error('[Customer] Cancel booking error:', err);
    return res.status(500).json({ success: false, message: 'Failed to cancel booking.' });
  }
});

router.patch('/bookings/:id/reschedule', authenticateJWT, async (req, res) => {
  try {
    const bookingDate = String(req.body?.booking_date || '').trim();
    const preferredTime = String(req.body?.preferred_time || '').trim();
    const reason = String(req.body?.reason || '').trim();

    if (!bookingDate || !preferredTime) {
      return res.status(400).json({
        success: false,
        message: 'booking_date and preferred_time are required.',
      });
    }

    const localNow = getLocalNow();
    assertBookingDateNotPast(bookingDate, localNow.dateStr);
    assertValidSlotFormat(preferredTime);
    if (isSlotInPastForDate(bookingDate, preferredTime, localNow)) {
      return res.status(400).json({
        success: false,
        message: 'Selected time slot has already passed for today.',
      });
    }

    const { rows } = await db.query(
      `SELECT b.*, COALESCE(s.title, sp.title) AS service_title, COALESCE(c.name, 'Package') AS category_name,
              cu.full_name AS customer_name,
              COALESCE(NULLIF(pp.business_name, ''), pu.full_name) AS provider_name
       FROM bookings b
       LEFT JOIN services s ON s.id = b.service_id
       LEFT JOIN categories c ON c.id = s.category_id
       LEFT JOIN service_packages sp ON sp.id = b.package_id
       JOIN users cu ON cu.id = b.customer_id
       JOIN users pu ON pu.id = b.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = pu.id
       WHERE b.id = $1`,
      [req.params.id]
    );
    if (rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Booking not found.' });
    }

    const existing = rows[0];
    const isCustomerOwner = req.user.role === 'customer' && existing.customer_id === req.user.id;
    const isProviderOwner = req.user.role === 'provider' && existing.provider_id === req.user.id;
    if (!isCustomerOwner && !isProviderOwner) {
      return res.status(403).json({ success: false, message: 'You do not own this booking.' });
    }
    if (!['Pending', 'Accepted'].includes(existing.status)) {
      return res.status(409).json({
        success: false,
        message: `Booking in status "${existing.status}" cannot be rescheduled.`,
      });
    }

    const prevDate =
      existing.booking_date instanceof Date
        ? existing.booking_date.toISOString().slice(0, 10)
        : String(existing.booking_date || '').slice(0, 10);
    const prevTime = String(existing.preferred_time || '').trim();
    if (prevDate === bookingDate && normalizeSlotLabel(prevTime) === normalizeSlotLabel(preferredTime)) {
      return res.status(400).json({
        success: false,
        message: 'Please select a different date or time slot to reschedule.',
      });
    }

    const updated = await db.withTransaction(async (client) => {
      await assertProviderBookableForSlot(client, {
        providerId: existing.provider_id,
        bookingDate,
        preferredTime,
        excludeBookingId: existing.id,
      });
      await assertNoDuplicateCustomerBooking(client, {
        customerId: existing.customer_id,
        serviceId: existing.service_id,
        bookingDate,
        preferredTime,
        excludeBookingId: existing.id,
      });

      const updRes = await client.query(
        `UPDATE bookings
         SET booking_date = $1,
             preferred_time = $2,
             rescheduled_from_date = $3,
             rescheduled_from_time = $4,
             updated_at = NOW()
         WHERE id = $5
         RETURNING *`,
        [bookingDate, preferredTime, prevDate, prevTime, existing.id]
      );

      const historyNote = reason
        ? `Rescheduled from ${prevDate} ${prevTime} to ${bookingDate} ${preferredTime} (${reason})`
        : `Rescheduled from ${prevDate} ${prevTime} to ${bookingDate} ${preferredTime}`;
      await client.query(
        `INSERT INTO booking_status_history (booking_id, status, note, changed_by)
         VALUES ($1, $2, $3, $4)`,
        [existing.id, existing.status, historyNote, req.user.id]
      );
      return updRes.rows[0];
    });

    const recipientId = isCustomerOwner ? existing.provider_id : existing.customer_id;
    const actorName = isCustomerOwner ? existing.customer_name : existing.provider_name;
    createAndSendNotification({
      userId: recipientId,
      title: 'Booking Rescheduled',
      message: `${actorName} rescheduled "${existing.service_title}" to ${bookingDate} at ${preferredTime}.`,
      type: 'booking_rescheduled',
      categoryTag: 'Booking Rescheduled',
      referenceId: existing.id,
      data: { booking_id: existing.id },
    }).catch((err) => console.warn('[Notify] Reschedule notify failed:', err.message));

    return res.json({
      success: true,
      message: 'Booking rescheduled.',
      booking: formatBookingRow({
        ...updated,
        service_title: existing.service_title,
        category_name: existing.category_name,
        customer_name: existing.customer_name,
        provider_name: existing.provider_name,
        has_review: false,
      }),
    });
  } catch (err) {
    if (err && err.code === '23505') {
      return res.status(409).json({
        success: false,
        message: 'Selected time slot is no longer available.',
      });
    }
    const status = Number(err.statusCode || 500);
    if (status >= 400 && status < 500) {
      return res.status(status).json({ success: false, message: err.message || 'Invalid reschedule request.' });
    }
    console.error('[Customer] Reschedule booking error:', err);
    return res.status(500).json({ success: false, message: 'Failed to reschedule booking.' });
  }
});

router.get('/reviews', async (req, res) => {
  try {
    const serviceId = String(req.query.service_id || '').trim();
    const providerId = String(req.query.provider_id || '').trim();
    const page = Math.max(1, Number(req.query.page || 1));
    const limit = Math.min(Math.max(1, Number(req.query.limit || 20)), 50);
    const offset = (page - 1) * limit;

    const conditions = [];
    const params = [];
    if (serviceId) {
      params.push(serviceId);
      conditions.push(`r.service_id = $${params.length}`);
    }
    if (providerId) {
      params.push(providerId);
      conditions.push(`r.provider_id = $${params.length}`);
    }
    const whereClause = conditions.length > 0 ? `WHERE ${conditions.join(' AND ')}` : '';

    const aggRes = await db.query(
      `SELECT COUNT(*)::int AS total_reviews,
              COALESCE(ROUND(AVG(r.rating)::numeric, 2), 0)::float AS average_rating
       FROM reviews r
       ${whereClause}`,
      params
    );

    const { rows } = await db.query(
      `SELECT r.id, r.booking_id, r.service_id, s.title AS service_title, r.provider_id,
              u.full_name AS customer_name, r.rating, r.comment, r.created_at
       FROM reviews r
       JOIN users u ON u.id = r.customer_id
       JOIN services s ON s.id = r.service_id
       ${whereClause}
       ORDER BY r.created_at DESC
       LIMIT $${params.length + 1} OFFSET $${params.length + 2}`,
      [...params, limit, offset]
    );

    return res.json({
      success: true,
      reviews: rows,
      average_rating: aggRes.rows[0]?.average_rating || 0,
      total_reviews: aggRes.rows[0]?.total_reviews || 0,
    });
  } catch (err) {
    console.error('[Customer] Reviews list error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load reviews.' });
  }
});

router.post('/reviews', authenticateJWT, requireRole('customer'), async (req, res) => {
  try {
    const bookingId = String(req.body.booking_id || '').trim();
    const rating = Number(req.body.rating);
    const comment = String(req.body.comment || '').trim();

    if (!bookingId || !Number.isInteger(rating) || rating < 1 || rating > 5) {
      return res.status(400).json({
        success: false,
        message: 'booking_id and an integer rating between 1 and 5 are required.',
      });
    }

    const bookingRes = await db.query(
      `SELECT b.*, COALESCE(s.title, sp.title) AS service_title
       FROM bookings b
       LEFT JOIN services s ON s.id = b.service_id
       LEFT JOIN service_packages sp ON sp.id = b.package_id
       WHERE b.id = $1`,
      [bookingId]
    );
    if (bookingRes.rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Booking not found.' });
    }
    const booking = bookingRes.rows[0];
    if (booking.customer_id !== req.user.id) {
      return res.status(403).json({ success: false, message: 'You can only review your own bookings.' });
    }
    if (booking.status !== 'Completed') {
      return res.status(409).json({
        success: false,
        message: 'Only completed bookings can be reviewed.',
      });
    }

    const dupRes = await db.query('SELECT id FROM reviews WHERE booking_id = $1', [booking.id]);
    if (dupRes.rows.length > 0) {
      return res.status(409).json({
        success: false,
        message: 'You have already submitted a review for this booking.',
      });
    }

    const createdReview = await db.withTransaction(async (client) => {
      const { rows } = await client.query(
        `INSERT INTO reviews (booking_id, service_id, package_id, provider_id, customer_id, rating, comment)
         VALUES ($1, $2, $3, $4, $5, $6, $7)
         RETURNING *`,
        [booking.id, booking.service_id, booking.package_id || null, booking.provider_id, req.user.id, rating, comment]
      );

      if (booking.service_id) {
        await client.query(
          `UPDATE services
           SET rating = sub.avg_rating, review_count = sub.cnt, updated_at = NOW()
           FROM (
             SELECT COALESCE(ROUND(AVG(rating)::numeric, 2), 0) AS avg_rating, COUNT(*)::int AS cnt
             FROM reviews WHERE service_id = $1
           ) sub
           WHERE id = $1`,
          [booking.service_id]
        );
      }

      await client.query(
        `UPDATE provider_profiles
         SET average_rating = sub.avg_rating, total_reviews = sub.cnt, updated_at = NOW()
         FROM (
           SELECT COALESCE(ROUND(AVG(rating)::numeric, 2), 0) AS avg_rating, COUNT(*)::int AS cnt
           FROM reviews WHERE provider_id = $1
         ) sub
         WHERE user_id = $1`,
        [booking.provider_id]
      );

      return rows[0];
    });

    createAndSendNotification({
      userId: booking.provider_id,
      title: 'New Customer Review',
      message: `${req.user.full_name} rated "${booking.service_title}" ${rating}/5 stars.`,
      type: 'review_received',
      categoryTag: 'Review',
      referenceId: booking.id,
      data: { booking_id: booking.id, service_id: booking.service_id },
    }).catch((err) => console.warn('[Notify] Review notify failed:', err.message));

    return res.status(201).json({
      success: true,
      message: 'Thank you for your review.',
      review: {
        ...createdReview,
        service_title: booking.service_title,
        customer_name: req.user.full_name,
      },
    });
  } catch (err) {
    console.error('[Customer] Submit review error:', err);
    return res.status(500).json({ success: false, message: 'Failed to submit review.' });
  }
});

module.exports = {
  router,
  formatServiceRow,
  formatBookingRow,
  buildPagination,
};
