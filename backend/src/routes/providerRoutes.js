const express = require('express');
const db = require('../config/db');
const { authenticateJWT, requireRole } = require('../middleware/auth');
const { createAndSendNotification, notifyAllAdmins } = require('../services/notificationService');
const { deleteCloudinaryAssetIfChanged, getSignedDocumentUrl } = require('../services/mediaService');
const { formatServiceRow, formatBookingRow, buildPagination } = require('./customerRoutes');
const { serializeUser } = require('./authRoutes');
const {
  VALID_SLOT_DURATIONS,
  assertCancellationAllowed,
  getIsoWeekday,
  isProviderVerified,
} = require('../utils/bookingValidation');
const { updateProviderLocation } = require('../services/locationService');
const { getProviderAnalytics } = require('../services/analyticsService');

const router = express.Router();

async function getProviderVerificationState(userId) {
  const { rows } = await db.query(
    `SELECT u.is_active, u.is_verified, pp.verification_status
     FROM users u
     LEFT JOIN provider_profiles pp ON pp.user_id = u.id
     WHERE u.id = $1`,
    [userId]
  );
  return rows[0] || null;
}

async function ensureProviderCanPublish(userId) {
  const state = await getProviderVerificationState(userId);
  if (!state) {
    const err = new Error('Provider profile not found.');
    err.statusCode = 404;
    throw err;
  }
  if (!state.is_active) {
    const err = new Error('Your account is not active.');
    err.statusCode = 403;
    throw err;
  }
  if (!isProviderVerified({ verification_status: state.verification_status, user_is_verified: state.is_verified })) {
    const err = new Error('Only verified and active providers can publish public service listings.');
    err.statusCode = 403;
    throw err;
  }
  return state;
}

router.use(authenticateJWT, requireRole('provider'));

async function getFullProviderProfile(userId) {
  const { rows } = await db.query(
    `SELECT u.id, u.id AS user_id, u.full_name, u.email, u.phone,
            COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS business_name,
            COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS name,
            COALESCE(pp.avatar_url, u.avatar_url) AS avatar_url,
            COALESCE(pp.avatar_public_id, u.avatar_public_id) AS avatar_public_id,
            pp.bio AS description, pp.specialty, pp.location, pp.latitude, pp.longitude, pp.public_contact,
            pp.years_of_experience, pp.verification_status, pp.rejection_reason,
            (pp.verification_status = 'verified' OR u.is_verified = TRUE) AS is_verified,
            pp.is_accepting_bookings, pp.average_rating, pp.average_rating AS rating,
            pp.completed_jobs, pp.total_reviews, pp.total_reviews AS review_count,
            u.created_at
     FROM users u
     JOIN provider_profiles pp ON pp.user_id = u.id
     WHERE u.id = $1`,
    [userId]
  );
  return rows[0] || null;
}

router.get('/dashboard', async (req, res) => {
  try {
    const provider = await getFullProviderProfile(req.user.id);
    if (!provider) {
      return res.status(404).json({ success: false, message: 'Provider profile not found.' });
    }

    const statsRes = await db.query(
      `SELECT
         (SELECT COUNT(*)::int FROM services WHERE provider_id = $1) AS total_services,
         (SELECT COUNT(*)::int FROM bookings WHERE provider_id = $1 AND status = 'Pending') AS pending_bookings,
         (SELECT COUNT(*)::int FROM bookings WHERE provider_id = $1 AND status = 'Accepted') AS accepted_bookings,
         (SELECT COUNT(*)::int FROM bookings WHERE provider_id = $1 AND status = 'Completed') AS completed_bookings,
         (SELECT COUNT(*)::int FROM notifications WHERE user_id = $1 AND is_read = FALSE) AS unread_notifications`,
      [req.user.id]
    );
    const s = statsRes.rows[0];

    const recentRes = await db.query(
      `SELECT b.*, COALESCE(sv.title, sp.title) AS service_title, COALESCE(c.name, 'Package') AS category_name,
              cu.full_name AS customer_name,
              COALESCE(NULLIF(pp.business_name, ''), pu.full_name) AS provider_name,
              EXISTS(SELECT 1 FROM reviews r WHERE r.booking_id = b.id) AS has_review
       FROM bookings b
       LEFT JOIN services sv ON sv.id = b.service_id
       LEFT JOIN categories c ON c.id = sv.category_id
       LEFT JOIN service_packages sp ON sp.id = b.package_id
       JOIN users cu ON cu.id = b.customer_id
       JOIN users pu ON pu.id = b.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = pu.id
       WHERE b.provider_id = $1
       ORDER BY b.created_at DESC
       LIMIT 5`,
      [req.user.id]
    );

    return res.json({
      success: true,
      provider,
      stats: {
        total_services: s.total_services,
        pending_bookings: s.pending_bookings,
        accepted_bookings: s.accepted_bookings,
        completed_bookings: s.completed_bookings,
        total_reviews: Number(provider.total_reviews || 0),
        average_rating: Number(provider.average_rating || 0),
      },
      recent_bookings: recentRes.rows.map((row) => formatBookingRow(row)),
      unread_notifications: s.unread_notifications,
    });
  } catch (err) {
    console.error('[Provider] Dashboard error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load provider dashboard.' });
  }
});

router.get('/analytics', async (req, res) => {
  try {
    const analytics = await getProviderAnalytics(req.user.id, req.query || {});
    return res.json({
      success: true,
      analytics,
    });
  } catch (err) {
    const status = Number(err.statusCode || 500);
    if (status >= 400 && status < 500) {
      return res.status(status).json({ success: false, message: err.message });
    }
    console.error('[Provider] Analytics error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load provider analytics.' });
  }
});

router.put('/location', async (req, res) => {
  try {
    const body = req.body && typeof req.body === 'object' ? req.body : {};
    const updated = await updateProviderLocation({
      providerId: req.user.id,
      latitude: body.latitude,
      longitude: body.longitude,
      location: body.location,
    });

    return res.json({
      success: true,
      message: 'Service location updated successfully.',
      ...updated,
    });
  } catch (err) {
    if (err.statusCode) {
      return res.status(err.statusCode).json({ success: false, message: err.message });
    }
    console.error('[Provider] Update location error:', err.message);
    return res.status(500).json({ success: false, message: 'Failed to update service location.' });
  }
});

router.get('/profile', async (req, res) => {
  try {
    const provider = await getFullProviderProfile(req.user.id);
    if (!provider) {
      return res.status(404).json({ success: false, message: 'Provider profile not found.' });
    }
    return res.json({
      success: true,
      provider,
      user: serializeUser(req.user),
    });
  } catch (err) {
    console.error('[Provider] Profile get error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load provider profile.' });
  }
});

router.put('/profile', async (req, res) => {
  try {
    const fullName = String(req.body.full_name || req.user.full_name).trim();
    const businessName = String(req.body.business_name || fullName).trim();
    const phone = String(req.body.phone || req.user.phone || '').trim();
    const email = String(req.body.email || req.user.email).trim().toLowerCase();
    const description = String(req.body.description || '').trim();
    const location = String(req.body.location || '').trim();
    const specialty = String(req.body.specialty || '').trim();
    const years = Math.max(0, Number(req.body.years_of_experience || 0));
    const avatarUrl =
      req.body.avatar_url !== undefined ? String(req.body.avatar_url || '').trim() : null;
    const avatarPublicId =
      req.body.avatar_public_id !== undefined
        ? String(req.body.avatar_public_id || '').trim()
        : null;

    if (fullName.length < 2 || businessName.length < 2) {
      return res.status(400).json({
        success: false,
        message: 'Full name and business name are required.',
      });
    }

    const existingProv = await getFullProviderProfile(req.user.id);
    const oldAvatarPublicId = existingProv?.avatar_public_id || '';

    const updatedUser = await db.withTransaction(async (client) => {
      const userRes = await client.query(
        `UPDATE users
         SET full_name = $1, phone = $2, email = $3,
             avatar_url = COALESCE(NULLIF($4, ''), avatar_url),
             avatar_public_id = COALESCE(NULLIF($5, ''), avatar_public_id),
             updated_at = NOW()
         WHERE id = $6
         RETURNING id, full_name, email, phone, role, avatar_url, avatar_public_id, is_verified, is_active, created_at`,
        [fullName, phone, email, avatarUrl || '', avatarPublicId || '', req.user.id]
      );

      await client.query(
        `UPDATE provider_profiles
         SET business_name = $1,
             bio = $2,
             location = $3,
             specialty = $4,
             years_of_experience = $5,
             public_contact = $6,
             avatar_url = COALESCE(NULLIF($7, ''), avatar_url),
             avatar_public_id = COALESCE(NULLIF($8, ''), avatar_public_id),
             updated_at = NOW()
         WHERE user_id = $9`,
        [
          businessName,
          description,
          location,
          specialty,
          years,
          phone,
          avatarUrl || '',
          avatarPublicId || '',
          req.user.id,
        ]
      );

      return userRes.rows[0];
    });

    if (oldAvatarPublicId && avatarPublicId && oldAvatarPublicId !== avatarPublicId) {
      await deleteCloudinaryAssetIfChanged(oldAvatarPublicId, avatarPublicId);
    }

    const provider = await getFullProviderProfile(req.user.id);
    return res.json({
      success: true,
      message: 'Profile updated successfully.',
      provider,
      user: serializeUser(updatedUser),
    });
  } catch (err) {
    console.error('[Provider] Profile update error:', err);
    return res.status(500).json({ success: false, message: 'Failed to update provider profile.' });
  }
});

router.get('/services', async (req, res) => {
  try {
    const page = Math.max(1, Number(req.query.page || 1));
    const limit = Math.min(Math.max(1, Number(req.query.limit || 20)), 50);
    const offset = (page - 1) * limit;

    const countRes = await db.query(
      'SELECT COUNT(*)::int AS total FROM services WHERE provider_id = $1',
      [req.user.id]
    );
    const total = countRes.rows[0]?.total || 0;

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
       WHERE s.provider_id = $1
       ORDER BY s.created_at DESC
       LIMIT $2 OFFSET $3`,
      [req.user.id, limit, offset]
    );

    return res.json({
      success: true,
      services: rows.map(formatServiceRow),
      pagination: buildPagination(page, limit, total),
    });
  } catch (err) {
    console.error('[Provider] Services list error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load provider services.' });
  }
});

router.post('/services', async (req, res) => {
  try {
    const title = String(req.body.title || '').trim();
    const categoryId = String(req.body.category_id || '').trim();
    const description = String(req.body.description || '').trim();
    const price = Number(req.body.price);
    const currency = String(req.body.currency || 'ETB').trim().toUpperCase();
    const priceUnit = String(req.body.price_unit || '/ visit').trim();
    const imageUrl = String(req.body.image_url || '').trim();
    const imagePublicId = String(req.body.image_public_id || '').trim();
    const availabilitySummary = String(req.body.availability_summary || '').trim();
    const isActive = req.body.is_active !== false;

    if (title.length < 3 || !categoryId || !Number.isFinite(price) || price <= 0 || price > 100000000) {
      return res.status(400).json({
        success: false,
        message: 'Valid title, category_id, and positive price are required.',
      });
    }
    if (currency !== 'ETB' && currency !== 'USD') {
      return res.status(400).json({
        success: false,
        message: 'Currency must be ETB or USD.',
      });
    }

    const provState = await getProviderVerificationState(req.user.id);
    if (!provState) {
      return res.status(404).json({ success: false, message: 'Provider profile not found.' });
    }
    if (!provState.is_active) {
      return res.status(403).json({ success: false, message: 'Your account is not active.' });
    }

    const catCheck = await db.query('SELECT id, name FROM categories WHERE id = $1', [categoryId]);
    if (catCheck.rows.length === 0) {
      return res.status(400).json({ success: false, message: 'Selected category does not exist.' });
    }

    const dupCheck = await db.query(
      `SELECT id FROM services
       WHERE provider_id = $1 AND category_id = $2 AND LOWER(TRIM(title)) = LOWER(TRIM($3))`,
      [req.user.id, categoryId, title]
    );
    if (dupCheck.rows.length > 0) {
      return res.status(409).json({
        success: false,
        message: 'You already added a service with this title in this category.',
      });
    }

    const { rows } = await db.query(
      `INSERT INTO services (
         provider_id, category_id, title, description, price, currency, price_unit,
         image_url, image_public_id, availability_summary, is_active
       )
       VALUES ($1, $2, $3, $4, $5, $6, $7, NULLIF($8, ''), NULLIF($9, ''), $10, $11)
       RETURNING *`,
      [
        req.user.id,
        categoryId,
        title,
        description,
        price,
        currency,
        priceUnit,
        imageUrl,
        imagePublicId,
        availabilitySummary,
        isActive,
      ]
    );

    return res.status(201).json({
      success: true,
      message: 'Service created successfully.',
      service: formatServiceRow({
        ...rows[0],
        category_name: catCheck.rows[0].name,
        provider_name: req.user.full_name,
      }),
    });
  } catch (err) {
    const status = Number(err.statusCode || 500);
    if (status >= 400 && status < 500) {
      return res.status(status).json({ success: false, message: err.message || 'Invalid service request.' });
    }
    console.error('[Provider] Create service error:', err);
    return res.status(500).json({ success: false, message: 'Failed to create service.' });
  }
});

router.put('/services/:id', async (req, res) => {
  try {
    const existingRes = await db.query('SELECT * FROM services WHERE id = $1', [req.params.id]);
    if (existingRes.rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Service not found.' });
    }
    const existing = existingRes.rows[0];
    if (existing.provider_id !== req.user.id) {
      return res.status(403).json({ success: false, message: 'You do not own this service.' });
    }

    const title = String(req.body.title || existing.title).trim();
    const categoryId = String(req.body.category_id || existing.category_id).trim();
    const description =
      req.body.description !== undefined ? String(req.body.description).trim() : existing.description;
    const price = req.body.price !== undefined ? Number(req.body.price) : Number(existing.price);
    const currency =
      req.body.currency !== undefined
        ? String(req.body.currency).trim().toUpperCase()
        : existing.currency || 'ETB';
    const priceUnit = String(req.body.price_unit || existing.price_unit).trim();
    const imageUrl =
      req.body.image_url !== undefined ? String(req.body.image_url || '').trim() : existing.image_url;
    const imagePublicId =
      req.body.image_public_id !== undefined
        ? String(req.body.image_public_id || '').trim()
        : existing.image_public_id;
    const availabilitySummary =
      req.body.availability_summary !== undefined
        ? String(req.body.availability_summary).trim()
        : existing.availability_summary;
    const isActive =
      req.body.is_active !== undefined ? Boolean(req.body.is_active) : existing.is_active;

    if (title.length < 3 || !Number.isFinite(price) || price <= 0 || price > 100000000) {
      return res.status(400).json({
        success: false,
        message: 'Valid title and positive price are required.',
      });
    }
    if (currency !== 'ETB' && currency !== 'USD') {
      return res.status(400).json({
        success: false,
        message: 'Currency must be ETB or USD.',
      });
    }

    if (isActive) {
      try {
        await ensureProviderCanPublish(req.user.id);
      } catch (e) {
        return res.status(e.statusCode || 403).json({ success: false, message: e.message || 'Provider is not allowed to publish services.' });
      }
    }

    const catCheck = await db.query('SELECT id, name FROM categories WHERE id = $1', [categoryId]);
    if (catCheck.rows.length === 0) {
      return res.status(400).json({ success: false, message: 'Selected category does not exist.' });
    }

    const { rows } = await db.query(
      `UPDATE services
       SET title = $1, category_id = $2, description = $3, price = $4, currency = $5, price_unit = $6,
           image_url = NULLIF($7, ''), image_public_id = NULLIF($8, ''),
           availability_summary = $9, is_active = $10, updated_at = NOW()
       WHERE id = $11
       RETURNING *`,
      [
        title,
        categoryId,
        description,
        price,
        currency,
        priceUnit,
        imageUrl || '',
        imagePublicId || '',
        availabilitySummary,
        isActive,
        existing.id,
      ]
    );

    if (existing.image_public_id && imagePublicId && existing.image_public_id !== imagePublicId) {
      await deleteCloudinaryAssetIfChanged(existing.image_public_id, imagePublicId);
    }

    return res.json({
      success: true,
      message: 'Service updated successfully.',
      service: formatServiceRow({
        ...rows[0],
        category_name: catCheck.rows[0].name,
        provider_name: req.user.full_name,
      }),
    });
  } catch (err) {
    const status = Number(err.statusCode || 500);
    if (status >= 400 && status < 500) {
      return res.status(status).json({ success: false, message: err.message || 'Invalid service update.' });
    }
    console.error('[Provider] Update service error:', err);
    return res.status(500).json({ success: false, message: 'Failed to update service.' });
  }
});

router.delete('/services/:id', async (req, res) => {
  try {
    const existingRes = await db.query('SELECT * FROM services WHERE id = $1', [req.params.id]);
    if (existingRes.rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Service not found.' });
    }
    const existing = existingRes.rows[0];
    if (existing.provider_id !== req.user.id) {
      return res.status(403).json({ success: false, message: 'You do not own this service.' });
    }

    const activeBookings = await db.query(
      `SELECT COUNT(*)::int AS cnt
       FROM bookings
       WHERE service_id = $1 AND status IN ('Pending', 'Accepted', 'In Progress')`,
      [existing.id]
    );
    if ((activeBookings.rows[0]?.cnt || 0) > 0) {
      return res.status(409).json({
        success: false,
        message: 'Cannot delete a service with active pending or ongoing bookings.',
      });
    }

    await db.query('DELETE FROM services WHERE id = $1', [existing.id]);
    if (existing.image_public_id) {
      await deleteCloudinaryAssetIfChanged(existing.image_public_id, '');
    }

    return res.json({
      success: true,
      message: 'Service deleted successfully.',
    });
  } catch (err) {
    console.error('[Provider] Delete service error:', err);
    return res.status(500).json({ success: false, message: 'Failed to delete service.' });
  }
});

router.get('/availability', async (req, res) => {
  try {
    const profRes = await db.query(
      'SELECT is_accepting_bookings FROM provider_profiles WHERE user_id = $1',
      [req.user.id]
    );
    const weekRes = await db.query(
      `SELECT day_of_week, day_label, is_available, start_time, end_time,
              COALESCE(slot_duration_minutes, 120) AS slot_duration_minutes
       FROM provider_availability
       WHERE provider_id = $1
       ORDER BY day_of_week ASC`,
      [req.user.id]
    );
    const datesRes = await db.query(
      `SELECT to_char(unavailable_date, 'YYYY-MM-DD') AS date_str
       FROM provider_unavailable_dates
       WHERE provider_id = $1
       ORDER BY unavailable_date ASC`,
      [req.user.id]
    );
    const bookedDatesRes = await db.query(
      `SELECT to_char(booking_date, 'YYYY-MM-DD') AS date_str, COUNT(*)::int AS count
       FROM bookings
       WHERE provider_id = $1
         AND booking_date >= CURRENT_DATE
         AND status IN ('Pending', 'Accepted', 'In Progress')
       GROUP BY booking_date
       ORDER BY booking_date ASC`,
      [req.user.id]
    );

    const activeDays = weekRes.rows.filter((d) => d.is_available).map((d) => d.day_label.slice(0, 3));
    const summary =
      activeDays.length > 0 ? `${activeDays.join(', ')} • Custom hours` : 'Not configured yet';

    return res.json({
      success: true,
      availability: {
        is_accepting_bookings: profRes.rows[0]?.is_accepting_bookings ?? true,
        availability_summary: summary,
        slot_duration_minutes: Number(weekRes.rows[0]?.slot_duration_minutes || 120),
        weekly_schedule: weekRes.rows,
        unavailable_dates: datesRes.rows.map((r) => r.date_str),
        active_booking_dates: bookedDatesRes.rows.map((r) => r.date_str),
      },
    });
  } catch (err) {
    console.error('[Provider] Availability get error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load availability.' });
  }
});

router.put('/availability', async (req, res) => {
  try {
    const accepting = req.body.is_accepting_bookings !== false;
    const weeklySchedule = Array.isArray(req.body.weekly_schedule) ? req.body.weekly_schedule : [];
    const unavailableDates = Array.isArray(req.body.unavailable_dates)
      ? req.body.unavailable_dates
      : [];
    const requestedDuration =
      req.body.slot_duration_minutes !== undefined ? Number(req.body.slot_duration_minutes) : null;
    if (requestedDuration !== null && !VALID_SLOT_DURATIONS.has(requestedDuration)) {
      return res.status(400).json({
        success: false,
        message: 'slot_duration_minutes must be one of 30, 60, 90, 120, or 180.',
      });
    }

    for (const day of weeklySchedule) {
      if (day.is_available && String(day.start_time || '') >= String(day.end_time || '')) {
        return res.status(400).json({
          success: false,
          message: `Start time must be earlier than end time for ${day.day_label || 'day'}.`,
        });
      }
    }

    const cleanUnavailable = new Set(
      unavailableDates
        .map((d) => String(d || '').trim().slice(0, 10))
        .filter((d) => /^\d{4}-\d{2}-\d{2}$/.test(d))
    );
    const disabledWeekdays = new Set(
      weeklySchedule.filter((d) => !d.is_available).map((d) => Number(d.day_of_week))
    );

    const activeBookingsRes = await db.query(
      `SELECT id, booking_code, to_char(booking_date, 'YYYY-MM-DD') AS date_str, preferred_time
       FROM bookings
       WHERE provider_id = $1
         AND booking_date >= CURRENT_DATE
         AND status IN ('Pending', 'Accepted', 'In Progress')`,
      [req.user.id]
    );

    const conflicts = activeBookingsRes.rows.filter((b) => {
      if (cleanUnavailable.has(b.date_str)) return true;
      return disabledWeekdays.has(getIsoWeekday(b.date_str));
    });
    if (conflicts.length > 0) {
      const sample = conflicts
        .slice(0, 3)
        .map((c) => `${c.booking_code || c.id} (${c.date_str} ${c.preferred_time})`)
        .join(', ');
      return res.status(409).json({
        success: false,
        message: `You have active bookings on those dates/days: ${sample}. Reschedule or cancel them first.`,
        conflicting_bookings: conflicts,
      });
    }

    await db.withTransaction(async (client) => {
      await client.query(
        'UPDATE provider_profiles SET is_accepting_bookings = $1, updated_at = NOW() WHERE user_id = $2',
        [accepting, req.user.id]
      );

      for (const day of weeklySchedule) {
        const dayDuration =
          day.slot_duration_minutes !== undefined && VALID_SLOT_DURATIONS.has(Number(day.slot_duration_minutes))
            ? Number(day.slot_duration_minutes)
            : (requestedDuration || 120);
        await client.query(
          `INSERT INTO provider_availability (
             provider_id, day_of_week, day_label, is_available, start_time, end_time, slot_duration_minutes
           )
           VALUES ($1, $2, $3, $4, $5, $6, $7)
           ON CONFLICT (provider_id, day_of_week)
           DO UPDATE SET
             day_label = EXCLUDED.day_label,
             is_available = EXCLUDED.is_available,
             start_time = EXCLUDED.start_time,
             end_time = EXCLUDED.end_time,
             slot_duration_minutes = EXCLUDED.slot_duration_minutes`,
          [
            req.user.id,
            Number(day.day_of_week),
            String(day.day_label || ''),
            Boolean(day.is_available),
            String(day.start_time || '09:00'),
            String(day.end_time || '17:00'),
            dayDuration,
          ]
        );
      }

      await client.query('DELETE FROM provider_unavailable_dates WHERE provider_id = $1', [
        req.user.id,
      ]);
      for (const clean of cleanUnavailable) {
        await client.query(
          `INSERT INTO provider_unavailable_dates (provider_id, unavailable_date)
           VALUES ($1, $2)
           ON CONFLICT DO NOTHING`,
          [req.user.id, clean]
        );
      }
    });

    return res.json({
      success: true,
      message: 'Availability updated.',
      availability: {
        is_accepting_bookings: accepting,
        slot_duration_minutes: requestedDuration || 120,
        weekly_schedule: weeklySchedule,
        unavailable_dates: Array.from(cleanUnavailable),
      },
    });
  } catch (err) {
    console.error('[Provider] Availability update error:', err);
    return res.status(500).json({ success: false, message: 'Failed to update availability.' });
  }
});

router.get('/bookings', async (req, res) => {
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
      `SELECT COUNT(*)::int AS total FROM bookings b WHERE b.provider_id = $1 ${statusCondition}`,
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
       WHERE b.provider_id = $1 ${statusCondition}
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
    console.error('[Provider] Bookings list error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load provider bookings.' });
  }
});

router.get('/bookings/:id', async (req, res) => {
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
    if (rows[0].provider_id !== req.user.id) {
      return res.status(403).json({ success: false, message: 'Access denied for this booking.' });
    }

    const historyRes = await db.query(
      'SELECT status, note, created_at FROM booking_status_history WHERE booking_id = $1 ORDER BY created_at ASC',
      [rows[0].id]
    );

    return res.json({
      success: true,
      booking: formatBookingRow(rows[0], historyRes.rows),
    });
  } catch (err) {
    console.error('[Provider] Booking detail error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load booking details.' });
  }
});

router.patch('/bookings/:id/accept', async (req, res) => {
  try {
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
    if (existing.provider_id !== req.user.id) {
      return res.status(403).json({ success: false, message: 'You do not own this booking.' });
    }
    if (existing.status !== 'Pending') {
      return res.status(409).json({
        success: false,
        message: 'Only Pending bookings can be accepted.',
      });
    }

    const updated = await db.withTransaction(async (client) => {
      const upd = await client.query(
        `UPDATE bookings SET status = 'Accepted', updated_at = NOW() WHERE id = $1 RETURNING *`,
        [existing.id]
      );
      await client.query(
        `INSERT INTO booking_status_history (booking_id, status, note, changed_by)
         VALUES ($1, 'Accepted', 'Booking accepted by service provider', $2)`,
        [existing.id, req.user.id]
      );
      return upd.rows[0];
    });

    createAndSendNotification({
      userId: existing.customer_id,
      title: 'Booking Accepted',
      message: `${existing.provider_name} accepted your booking for "${existing.service_title}".`,
      type: 'booking_accepted',
      categoryTag: 'Booking Accepted',
      referenceId: existing.id,
      data: { booking_id: existing.id },
    }).catch((err) => console.warn('[Notify] Accept notify failed:', err.message));

    return res.json({
      success: true,
      message: 'Booking accepted.',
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
    console.error('[Provider] Accept booking error:', err);
    return res.status(500).json({ success: false, message: 'Failed to accept booking.' });
  }
});

router.patch('/bookings/:id/reject', async (req, res) => {
  try {
    const reason = String(req.body?.reason || '').trim();
    if (!reason) {
      return res.status(400).json({ success: false, message: 'Rejection reason is required.' });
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
    if (existing.provider_id !== req.user.id) {
      return res.status(403).json({ success: false, message: 'You do not own this booking.' });
    }
    if (existing.status !== 'Pending') {
      return res.status(409).json({
        success: false,
        message: 'Only Pending bookings can be rejected.',
      });
    }

    const updated = await db.withTransaction(async (client) => {
      const upd = await client.query(
        `UPDATE bookings SET status = 'Rejected', rejection_reason = $1, updated_at = NOW()
         WHERE id = $2 RETURNING *`,
        [reason, existing.id]
      );
      await client.query(
        `INSERT INTO booking_status_history (booking_id, status, note, changed_by)
         VALUES ($1, 'Rejected', $2, $3)`,
        [existing.id, reason, req.user.id]
      );
      return upd.rows[0];
    });

    createAndSendNotification({
      userId: existing.customer_id,
      title: 'Booking Rejected',
      message: `${existing.provider_name} could not accept "${existing.service_title}": ${reason}`,
      type: 'booking_rejected',
      categoryTag: 'Booking Rejected',
      referenceId: existing.id,
      data: { booking_id: existing.id },
    }).catch((err) => console.warn('[Notify] Reject notify failed:', err.message));

    return res.json({
      success: true,
      message: 'Booking rejected.',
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
    console.error('[Provider] Reject booking error:', err);
    return res.status(500).json({ success: false, message: 'Failed to reject booking.' });
  }
});

router.patch('/bookings/:id/status', async (req, res) => {
  try {
    const nextStatus = String(req.body?.status || '').trim();
    const note = String(req.body?.note || '').trim();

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
    if (existing.provider_id !== req.user.id) {
      return res.status(403).json({ success: false, message: 'You do not own this booking.' });
    }

    const allowedNext =
      (existing.status === 'Accepted' && nextStatus === 'In Progress') ||
      (existing.status === 'In Progress' && nextStatus === 'Completed');

    if (!allowedNext) {
      return res.status(409).json({
        success: false,
        message: `Invalid booking status transition from "${existing.status}" to "${nextStatus}".`,
      });
    }

    const completionNote = String(req.body?.completion_note || note || '').trim().slice(0, 2000);
    const evidenceItems = Array.isArray(req.body?.evidence) ? req.body.evidence.slice(0, 5) : [];

    const updated = await db.withTransaction(async (client) => {
      const upd =
        nextStatus === 'Completed'
          ? await client.query(
              `UPDATE bookings
               SET status = 'Completed',
                   completion_note = $1,
                   completion_submitted_at = NOW(),
                   quality_status = 'awaiting_confirmation',
                   updated_at = NOW()
               WHERE id = $2
               RETURNING *`,
              [completionNote, existing.id]
            )
          : await client.query(
              `UPDATE bookings SET status = $1, updated_at = NOW() WHERE id = $2 RETURNING *`,
              [nextStatus, existing.id]
            );
      await client.query(
        `INSERT INTO booking_status_history (booking_id, status, note, changed_by)
         VALUES ($1, $2, $3, $4)`,
        [existing.id, nextStatus, completionNote || `Status updated to ${nextStatus}`, req.user.id]
      );

      if (nextStatus === 'Completed') {
        for (const ev of evidenceItems) {
          const fileUrl = String(ev?.file_url || ev?.url || '').trim();
          const publicId = String(ev?.public_id || '').trim();
          const mimeType = String(ev?.mime_type || 'image/jpeg').trim();
          const caption = String(ev?.caption || '').trim().slice(0, 200);
          if (fileUrl.startsWith('https://')) {
            await client.query(
              `INSERT INTO booking_completion_evidence (booking_id, provider_id, file_url, public_id, mime_type, caption)
               VALUES ($1, $2, $3, $4, $5, $6)`,
              [existing.id, req.user.id, fileUrl, publicId, mimeType, caption]
            );
          }
        }
        await client.query(
          `UPDATE provider_profiles
           SET completed_jobs = (
             SELECT COUNT(*)::int FROM bookings WHERE provider_id = $1 AND status = 'Completed'
           ), updated_at = NOW()
           WHERE user_id = $1`,
          [req.user.id]
        );
      }

      return upd.rows[0];
    });

    const isCompleted = nextStatus === 'Completed';
    createAndSendNotification({
      userId: existing.customer_id,
      title: isCompleted ? 'Service Completed — Confirm Quality' : 'Booking In Progress',
      message: isCompleted
        ? `${existing.provider_name} marked "${existing.service_title}" complete. Please confirm or report an issue.`
        : `${existing.provider_name} started "${existing.service_title}".`,
      type: isCompleted ? 'booking_completion_submitted' : 'booking_in_progress',
      categoryTag: isCompleted ? 'Booking Completed' : 'Booking Update',
      referenceId: existing.id,
      data: { booking_id: existing.id },
    }).catch((err) => console.warn('[Notify] Status notify failed:', err.message));

    return res.json({
      success: true,
      message: 'Booking status updated.',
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
    console.error('[Provider] Booking status error:', err);
    return res.status(500).json({ success: false, message: 'Failed to update booking status.' });
  }
});

router.patch('/bookings/:id/cancel', async (req, res) => {
  try {
    const reason = String(req.body?.reason || '').trim();
    if (!reason) {
      return res.status(400).json({ success: false, message: 'Cancellation reason is required.' });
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
    if (existing.provider_id !== req.user.id) {
      return res.status(403).json({ success: false, message: 'You do not own this booking.' });
    }

    try {
      assertCancellationAllowed(existing, { role: 'provider' });
    } catch (policyErr) {
      return res.status(policyErr.statusCode || 409).json({
        success: false,
        message: policyErr.message,
      });
    }

    const updated = await db.withTransaction(async (client) => {
      const upd = await client.query(
        `UPDATE bookings
         SET status = 'Cancelled', cancellation_reason = $1, updated_at = NOW()
         WHERE id = $2
         RETURNING *`,
        [reason, existing.id]
      );
      await client.query(
        `INSERT INTO booking_status_history (booking_id, status, note, changed_by)
         VALUES ($1, 'Cancelled', $2, $3)`,
        [existing.id, `Cancelled by provider: ${reason}`, req.user.id]
      );
      return upd.rows[0];
    });

    createAndSendNotification({
      userId: existing.customer_id,
      title: 'Booking Cancelled',
      message: `${existing.provider_name} cancelled your booking for "${existing.service_title}".`,
      type: 'booking_cancelled',
      categoryTag: 'Booking Cancelled',
      referenceId: existing.id,
      data: { booking_id: existing.id },
    }).catch((err) => console.warn('[Notify] Provider cancel notify failed:', err.message));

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
    console.error('[Provider] Cancel booking error:', err);
    return res.status(500).json({ success: false, message: 'Failed to cancel booking.' });
  }
});

router.get('/reviews', async (req, res) => {
  try {
    const page = Math.max(1, Number(req.query.page || 1));
    const limit = Math.min(Math.max(1, Number(req.query.limit || 20)), 50);
    const offset = (page - 1) * limit;

    const aggRes = await db.query(
      `SELECT COUNT(*)::int AS total_reviews,
              COALESCE(ROUND(AVG(rating)::numeric, 2), 0)::float AS average_rating
       FROM reviews
       WHERE provider_id = $1`,
      [req.user.id]
    );

    const { rows } = await db.query(
      `SELECT r.id, r.booking_id, r.service_id, s.title AS service_title, r.provider_id,
              u.full_name AS customer_name, r.rating, r.comment, r.created_at
       FROM reviews r
       JOIN users u ON u.id = r.customer_id
       JOIN services s ON s.id = r.service_id
       WHERE r.provider_id = $1
       ORDER BY r.created_at DESC
       LIMIT $2 OFFSET $3`,
      [req.user.id, limit, offset]
    );

    return res.json({
      success: true,
      reviews: rows,
      average_rating: aggRes.rows[0]?.average_rating || 0,
      total_reviews: aggRes.rows[0]?.total_reviews || 0,
    });
  } catch (err) {
    console.error('[Provider] Reviews list error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load provider reviews.' });
  }
});

const ALLOWED_DOCUMENT_TYPES = new Set([
  'national_id',
  'business_license',
  'trade_permit',
  'certificate',
  'other',
]);

async function syncProviderDocumentsJson(client, providerId) {
  const { rows } = await client.query(
    `SELECT id, document_type, title, file_url AS url, public_id, resource_type, mime_type, status, created_at
     FROM provider_verification_documents
     WHERE provider_id = $1
     ORDER BY created_at DESC`,
    [providerId]
  );
  await client.query(
    `UPDATE provider_profiles SET verification_documents = $1::jsonb, updated_at = NOW() WHERE user_id = $2`,
    [JSON.stringify(rows), providerId]
  );
  return rows;
}

router.get('/verification', async (req, res) => {
  try {
    const profRes = await db.query(
      `SELECT u.is_verified, pp.verification_status, pp.rejection_reason, pp.verification_notes,
              pp.verified_at, pp.submitted_at, COALESCE(pp.resubmission_count, 0) AS resubmission_count,
              pp.verification_documents
       FROM users u
       JOIN provider_profiles pp ON pp.user_id = u.id
       WHERE u.id = $1`,
      [req.user.id]
    );
    if (profRes.rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Provider profile not found.' });
    }
    const prof = profRes.rows[0];

    const [docsRes, historyRes] = await Promise.all([
      db.query(
        `SELECT id, document_type, title, file_url, public_id, resource_type, mime_type, status, created_at
         FROM provider_verification_documents
         WHERE provider_id = $1
         ORDER BY created_at DESC`,
        [req.user.id]
      ),
      db.query(
        `SELECT decision, reason, decided_by, decided_at
         FROM verification_history
         WHERE provider_id = $1
         ORDER BY decided_at DESC`,
        [req.user.id]
      ),
    ]);

    const documents = docsRes.rows.map((doc) => ({
      id: doc.id,
      document_type: doc.document_type,
      title: doc.title,
      url: getSignedDocumentUrl(doc.public_id, doc.resource_type, doc.file_url),
      public_id: doc.public_id,
      resource_type: doc.resource_type,
      mime_type: doc.mime_type,
      status: doc.status,
      created_at: doc.created_at,
    }));

    return res.json({
      success: true,
      verification: {
        verification_status: prof.verification_status,
        is_verified: prof.verification_status === 'verified' || Boolean(prof.is_verified),
        rejection_reason: prof.rejection_reason || '',
        verification_notes: prof.verification_notes || '',
        verified_at: prof.verified_at,
        submitted_at: prof.submitted_at,
        resubmission_count: Number(prof.resubmission_count || 0),
        documents,
        verification_history: historyRes.rows,
      },
    });
  } catch (err) {
    console.error('[Provider] Verification get error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load verification status.' });
  }
});

router.post('/verification/documents', async (req, res) => {
  try {
    const rawType = String(req.body?.document_type || 'national_id').trim().toLowerCase();
    const documentType = ALLOWED_DOCUMENT_TYPES.has(rawType) ? rawType : 'other';
    const title = String(req.body?.title || '').trim();
    const fileUrl = String(req.body?.file_url || req.body?.url || '').trim();
    const publicId = String(req.body?.public_id || '').trim();
    const resourceType = String(req.body?.resource_type || 'image').trim().toLowerCase() === 'raw' ? 'raw' : 'image';
    const mimeType = String(req.body?.mime_type || '').trim().toLowerCase();

    if (!title || title.length < 2 || title.length > 150) {
      return res.status(400).json({ success: false, message: 'Document title (2-150 chars) is required.' });
    }
    if (!fileUrl || !fileUrl.startsWith('https://')) {
      return res.status(400).json({ success: false, message: 'A valid HTTPS file_url is required.' });
    }

    const doc = await db.withTransaction(async (client) => {
      const inserted = await client.query(
        `INSERT INTO provider_verification_documents (
           provider_id, document_type, title, file_url, public_id, resource_type, mime_type
         )
         VALUES ($1, $2, $3, $4, $5, $6, $7)
         RETURNING *`,
        [req.user.id, documentType, title, fileUrl, publicId, resourceType, mimeType]
      );
      await syncProviderDocumentsJson(client, req.user.id);
      return inserted.rows[0];
    });

    return res.status(201).json({
      success: true,
      message: 'Verification document attached.',
      document: {
        id: doc.id,
        document_type: doc.document_type,
        title: doc.title,
        url: getSignedDocumentUrl(doc.public_id, doc.resource_type, doc.file_url),
        public_id: doc.public_id,
        resource_type: doc.resource_type,
        mime_type: doc.mime_type,
        status: doc.status,
        created_at: doc.created_at,
      },
    });
  } catch (err) {
    console.error('[Provider] Add verification doc error:', err);
    return res.status(500).json({ success: false, message: 'Failed to attach verification document.' });
  }
});

router.delete('/verification/documents/:docId', async (req, res) => {
  try {
    const profRes = await db.query(
      'SELECT verification_status FROM provider_profiles WHERE user_id = $1',
      [req.user.id]
    );
    const status = profRes.rows[0]?.verification_status || 'pending';
    if (status === 'verified') {
      return res.status(409).json({
        success: false,
        message: 'Verified profiles cannot delete approved verification documents.',
      });
    }

    const removed = await db.withTransaction(async (client) => {
      const delRes = await client.query(
        `DELETE FROM provider_verification_documents
         WHERE id = $1 AND provider_id = $2
         RETURNING public_id, resource_type`,
        [req.params.docId, req.user.id]
      );
      if (delRes.rows.length === 0) {
        return null;
      }
      await syncProviderDocumentsJson(client, req.user.id);
      return delRes.rows[0];
    });

    if (!removed) {
      return res.status(404).json({ success: false, message: 'Verification document not found.' });
    }

    if (removed.public_id) {
      await deleteCloudinaryAssetIfChanged(removed.public_id, '', removed.resource_type);
    }

    return res.json({ success: true, message: 'Verification document removed.' });
  } catch (err) {
    console.error('[Provider] Delete verification doc error:', err);
    return res.status(500).json({ success: false, message: 'Failed to remove verification document.' });
  }
});

router.post('/verification/submit', async (req, res) => {
  try {
    const note = String(req.body?.note || '').trim();
    if (note.length > 1000) {
      return res.status(400).json({ success: false, message: 'Note must be 1000 characters or less.' });
    }

    const result = await db.withTransaction(async (client) => {
      const profRes = await client.query(
        `SELECT verification_status, COALESCE(resubmission_count, 0) AS resubmission_count
         FROM provider_profiles
         WHERE user_id = $1
         FOR UPDATE`,
        [req.user.id]
      );
      if (profRes.rows.length === 0) {
        const err = new Error('Provider profile not found.');
        err.statusCode = 404;
        throw err;
      }
      const prevStatus = profRes.rows[0].verification_status;
      if (prevStatus === 'verified') {
        const err = new Error('Your provider account is already verified.');
        err.statusCode = 409;
        throw err;
      }

      const docsRes = await client.query(
        `SELECT COUNT(*)::int AS cnt FROM provider_verification_documents WHERE provider_id = $1`,
        [req.user.id]
      );
      if ((docsRes.rows[0]?.cnt || 0) === 0) {
        const err = new Error('Please upload at least one verification document before submitting.');
        err.statusCode = 400;
        throw err;
      }

      const isResubmission = prevStatus === 'rejected';
      await client.query(
        `UPDATE provider_profiles
         SET verification_status = 'pending',
             rejection_reason = '',
             verification_notes = COALESCE(NULLIF($1, ''), verification_notes),
             submitted_at = NOW(),
             resubmission_count = resubmission_count + $2,
             updated_at = NOW()
         WHERE user_id = $3`,
        [note, isResubmission ? 1 : 0, req.user.id]
      );
      await client.query(
        `UPDATE provider_verification_documents SET status = 'submitted' WHERE provider_id = $1`,
        [req.user.id]
      );
      const decisionLabel = isResubmission ? 'resubmitted' : 'submitted';
      const historyReason = note || (isResubmission ? 'Provider resubmitted verification documents' : 'Provider submitted verification documents');
      await client.query(
        `INSERT INTO verification_history (provider_id, decision, reason, decided_by)
         VALUES ($1, $2, $3, $4)`,
        [req.user.id, decisionLabel, historyReason, req.user.full_name || 'Provider']
      );

      return { isResubmission };
    });

    notifyAllAdmins({
      title: result.isResubmission ? 'Provider Verification Resubmitted' : 'Provider Verification Submitted',
      message: `${req.user.full_name} ${result.isResubmission ? 'resubmitted' : 'submitted'} documents for verification review.`,
      type: 'provider_verification',
      categoryTag: 'Provider Verification',
      referenceId: req.user.id,
    }).catch((err) => console.warn('[Notify] Admin verification submit alert failed:', err.message));

    return res.json({
      success: true,
      message: result.isResubmission
        ? 'Verification documents resubmitted for review.'
        : 'Verification documents submitted for review.',
      verification_status: 'pending',
    });
  } catch (err) {
    const status = Number(err.statusCode || 500);
    if (status >= 400 && status < 500) {
      return res.status(status).json({ success: false, message: err.message });
    }
    console.error('[Provider] Submit verification error:', err);
    return res.status(500).json({ success: false, message: 'Failed to submit verification.' });
  }
});

router.get('/disputes', async (req, res) => {
  try {
    const page = Math.max(1, Number(req.query.page || 1));
    const limit = Math.min(Math.max(1, Number(req.query.limit || 20)), 50);
    const offset = (page - 1) * limit;

    const countRes = await db.query(
      `SELECT COUNT(*)::int AS total FROM complaints WHERE provider_id = $1`,
      [req.user.id]
    );
    const total = countRes.rows[0]?.total || 0;

    const { rows } = await db.query(
      `SELECT cp.*, cu.full_name AS customer_name, s.title AS service_title
       FROM complaints cp
       LEFT JOIN users cu ON cu.id = cp.customer_id
       LEFT JOIN bookings b ON b.id = cp.booking_id
       LEFT JOIN services s ON s.id = b.service_id
       WHERE cp.provider_id = $1
       ORDER BY cp.created_at DESC
       LIMIT $2 OFFSET $3`,
      [req.user.id, limit, offset]
    );

    return res.json({
      success: true,
      complaints: rows,
      pagination: buildPagination(page, limit, total),
    });
  } catch (err) {
    console.error('[Provider] Disputes list error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load disputes.' });
  }
});

module.exports = router;
