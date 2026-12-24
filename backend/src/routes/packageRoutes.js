const express = require('express');
const db = require('../config/db');
const { authenticateJWT, requireRole } = require('../middleware/auth');
const { createAndSendNotification } = require('../services/notificationService');
const { deleteCloudinaryAssetIfChanged } = require('../services/mediaService');
const { formatBookingRow, buildPagination } = require('./customerRoutes');
const {
  assertBookingDateNotPast,
  assertProviderBookableForSlot,
  assertValidSlotFormat,
  buildVerifiedProviderSql,
  generateSlotsForWindow,
  getIsoWeekday,
  getLocalNow,
  isProviderVerified,
  isSlotInPastForDate,
  isValidIsoDate,
  normalizeSlotLabel,
} = require('../utils/bookingValidation');

const router = express.Router();

function round2(n) {
  return Math.round(Number(n || 0) * 100) / 100;
}

async function ensureProviderVerifiedForPackages(userId) {
  const { rows } = await db.query(
    `SELECT u.is_active, u.is_verified, pp.verification_status
     FROM users u
     LEFT JOIN provider_profiles pp ON pp.user_id = u.id
     WHERE u.id = $1`,
    [userId]
  );
  const state = rows[0];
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
    const err = new Error('Only verified and active providers can publish service packages.');
    err.statusCode = 403;
    throw err;
  }
}

async function validateAndComputePackage(client, providerId, body) {
  const title = String(body?.title || '').trim();
  const description = String(body?.description || '').trim();
  const rawItems = Array.isArray(body?.items) ? body.items : null;
  const rawServiceIds = Array.isArray(body?.service_ids) ? body.service_ids : [];
  const itemQuantityMap = new Map();
  let serviceIds;
  if (rawItems && rawItems.length > 0) {
    for (const entry of rawItems) {
      const sid = String(entry?.service_id || '').trim();
      if (!sid) continue;
      const qty = entry?.quantity !== undefined ? Number(entry.quantity) : 1;
      if (!Number.isInteger(qty) || qty < 1 || qty > 20) {
        const err = new Error('Each included service quantity must be an integer between 1 and 20.');
        err.statusCode = 400;
        throw err;
      }
      itemQuantityMap.set(sid, qty);
    }
    serviceIds = Array.from(itemQuantityMap.keys());
  } else {
    serviceIds = Array.from(
      new Set(rawServiceIds.map((id) => String(id || '').trim()).filter(Boolean))
    );
    for (const sid of serviceIds) {
      itemQuantityMap.set(sid, 1);
    }
  }
  const durationMinutes =
    body?.duration_minutes !== undefined ? Number(body.duration_minutes) : 120;
  const imageUrl = body?.image_url ? String(body.image_url).trim() : null;
  const imagePublicId = body?.image_public_id ? String(body.image_public_id).trim() : null;

  if (title.length < 3 || title.length > 200) {
    const err = new Error('Package title must be between 3 and 200 characters.');
    err.statusCode = 400;
    throw err;
  }
  if (serviceIds.length < 2) {
    const err = new Error('A package must include at least 2 distinct services.');
    err.statusCode = 400;
    throw err;
  }
  if (!Number.isFinite(durationMinutes) || durationMinutes < 30 || durationMinutes > 480) {
    const err = new Error('duration_minutes must be between 30 and 480.');
    err.statusCode = 400;
    throw err;
  }

  const svcRes = await client.query(
    `SELECT id, title, price, COALESCE(currency, 'ETB') AS currency, is_active
     FROM services
     WHERE provider_id = $1 AND id = ANY($2::uuid[])`,
    [providerId, serviceIds]
  );
  if (svcRes.rows.length !== serviceIds.length) {
    const err = new Error('All included services must exist and belong to your provider account.');
    err.statusCode = 403;
    throw err;
  }
  if (svcRes.rows.some((s) => !s.is_active)) {
    const err = new Error('All included services must be active.');
    err.statusCode = 400;
    throw err;
  }

  const originalPrice = round2(
    svcRes.rows.reduce((sum, s) => {
      const qty = itemQuantityMap.get(String(s.id)) || 1;
      return sum + Number(s.price || 0) * qty;
    }, 0)
  );
  const currency = svcRes.rows.every((s) => s.currency === 'USD') ? 'USD' : 'ETB';
  let discountPercent =
    body?.discount_percent !== undefined ? Number(body.discount_percent) : 0;
  let packagePrice;

  if (body?.package_price !== undefined && body.package_price !== null && body.package_price !== '') {
    packagePrice = round2(Number(body.package_price));
    if (!Number.isFinite(packagePrice) || packagePrice < 0 || packagePrice > originalPrice) {
      const err = new Error('package_price must be between 0 and the combined service price.');
      err.statusCode = 400;
      throw err;
    }
    discountPercent =
      originalPrice > 0 ? round2(((originalPrice - packagePrice) / originalPrice) * 100) : 0;
  } else {
    if (!Number.isFinite(discountPercent) || discountPercent < 0 || discountPercent > 90) {
      const err = new Error('discount_percent must be between 0 and 90.');
      err.statusCode = 400;
      throw err;
    }
    packagePrice = round2(originalPrice * (1 - discountPercent / 100));
  }

  const items = serviceIds.map((id) => ({
    service_id: id,
    quantity: itemQuantityMap.get(id) || 1,
  }));

  return {
    title,
    description,
    serviceIds,
    items,
    currency,
    durationMinutes: Math.round(durationMinutes),
    originalPrice,
    discountPercent,
    packagePrice,
    imageUrl,
    imagePublicId,
  };
}

async function attachPackageItems(packages) {
  if (!packages || packages.length === 0) return [];
  const ids = packages.map((p) => p.id);
  const { rows } = await db.query(
    `SELECT spi.package_id, spi.sort_order, COALESCE(spi.quantity, 1) AS quantity,
            s.id, s.title, s.price, COALESCE(s.currency, 'ETB') AS currency, s.price_unit, c.name AS category_name
     FROM service_package_items spi
     JOIN services s ON s.id = spi.service_id
     JOIN categories c ON c.id = s.category_id
     WHERE spi.package_id = ANY($1::uuid[])
     ORDER BY spi.sort_order ASC, s.title ASC`,
    [ids]
  );
  const map = new Map();
  for (const row of rows) {
    if (!map.has(row.package_id)) map.set(row.package_id, []);
    map.get(row.package_id).push({
      id: row.id,
      title: row.title,
      price: Number(row.price || 0),
      currency: row.currency || 'ETB',
      quantity: Number(row.quantity || 1),
      price_unit: row.price_unit || '/ visit',
      category_name: row.category_name || '',
    });
  }
  return packages.map((p) => ({
    ...p,
    original_price: Number(p.original_price || 0),
    discount_percent: Number(p.discount_percent || 0),
    package_price: Number(p.package_price || 0),
    currency: p.currency || 'ETB',
    savings_amount: round2(Number(p.original_price || 0) - Number(p.package_price || 0)),
    provider_verified: Boolean(p.provider_verified),
    is_active: Boolean(p.is_active),
    services: map.get(p.id) || [],
  }));
}

// Provider Package Management
router.get('/provider/packages', authenticateJWT, requireRole('provider'), async (req, res) => {
  try {
    const { rows } = await db.query(
      `SELECT sp.*,
              COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS provider_name,
              (pp.verification_status = 'verified' OR u.is_verified = TRUE) AS provider_verified
       FROM service_packages sp
       JOIN users u ON u.id = sp.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = u.id
       WHERE sp.provider_id = $1
       ORDER BY sp.created_at DESC`,
      [req.user.id]
    );
    return res.json({
      success: true,
      packages: await attachPackageItems(rows),
    });
  } catch (err) {
    console.error('[Provider] List packages error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load packages.' });
  }
});

router.post('/provider/packages', authenticateJWT, requireRole('provider'), async (req, res) => {
  try {
    const isActive = req.body?.is_active !== false;
    if (isActive) {
      await ensureProviderVerifiedForPackages(req.user.id);
    }

    const created = await db.withTransaction(async (client) => {
      const data = await validateAndComputePackage(client, req.user.id, req.body);
      const { rows } = await client.query(
        `INSERT INTO service_packages (
           provider_id, title, description, original_price, discount_percent, package_price,
           currency, duration_minutes, image_url, image_public_id, is_active
         )
         VALUES ($1, $2, $3, $4, $5, $6, $7, $8, NULLIF($9, ''), NULLIF($10, ''), $11)
         RETURNING *`,
        [
          req.user.id,
          data.title,
          data.description,
          data.originalPrice,
          data.discountPercent,
          data.packagePrice,
          data.currency || 'ETB',
          data.durationMinutes,
          data.imageUrl || '',
          data.imagePublicId || '',
          isActive,
        ]
      );
      const pkg = rows[0];
      for (let i = 0; i < data.items.length; i++) {
        await client.query(
          `INSERT INTO service_package_items (package_id, service_id, sort_order, quantity)
           VALUES ($1, $2, $3, $4)`,
          [pkg.id, data.items[i].service_id, i, data.items[i].quantity]
        );
      }
      return pkg;
    });

    const [enriched] = await attachPackageItems([created]);
    return res.status(201).json({
      success: true,
      message: 'Service package created.',
      package: enriched,
    });
  } catch (err) {
    const status = Number(err.statusCode || 500);
    if (status >= 400 && status < 500) {
      return res.status(status).json({ success: false, message: err.message });
    }
    console.error('[Provider] Create package error:', err);
    return res.status(500).json({ success: false, message: 'Failed to create package.' });
  }
});

router.put('/provider/packages/:id', authenticateJWT, requireRole('provider'), async (req, res) => {
  try {
    const isActive = req.body?.is_active !== false;
    if (isActive) {
      await ensureProviderVerifiedForPackages(req.user.id);
    }

    const updated = await db.withTransaction(async (client) => {
      const existingRes = await client.query(
        'SELECT * FROM service_packages WHERE id = $1 FOR UPDATE',
        [req.params.id]
      );
      if (existingRes.rows.length === 0) {
        const err = new Error('Package not found.');
        err.statusCode = 404;
        throw err;
      }
      const existing = existingRes.rows[0];
      if (existing.provider_id !== req.user.id) {
        const err = new Error('You do not own this package.');
        err.statusCode = 403;
        throw err;
      }
      if (isActive && existing.moderation_status === 'removed') {
        const err = new Error('Removed packages cannot be reactivated.');
        err.statusCode = 409;
        throw err;
      }

      const data = await validateAndComputePackage(client, req.user.id, req.body);
      const { rows } = await client.query(
        `UPDATE service_packages
         SET title = $1, description = $2, original_price = $3, discount_percent = $4,
             package_price = $5, currency = $6, duration_minutes = $7,
             image_url = COALESCE(NULLIF($8, ''), image_url),
             image_public_id = COALESCE(NULLIF($9, ''), image_public_id),
             is_active = $10, updated_at = NOW()
         WHERE id = $11
         RETURNING *`,
        [
          data.title,
          data.description,
          data.originalPrice,
          data.discountPercent,
          data.packagePrice,
          data.currency || 'ETB',
          data.durationMinutes,
          data.imageUrl || '',
          data.imagePublicId || '',
          isActive,
          existing.id,
        ]
      );

      await client.query('DELETE FROM service_package_items WHERE package_id = $1', [existing.id]);
      for (let i = 0; i < data.items.length; i++) {
        await client.query(
          `INSERT INTO service_package_items (package_id, service_id, sort_order, quantity)
           VALUES ($1, $2, $3, $4)`,
          [existing.id, data.items[i].service_id, i, data.items[i].quantity]
        );
      }
      return rows[0];
    });

    const [enriched] = await attachPackageItems([updated]);
    return res.json({
      success: true,
      message: 'Service package updated.',
      package: enriched,
    });
  } catch (err) {
    const status = Number(err.statusCode || 500);
    if (status >= 400 && status < 500) {
      return res.status(status).json({ success: false, message: err.message });
    }
    console.error('[Provider] Update package error:', err);
    return res.status(500).json({ success: false, message: 'Failed to update package.' });
  }
});

router.patch('/provider/packages/:id/status', authenticateJWT, requireRole('provider'), async (req, res) => {
  try {
    const isActive = req.body?.is_active !== false;
    if (isActive) {
      await ensureProviderVerifiedForPackages(req.user.id);
    }

    const { rows } = await db.query('SELECT * FROM service_packages WHERE id = $1', [req.params.id]);
    if (rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Package not found.' });
    }
    const existing = rows[0];
    if (existing.provider_id !== req.user.id) {
      return res.status(403).json({ success: false, message: 'You do not own this package.' });
    }
    if (isActive && existing.moderation_status === 'removed') {
      return res.status(409).json({ success: false, message: 'Removed packages cannot be reactivated.' });
    }

    const upd = await db.query(
      `UPDATE service_packages SET is_active = $1, updated_at = NOW() WHERE id = $2 RETURNING *`,
      [isActive, existing.id]
    );
    return res.json({
      success: true,
      message: isActive ? 'Package activated.' : 'Package deactivated.',
      package: upd.rows[0],
    });
  } catch (err) {
    const status = Number(err.statusCode || 500);
    if (status >= 400 && status < 500) {
      return res.status(status).json({ success: false, message: err.message });
    }
    console.error('[Provider] Package status error:', err);
    return res.status(500).json({ success: false, message: 'Failed to update package status.' });
  }
});

router.delete('/provider/packages/:id', authenticateJWT, requireRole('provider'), async (req, res) => {
  try {
    const { rows } = await db.query('SELECT * FROM service_packages WHERE id = $1', [req.params.id]);
    if (rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Package not found.' });
    }
    const existing = rows[0];
    if (existing.provider_id !== req.user.id) {
      return res.status(403).json({ success: false, message: 'You do not own this package.' });
    }

    const bookedRes = await db.query(
      'SELECT COUNT(*)::int AS cnt FROM bookings WHERE package_id = $1',
      [existing.id]
    );
    if ((bookedRes.rows[0]?.cnt || 0) > 0) {
      return res.status(409).json({
        success: false,
        message: 'Cannot delete a package with existing bookings. Deactivate it instead.',
      });
    }

    await db.query('DELETE FROM service_packages WHERE id = $1', [existing.id]);
    if (existing.image_public_id) {
      await deleteCloudinaryAssetIfChanged(existing.image_public_id, '');
    }
    return res.json({ success: true, message: 'Package deleted.' });
  } catch (err) {
    console.error('[Provider] Delete package error:', err);
    return res.status(500).json({ success: false, message: 'Failed to delete package.' });
  }
});

// Public / Customer Package Discovery, Availability & Booking
router.get('/packages', async (req, res) => {
  try {
    const search = String(req.query.search || '').trim();
    const providerId = String(req.query.provider_id || '').trim();
    const minPrice = req.query.min_price !== undefined ? Number(req.query.min_price) : null;
    const maxPrice = req.query.max_price !== undefined ? Number(req.query.max_price) : null;
    const page = Math.max(1, Number(req.query.page || 1));
    const limit = Math.min(Math.max(1, Number(req.query.limit || 20)), 50);
    const offset = (page - 1) * limit;

    const verifiedSql = buildVerifiedProviderSql('pp', 'u');
    const conditions = [
      'sp.is_active = TRUE',
      "sp.moderation_status <> 'removed'",
      'u.is_active = TRUE',
      verifiedSql,
      `NOT EXISTS (
         SELECT 1 FROM service_package_items spi
         JOIN services s ON s.id = spi.service_id
         WHERE spi.package_id = sp.id
           AND (s.is_active = FALSE OR COALESCE(s.moderation_status, 'approved') = 'removed')
       )`,
    ];
    const params = [];

    if (search) {
      params.push(`%${search}%`);
      conditions.push(`(sp.title ILIKE $${params.length} OR sp.description ILIKE $${params.length})`);
    }
    if (providerId) {
      params.push(providerId);
      conditions.push(`sp.provider_id = $${params.length}`);
    }
    if (minPrice !== null && Number.isFinite(minPrice)) {
      params.push(minPrice);
      conditions.push(`sp.package_price >= $${params.length}`);
    }
    if (maxPrice !== null && Number.isFinite(maxPrice)) {
      params.push(maxPrice);
      conditions.push(`sp.package_price <= $${params.length}`);
    }

    const whereClause = `WHERE ${conditions.join(' AND ')}`;
    const countRes = await db.query(
      `SELECT COUNT(*)::int AS total
       FROM service_packages sp
       JOIN users u ON u.id = sp.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = u.id
       ${whereClause}`,
      params
    );
    const total = countRes.rows[0]?.total || 0;

    const { rows } = await db.query(
      `SELECT sp.*,
              COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS provider_name,
              pp.location AS provider_location,
              pp.average_rating AS provider_rating,
              (pp.verification_status = 'verified' OR u.is_verified = TRUE) AS provider_verified
       FROM service_packages sp
       JOIN users u ON u.id = sp.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = u.id
       ${whereClause}
       ORDER BY sp.created_at DESC
       LIMIT $${params.length + 1} OFFSET $${params.length + 2}`,
      [...params, limit, offset]
    );

    return res.json({
      success: true,
      packages: await attachPackageItems(rows),
      pagination: buildPagination(page, limit, total),
    });
  } catch (err) {
    console.error('[Customer] List packages error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load packages.' });
  }
});

router.get('/packages/:id', async (req, res) => {
  try {
    const { rows } = await db.query(
      `SELECT sp.*,
              COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS provider_name,
              pp.location AS provider_location,
              pp.average_rating AS provider_rating,
              u.is_active AS provider_is_active,
              COALESCE(pp.is_accepting_bookings, TRUE) AS is_accepting_bookings,
              (pp.verification_status = 'verified' OR u.is_verified = TRUE) AS provider_verified
       FROM service_packages sp
       JOIN users u ON u.id = sp.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = u.id
       WHERE sp.id = $1`,
      [req.params.id]
    );
    if (rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Package not found.' });
    }
    const pkg = rows[0];
    if (!pkg.is_active || pkg.moderation_status === 'removed' || !pkg.provider_is_active || !pkg.provider_verified) {
      return res.status(404).json({ success: false, message: 'Package is not available.' });
    }
    const [enriched] = await attachPackageItems([pkg]);
    return res.json({ success: true, package: enriched });
  } catch (err) {
    console.error('[Customer] Package detail error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load package details.' });
  }
});

router.get('/packages/:id/availability', async (req, res) => {
  try {
    const localNow = getLocalNow();
    const dateStr = String(req.query.date || localNow.dateStr).slice(0, 10);
    if (!isValidIsoDate(dateStr)) {
      return res.status(400).json({ success: false, message: 'Invalid date format (YYYY-MM-DD).' });
    }

    const pkgRes = await db.query(
      `SELECT sp.id, sp.provider_id, sp.is_active, sp.moderation_status, sp.duration_minutes,
              u.is_active AS provider_is_active,
              COALESCE(pp.is_accepting_bookings, TRUE) AS is_accepting_bookings,
              (pp.verification_status = 'verified' OR u.is_verified = TRUE) AS provider_verified
       FROM service_packages sp
       JOIN users u ON u.id = sp.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = u.id
       WHERE sp.id = $1`,
      [req.params.id]
    );
    if (pkgRes.rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Package not found.' });
    }
    const pkg = pkgRes.rows[0];
    const bookable =
      pkg.is_active &&
      pkg.moderation_status !== 'removed' &&
      pkg.provider_is_active &&
      pkg.provider_verified &&
      pkg.is_accepting_bookings;

    if (!bookable || dateStr < localNow.dateStr) {
      return res.json({
        success: true,
        date: dateStr,
        is_available: false,
        availability_summary: dateStr < localNow.dateStr ? 'Selected date is in the past' : 'Currently not accepting bookings',
        slots: [],
      });
    }

    const blockedRes = await db.query(
      `SELECT 1 FROM provider_unavailable_dates WHERE provider_id = $1 AND unavailable_date = $2`,
      [pkg.provider_id, dateStr]
    );
    if (blockedRes.rows.length > 0) {
      return res.json({
        success: true,
        date: dateStr,
        is_available: false,
        availability_summary: 'Provider is unavailable on selected date',
        slots: [],
      });
    }

    const isoDay = getIsoWeekday(dateStr);
    const dayRes = await db.query(
      `SELECT is_available, start_time, end_time, COALESCE(slot_duration_minutes, 120) AS slot_duration_minutes
       FROM provider_availability
       WHERE provider_id = $1 AND day_of_week = $2`,
      [pkg.provider_id, isoDay]
    );
    if (dayRes.rows.length === 0 || !dayRes.rows[0].is_available) {
      return res.json({
        success: true,
        date: dateStr,
        is_available: false,
        availability_summary: 'No working hours configured for this day',
        slots: [],
      });
    }

    const day = dayRes.rows[0];
    const generated = generateSlotsForWindow(day.start_time, day.end_time, day.slot_duration_minutes);
    const bookedRes = await db.query(
      `SELECT preferred_time
       FROM bookings
       WHERE provider_id = $1 AND booking_date = $2 AND status IN ('Pending', 'Accepted', 'In Progress')`,
      [pkg.provider_id, dateStr]
    );
    const booked = new Set(bookedRes.rows.map((r) => normalizeSlotLabel(r.preferred_time)));
    const slots = generated.filter(
      (slot) => !booked.has(normalizeSlotLabel(slot)) && !isSlotInPastForDate(dateStr, slot, localNow)
    );

    return res.json({
      success: true,
      date: dateStr,
      is_available: slots.length > 0,
      availability_summary: slots.length > 0 ? `${day.start_time} - ${day.end_time}` : 'No available slots',
      slots,
    });
  } catch (err) {
    console.error('[Customer] Package availability error:', err);
    return res.status(500).json({ success: false, message: 'Failed to check package availability.' });
  }
});

router.post('/packages/:id/book', authenticateJWT, requireRole('customer'), async (req, res) => {
  try {
    const bookingDate = String(req.body?.booking_date || '').trim();
    const preferredTime = String(req.body?.preferred_time || '').trim();
    const location = String(req.body?.location || '').trim();
    const notes = String(req.body?.notes || '').trim();

    if (!bookingDate || !preferredTime || !location) {
      return res.status(400).json({
        success: false,
        message: 'booking_date, preferred_time, and location are required.',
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

    const result = await db.withTransaction(async (client) => {
      const pkgRes = await client.query(
        `SELECT sp.*, u.is_active AS provider_is_active, u.is_verified AS provider_user_verified,
                pp.verification_status, COALESCE(pp.is_accepting_bookings, TRUE) AS is_accepting_bookings,
                COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS provider_name
         FROM service_packages sp
         JOIN users u ON u.id = sp.provider_id
         LEFT JOIN provider_profiles pp ON pp.user_id = u.id
         WHERE sp.id = $1`,
        [req.params.id]
      );
      if (pkgRes.rows.length === 0) {
        const err = new Error('Selected package does not exist.');
        err.statusCode = 404;
        throw err;
      }
      const pkg = pkgRes.rows[0];
      const verified = isProviderVerified({
        verification_status: pkg.verification_status,
        user_is_verified: pkg.provider_user_verified,
      });
      if (!pkg.is_active || pkg.moderation_status === 'removed' || !pkg.provider_is_active || !verified || !pkg.is_accepting_bookings) {
        const err = new Error('This package is not currently accepting bookings.');
        err.statusCode = 409;
        throw err;
      }
      if (pkg.provider_id === req.user.id) {
        const err = new Error('You cannot book your own package.');
        err.statusCode = 400;
        throw err;
      }

      await assertProviderBookableForSlot(client, {
        providerId: pkg.provider_id,
        bookingDate,
        preferredTime,
      });

      const bookingCode = `SL-${Date.now().toString().slice(-6)}`;
      const { rows } = await client.query(
        `INSERT INTO bookings (
           booking_code, customer_id, provider_id, service_id, package_id,
           booking_date, preferred_time, location, notes, price, currency, status
         )
         VALUES ($1, $2, $3, NULL, $4, $5, $6, $7, $8, $9, $10, 'Pending')
         RETURNING *`,
        [
          bookingCode,
          req.user.id,
          pkg.provider_id,
          pkg.id,
          bookingDate,
          preferredTime,
          location,
          notes,
          pkg.package_price,
          pkg.currency || 'ETB',
        ]
      );
      const booking = rows[0];
      await client.query(
        `INSERT INTO booking_status_history (booking_id, status, note, changed_by)
         VALUES ($1, 'Pending', 'Package booking created by customer', $2)`,
        [booking.id, req.user.id]
      );
      return { booking, pkg };
    });

    createAndSendNotification({
      userId: result.pkg.provider_id,
      title: 'New Package Booking Request',
      message: `${req.user.full_name} requested package "${result.pkg.title}" for ${bookingDate} at ${preferredTime}.`,
      type: 'booking_created',
      categoryTag: 'Booking Request',
      referenceId: result.booking.id,
      data: { booking_id: result.booking.id, package_id: result.pkg.id },
    }).catch((err) => console.warn('[Notify] Package booking notify failed:', err.message));

    return res.status(201).json({
      success: true,
      message: 'Package booking request submitted.',
      booking: formatBookingRow({
        ...result.booking,
        service_title: result.pkg.title,
        category_name: 'Package',
        customer_name: req.user.full_name,
        provider_name: result.pkg.provider_name,
        has_review: false,
      }),
    });
  } catch (err) {
    if (err && err.code === '23505') {
      return res.status(409).json({ success: false, message: 'Selected time slot is no longer available.' });
    }
    const status = Number(err.statusCode || 500);
    if (status >= 400 && status < 500) {
      return res.status(status).json({ success: false, message: err.message });
    }
    console.error('[Customer] Book package error:', err);
    return res.status(500).json({ success: false, message: 'Failed to submit package booking.' });
  }
});

// Admin Moderation
router.get('/admin/packages', authenticateJWT, requireRole('admin'), async (req, res) => {
  try {
    const status = String(req.query.moderation_status || '').trim().toLowerCase();
    const search = String(req.query.search || '').trim();
    const conditions = [];
    const params = [];

    if (status && status !== 'all') {
      params.push(status);
      conditions.push(`sp.moderation_status = $${params.length}`);
    }
    if (search) {
      params.push(`%${search}%`);
      conditions.push(`(sp.title ILIKE $${params.length} OR u.full_name ILIKE $${params.length})`);
    }
    const whereClause = conditions.length > 0 ? `WHERE ${conditions.join(' AND ')}` : '';
    const { rows } = await db.query(
      `SELECT sp.*, COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS provider_name,
              (pp.verification_status = 'verified' OR u.is_verified = TRUE) AS provider_verified
       FROM service_packages sp
       JOIN users u ON u.id = sp.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = u.id
       ${whereClause}
       ORDER BY sp.created_at DESC
       LIMIT 50`,
      params
    );
    return res.json({ success: true, packages: await attachPackageItems(rows) });
  } catch (err) {
    console.error('[Admin] List packages error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load packages.' });
  }
});

router.patch('/admin/packages/:id/moderate', authenticateJWT, requireRole('admin'), async (req, res) => {
  try {
    const status = String(req.body?.moderation_status || '').trim().toLowerCase();
    const reason = String(req.body?.reason || req.body?.moderation_reason || '').trim();
    if (!['approved', 'flagged', 'removed'].includes(status)) {
      return res.status(400).json({
        success: false,
        message: 'moderation_status must be approved, flagged, or removed.',
      });
    }
    if (['flagged', 'removed'].includes(status) && !reason) {
      return res.status(400).json({
        success: false,
        message: 'A moderation reason is required when flagging or removing a package.',
      });
    }

    const updated = await db.withTransaction(async (client) => {
      const { rows } = await client.query(
        `UPDATE service_packages
         SET moderation_status = $1,
             moderation_reason = $2,
             is_active = CASE WHEN $1 = 'removed' THEN FALSE ELSE is_active END,
             updated_at = NOW()
         WHERE id = $3
         RETURNING *`,
        [status, status === 'approved' ? '' : reason, req.params.id]
      );
      if (rows.length === 0) return null;

      await client.query(
        `INSERT INTO admin_audit_logs (admin_id, action_type, target_type, target_id, details, ip_address)
         VALUES ($1, $2, 'service_packages', $3, $4::jsonb, $5)`,
        [
          req.user.id,
          `PACKAGE_${status.toUpperCase()}`,
          req.params.id,
          JSON.stringify({ moderation_status: status, reason }),
          req.ip || '',
        ]
      );
      return rows[0];
    });

    if (!updated) {
      return res.status(404).json({ success: false, message: 'Package not found.' });
    }

    if (status !== 'approved') {
      createAndSendNotification({
        userId: updated.provider_id,
        title: `Package ${status === 'removed' ? 'Removed' : 'Flagged'}`,
        message: `Your package "${updated.title}" was ${status}: ${reason}`,
        type: 'package_moderated',
        categoryTag: 'Moderation',
        referenceId: updated.id,
      }).catch((err) => console.warn('[Notify] Package moderate notify failed:', err.message));
    }

    return res.json({
      success: true,
      message: 'Package moderation updated.',
      package: updated,
    });
  } catch (err) {
    console.error('[Admin] Moderate package error:', err);
    return res.status(500).json({ success: false, message: 'Failed to moderate package.' });
  }
});

module.exports = router;
