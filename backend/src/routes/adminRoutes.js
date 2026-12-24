const express = require('express');
const bcrypt = require('bcryptjs');
const db = require('../config/db');
const { authenticateJWT, requireRole } = require('../middleware/auth');
const { createAndSendNotification } = require('../services/notificationService');
const { deleteCloudinaryAssetIfChanged, getSignedDocumentUrl } = require('../services/mediaService');
const { formatServiceRow, formatBookingRow, buildPagination } = require('./customerRoutes');
const { serializeUser } = require('./authRoutes');

const router = express.Router();

router.use(authenticateJWT, requireRole('admin'));

function slugify(value) {
  return String(value || '')
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/(^-|-$)/g, '');
}

async function logAdminAudit(client, req, actionType, targetType, targetId, details = {}) {
  await client.query(
    `INSERT INTO admin_audit_logs (admin_id, action_type, target_type, target_id, details, ip_address)
     VALUES ($1, $2, $3, $4, $5::jsonb, $6)`,
    [
      req.user.id,
      actionType,
      targetType,
      String(targetId),
      JSON.stringify(details),
      String(req.ip || ''),
    ]
  );
}

router.get('/dashboard', async (req, res) => {
  try {
    const statsRes = await db.query(
      `SELECT
         (SELECT COUNT(*)::int FROM users) AS total_users,
         (SELECT COUNT(*)::int FROM users WHERE role = 'customer') AS total_customers,
         (SELECT COUNT(*)::int FROM users WHERE role = 'provider') AS total_providers,
         (SELECT COUNT(*)::int FROM provider_profiles WHERE verification_status = 'verified') AS verified_providers,
         (SELECT COUNT(*)::int FROM provider_profiles WHERE verification_status = 'pending') AS pending_verifications,
         (SELECT COUNT(*)::int FROM services) AS total_services,
         (SELECT COUNT(*)::int FROM bookings) AS total_bookings,
         (SELECT COUNT(*)::int FROM bookings WHERE status = 'Pending') AS pending_bookings,
         (SELECT COUNT(*)::int FROM bookings WHERE status = 'Completed') AS completed_bookings,
         (SELECT COUNT(*)::int FROM complaints) AS total_complaints`
    );

    const recentUsers = await db.query(
      `SELECT id, full_name, email, phone, role, avatar_url, avatar_public_id, is_verified, is_active, created_at
       FROM users
       ORDER BY created_at DESC
       LIMIT 5`
    );

    const recentBookings = await db.query(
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
       ORDER BY b.created_at DESC
       LIMIT 5`
    );

    const recentComplaints = await db.query(
      `SELECT cp.*, cu.full_name AS customer_name, cu.email AS customer_email,
              COALESCE(NULLIF(pp.business_name, ''), pu.full_name) AS provider_name,
              s.title AS service_title,
              hu.full_name AS handled_by_name
       FROM complaints cp
       JOIN users cu ON cu.id = cp.customer_id
       LEFT JOIN users pu ON pu.id = cp.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = pu.id
       LEFT JOIN bookings b ON b.id = cp.booking_id
       LEFT JOIN services s ON s.id = b.service_id
       LEFT JOIN users hu ON hu.id = cp.handled_by
       ORDER BY cp.created_at DESC
       LIMIT 5`
    );

    return res.json({
      success: true,
      stats: statsRes.rows[0],
      recent_users: recentUsers.rows.map(serializeUser),
      recent_bookings: recentBookings.rows.map((row) => formatBookingRow(row)),
      recent_complaints: recentComplaints.rows,
    });
  } catch (err) {
    console.error('[Admin] Dashboard error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load admin dashboard.' });
  }
});

router.get('/users', async (req, res) => {
  try {
    const search = String(req.query.search || '').trim();
    const role = String(req.query.role || '').trim().toLowerCase();
    const status = String(req.query.status || '').trim().toLowerCase();
    const page = Math.max(1, Number(req.query.page || 1));
    const limit = Math.min(Math.max(1, Number(req.query.limit || 20)), 50);
    const offset = (page - 1) * limit;

    const conditions = [];
    const params = [];
    if (search) {
      params.push(`%${search}%`);
      conditions.push(`(u.full_name ILIKE $${params.length} OR u.email ILIKE $${params.length})`);
    }
    if (role && role !== 'all') {
      params.push(role);
      conditions.push(`u.role = $${params.length}`);
    }
    if (status === 'active') {
      conditions.push('u.is_active = TRUE');
    } else if (status === 'inactive') {
      conditions.push('u.is_active = FALSE');
    }

    const whereClause = conditions.length > 0 ? `WHERE ${conditions.join(' AND ')}` : '';
    const countRes = await db.query(`SELECT COUNT(*)::int AS total FROM users u ${whereClause}`, params);
    const total = countRes.rows[0]?.total || 0;

    const { rows } = await db.query(
      `SELECT u.id, u.full_name, u.email, u.phone, u.role, u.avatar_url, u.avatar_public_id,
              u.is_verified, u.is_active, u.created_at,
              (SELECT COUNT(*)::int FROM bookings b WHERE b.customer_id = u.id OR b.provider_id = u.id) AS total_bookings
       FROM users u
       ${whereClause}
       ORDER BY u.created_at DESC
       LIMIT $${params.length + 1} OFFSET $${params.length + 2}`,
      [...params, limit, offset]
    );

    return res.json({
      success: true,
      users: rows,
      pagination: buildPagination(page, limit, total),
    });
  } catch (err) {
    console.error('[Admin] Users list error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load users.' });
  }
});

router.get('/users/:id', async (req, res) => {
  try {
    const { rows } = await db.query(
      `SELECT u.id, u.full_name, u.email, u.phone, u.role, u.avatar_url, u.avatar_public_id,
              u.is_verified, u.is_active, u.created_at,
              (SELECT COUNT(*)::int FROM bookings b WHERE b.customer_id = u.id OR b.provider_id = u.id) AS total_bookings
       FROM users u
       WHERE u.id = $1`,
      [req.params.id]
    );
    if (rows.length === 0) {
      return res.status(404).json({ success: false, message: 'User not found.' });
    }
    return res.json({ success: true, user: rows[0] });
  } catch (err) {
    console.error('[Admin] User detail error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load user details.' });
  }
});

router.patch('/users/:id/status', async (req, res) => {
  try {
    const isActive = Boolean(req.body.is_active);
    const reason = String(req.body.reason || '').trim();

    if (req.params.id === req.user.id && !isActive) {
      return res.status(409).json({
        success: false,
        message: 'Administrators cannot deactivate their own active account.',
      });
    }

    const updated = await db.withTransaction(async (client) => {
      const { rows } = await client.query(
        `UPDATE users SET is_active = $1, updated_at = NOW()
         WHERE id = $2
         RETURNING id, full_name, email, phone, role, avatar_url, avatar_public_id, is_verified, is_active, created_at`,
        [isActive, req.params.id]
      );
      if (rows.length === 0) {
        return null;
      }
      await logAdminAudit(client, req, isActive ? 'USER_ACTIVATED' : 'USER_DEACTIVATED', 'users', req.params.id, {
        reason,
      });
      return rows[0];
    });

    if (!updated) {
      return res.status(404).json({ success: false, message: 'User not found.' });
    }

    createAndSendNotification({
      userId: updated.id,
      title: isActive ? 'Account Reactivated' : 'Account Deactivated',
      message: isActive
        ? 'Your ServiceLink account has been reactivated.'
        : `Your account was deactivated.${reason ? ` Reason: ${reason}` : ''}`,
      type: 'account_status',
      categoryTag: 'Account',
      referenceId: updated.id,
    }).catch((err) => console.warn('[Notify] User status notify failed:', err.message));

    return res.json({
      success: true,
      message: 'User account status updated.',
      user: serializeUser(updated),
    });
  } catch (err) {
    console.error('[Admin] Update user status error:', err);
    return res.status(500).json({ success: false, message: 'Failed to update user status.' });
  }
});

router.get('/providers', async (req, res) => {
  try {
    const search = String(req.query.search || '').trim();
    const status = String(req.query.verification_status || '').trim().toLowerCase();
    const page = Math.max(1, Number(req.query.page || 1));
    const limit = Math.min(Math.max(1, Number(req.query.limit || 20)), 50);
    const offset = (page - 1) * limit;

    const conditions = ["u.role = 'provider'"];
    const params = [];
    if (search) {
      params.push(`%${search}%`);
      conditions.push(
        `(u.full_name ILIKE $${params.length} OR pp.business_name ILIKE $${params.length} OR u.email ILIKE $${params.length})`
      );
    }
    if (status && status !== 'all') {
      const normalized = status === 'unverified' ? 'pending' : status;
      params.push(normalized);
      conditions.push(`pp.verification_status = $${params.length}`);
    }

    const whereClause = `WHERE ${conditions.join(' AND ')}`;
    const countRes = await db.query(
      `SELECT COUNT(*)::int AS total FROM users u JOIN provider_profiles pp ON pp.user_id = u.id ${whereClause}`,
      params
    );
    const total = countRes.rows[0]?.total || 0;

    const { rows } = await db.query(
      `SELECT u.id, u.id AS user_id, u.full_name, u.email, u.phone,
              COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS business_name,
              COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS name,
              COALESCE(pp.avatar_url, u.avatar_url) AS avatar_url,
              pp.bio AS description, pp.specialty, pp.location, pp.years_of_experience,
              pp.verification_status, pp.rejection_reason,
              (pp.verification_status = 'verified' OR u.is_verified = TRUE) AS is_verified,
              pp.average_rating AS rating, pp.completed_jobs, pp.total_reviews AS review_count,
              pp.verified_at, u.created_at
       FROM users u
       JOIN provider_profiles pp ON pp.user_id = u.id
       ${whereClause}
       ORDER BY u.created_at DESC
       LIMIT $${params.length + 1} OFFSET $${params.length + 2}`,
      [...params, limit, offset]
    );

    return res.json({
      success: true,
      providers: rows,
      pagination: buildPagination(page, limit, total),
    });
  } catch (err) {
    console.error('[Admin] Providers list error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load providers.' });
  }
});

router.get('/providers/:id', async (req, res) => {
  try {
    const provRes = await db.query(
      `SELECT u.id, u.id AS user_id, u.full_name, u.email, u.phone,
              COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS business_name,
              COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS name,
              COALESCE(pp.avatar_url, u.avatar_url) AS avatar_url,
              pp.bio AS description, pp.specialty, pp.location, pp.years_of_experience,
              pp.verification_status, pp.rejection_reason, pp.verification_documents,
              (pp.verification_status = 'verified' OR u.is_verified = TRUE) AS is_verified,
              pp.average_rating AS rating, pp.completed_jobs, pp.total_reviews AS review_count,
              pp.verified_at, vu.full_name AS verified_by_name, u.created_at
       FROM users u
       JOIN provider_profiles pp ON pp.user_id = u.id
       LEFT JOIN users vu ON vu.id = pp.verified_by
       WHERE u.id = $1 AND u.role = 'provider'`,
      [req.params.id]
    );

    if (provRes.rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Provider not found.' });
    }

    const [servicesRes, docsRes, historyRes] = await Promise.all([
      db.query(
        `SELECT s.*, c.name AS category_name,
                COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS provider_name
         FROM services s
         JOIN users u ON u.id = s.provider_id
         LEFT JOIN provider_profiles pp ON pp.user_id = u.id
         JOIN categories c ON c.id = s.category_id
         WHERE s.provider_id = $1
         ORDER BY s.created_at DESC`,
        [req.params.id]
      ),
      db.query(
        `SELECT id, document_type, title, file_url, public_id, resource_type, mime_type, status, created_at
         FROM provider_verification_documents
         WHERE provider_id = $1
         ORDER BY created_at DESC`,
        [req.params.id]
      ),
      db.query(
        `SELECT decision, reason, decided_by, decided_at
         FROM verification_history
         WHERE provider_id = $1
         ORDER BY decided_at DESC`,
        [req.params.id]
      ),
    ]);

    const providerRow = provRes.rows[0];
    if (docsRes.rows.length > 0) {
      providerRow.verification_documents = docsRes.rows.map((d) => ({
        id: d.id,
        document_type: d.document_type,
        title: d.title,
        url: getSignedDocumentUrl(d.public_id, d.resource_type, d.file_url),
        public_id: d.public_id,
        resource_type: d.resource_type,
        mime_type: d.mime_type,
        status: d.status,
        created_at: d.created_at,
      }));
    }

    return res.json({
      success: true,
      provider: providerRow,
      services: servicesRes.rows.map(formatServiceRow),
      verification_history: historyRes.rows,
    });
  } catch (err) {
    console.error('[Admin] Provider detail error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load provider details.' });
  }
});

router.patch('/providers/:id/verify', async (req, res) => {
  try {
    const decision = String(req.body.decision || '').trim().toLowerCase();
    const reason = String(req.body.reason || '').trim();
    const note = String(req.body.note || '').trim();

    if (!['verified', 'rejected'].includes(decision)) {
      return res.status(400).json({
        success: false,
        message: 'Decision must be either "verified" or "rejected".',
      });
    }
    if (decision === 'rejected' && !reason) {
      return res.status(400).json({
        success: false,
        message: 'A rejection reason is required when rejecting a provider.',
      });
    }

    const updated = await db.withTransaction(async (client) => {
      const check = await client.query(
        'SELECT id FROM users WHERE id = $1 AND role = $2',
        [req.params.id, 'provider']
      );
      if (check.rows.length === 0) {
        return null;
      }

      const isVerified = decision === 'verified';
      await client.query(
        `UPDATE users SET is_verified = $1, updated_at = NOW() WHERE id = $2`,
        [isVerified, req.params.id]
      );
      await client.query(
        `UPDATE provider_profiles
         SET verification_status = $1,
             rejection_reason = $2,
             verification_notes = $3,
             verified_by = $4,
             verified_at = NOW(),
             updated_at = NOW()
         WHERE user_id = $5`,
        [decision, isVerified ? '' : reason, note, req.user.id, req.params.id]
      );
      await client.query(
        `UPDATE provider_verification_documents
         SET status = $1
         WHERE provider_id = $2`,
        [isVerified ? 'approved' : 'rejected', req.params.id]
      );
      await client.query(
        `INSERT INTO verification_history (provider_id, decision, reason, decided_by)
         VALUES ($1, $2, $3, $4)`,
        [req.params.id, decision, isVerified ? note || 'Approved by admin' : reason, req.user.full_name]
      );
      await logAdminAudit(client, req, `PROVIDER_${decision.toUpperCase()}`, 'provider_profiles', req.params.id, {
        decision,
        reason,
        note,
      });

      return true;
    });

    if (!updated) {
      return res.status(404).json({ success: false, message: 'Provider not found.' });
    }

    createAndSendNotification({
      userId: req.params.id,
      title: decision === 'verified' ? 'Provider Verification Approved' : 'Provider Verification Rejected',
      message:
        decision === 'verified'
          ? 'Congratulations! Your provider profile has been verified.'
          : `Your verification request was rejected: ${reason}`,
      type: 'provider_verification',
      categoryTag: 'Verification',
      referenceId: req.params.id,
    }).catch((err) => console.warn('[Notify] Provider verify notify failed:', err.message));

    return res.json({
      success: true,
      message: 'Provider verification updated.',
      provider: { id: req.params.id, verification_status: decision, is_verified: decision === 'verified' },
    });
  } catch (err) {
    console.error('[Admin] Verify provider error:', err);
    return res.status(500).json({ success: false, message: 'Failed to update verification.' });
  }
});

router.get('/categories', async (req, res) => {
  try {
    const { rows } = await db.query(
      `SELECT c.id, c.name, c.description, c.icon_key, c.image_url, c.image_public_id,
              c.is_active, c.created_at,
              COUNT(s.id)::int AS service_count
       FROM categories c
       LEFT JOIN services s ON s.category_id = c.id
       GROUP BY c.id
       ORDER BY c.name ASC`
    );
    return res.json({ success: true, categories: rows });
  } catch (err) {
    console.error('[Admin] Categories list error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load categories.' });
  }
});

router.post('/categories', async (req, res) => {
  try {
    const name = String(req.body.name || '').trim();
    const description = String(req.body.description || '').trim();
    const iconKey = String(req.body.icon_key || 'other').trim();
    const imageUrl = String(req.body.image_url || '').trim();
    const imagePublicId = String(req.body.image_public_id || '').trim();
    const isActive = req.body.is_active !== false;

    if (name.length < 2) {
      return res.status(400).json({ success: false, message: 'Category name is required.' });
    }

    const dup = await db.query('SELECT id FROM categories WHERE LOWER(name) = LOWER($1)', [name]);
    if (dup.rows.length > 0) {
      return res.status(409).json({
        success: false,
        message: 'A category with this name already exists.',
      });
    }

    const created = await db.withTransaction(async (client) => {
      const { rows } = await client.query(
        `INSERT INTO categories (name, slug, description, icon_key, image_url, image_public_id, is_active)
         VALUES ($1, $2, $3, $4, NULLIF($5, ''), NULLIF($6, ''), $7)
         RETURNING *`,
        [name, slugify(name) || `cat-${Date.now()}`, description, iconKey, imageUrl, imagePublicId, isActive]
      );
      await logAdminAudit(client, req, 'CATEGORY_CREATED', 'categories', rows[0].id, { name });
      return rows[0];
    });

    return res.status(201).json({
      success: true,
      message: 'Category created.',
      category: { ...created, service_count: 0 },
    });
  } catch (err) {
    console.error('[Admin] Create category error:', err);
    return res.status(500).json({ success: false, message: 'Failed to create category.' });
  }
});

router.put('/categories/:id', async (req, res) => {
  try {
    const existingRes = await db.query('SELECT * FROM categories WHERE id = $1', [req.params.id]);
    if (existingRes.rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Category not found.' });
    }
    const existing = existingRes.rows[0];

    const name = String(req.body.name || existing.name).trim();
    const description =
      req.body.description !== undefined ? String(req.body.description).trim() : existing.description;
    const iconKey = String(req.body.icon_key || existing.icon_key).trim();
    const imageUrl =
      req.body.image_url !== undefined ? String(req.body.image_url || '').trim() : existing.image_url;
    const imagePublicId =
      req.body.image_public_id !== undefined
        ? String(req.body.image_public_id || '').trim()
        : existing.image_public_id;
    const isActive =
      req.body.is_active !== undefined ? Boolean(req.body.is_active) : existing.is_active;

    const dup = await db.query(
      'SELECT id FROM categories WHERE LOWER(name) = LOWER($1) AND id <> $2',
      [name, existing.id]
    );
    if (dup.rows.length > 0) {
      return res.status(409).json({
        success: false,
        message: 'Another category with this name already exists.',
      });
    }

    const updated = await db.withTransaction(async (client) => {
      const { rows } = await client.query(
        `UPDATE categories
         SET name = $1, slug = $2, description = $3, icon_key = $4,
             image_url = NULLIF($5, ''), image_public_id = NULLIF($6, ''),
             is_active = $7, updated_at = NOW()
         WHERE id = $8
         RETURNING *`,
        [
          name,
          slugify(name) || existing.slug,
          description,
          iconKey,
          imageUrl || '',
          imagePublicId || '',
          isActive,
          existing.id,
        ]
      );
      await logAdminAudit(client, req, 'CATEGORY_UPDATED', 'categories', existing.id, { name, isActive });
      return rows[0];
    });

    if (existing.image_public_id && imagePublicId && existing.image_public_id !== imagePublicId) {
      await deleteCloudinaryAssetIfChanged(existing.image_public_id, imagePublicId);
    }

    return res.json({
      success: true,
      message: 'Category updated.',
      category: updated,
    });
  } catch (err) {
    console.error('[Admin] Update category error:', err);
    return res.status(500).json({ success: false, message: 'Failed to update category.' });
  }
});

router.delete('/categories/:id', async (req, res) => {
  try {
    const existingRes = await db.query('SELECT * FROM categories WHERE id = $1', [req.params.id]);
    if (existingRes.rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Category not found.' });
    }
    const existing = existingRes.rows[0];

    const linkedRes = await db.query(
      'SELECT COUNT(*)::int AS cnt FROM services WHERE category_id = $1',
      [existing.id]
    );
    if ((linkedRes.rows[0]?.cnt || 0) > 0) {
      return res.status(409).json({
        success: false,
        message: 'Cannot delete category while active or existing services belong to it. Deactivate it instead.',
      });
    }

    await db.withTransaction(async (client) => {
      await client.query('DELETE FROM categories WHERE id = $1', [existing.id]);
      await logAdminAudit(client, req, 'CATEGORY_DELETED', 'categories', existing.id, {
        name: existing.name,
      });
    });

    if (existing.image_public_id) {
      await deleteCloudinaryAssetIfChanged(existing.image_public_id, '');
    }

    return res.json({ success: true, message: 'Category deleted.' });
  } catch (err) {
    console.error('[Admin] Delete category error:', err);
    return res.status(500).json({ success: false, message: 'Failed to delete category.' });
  }
});

router.get('/complaints', async (req, res) => {
  try {
    const status = String(req.query.status || '').trim();
    const search = String(req.query.search || '').trim();
    const page = Math.max(1, Number(req.query.page || 1));
    const limit = Math.min(Math.max(1, Number(req.query.limit || 20)), 50);
    const offset = (page - 1) * limit;

    const conditions = [];
    const params = [];
    if (status && status.toLowerCase() !== 'all') {
      params.push(status);
      conditions.push(`LOWER(cp.status) = LOWER($${params.length})`);
    }
    if (search) {
      params.push(`%${search}%`);
      conditions.push(
        `(cp.subject ILIKE $${params.length} OR cp.complaint_code ILIKE $${params.length} OR cu.full_name ILIKE $${params.length})`
      );
    }

    const whereClause = conditions.length > 0 ? `WHERE ${conditions.join(' AND ')}` : '';
    const countRes = await db.query(
      `SELECT COUNT(*)::int AS total FROM complaints cp JOIN users cu ON cu.id = cp.customer_id ${whereClause}`,
      params
    );
    const total = countRes.rows[0]?.total || 0;

    const { rows } = await db.query(
      `SELECT cp.*, cu.full_name AS customer_name, cu.email AS customer_email,
              COALESCE(NULLIF(pp.business_name, ''), pu.full_name) AS provider_name,
              s.title AS service_title,
              hu.full_name AS handled_by_name
       FROM complaints cp
       JOIN users cu ON cu.id = cp.customer_id
       LEFT JOIN users pu ON pu.id = cp.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = pu.id
       LEFT JOIN bookings b ON b.id = cp.booking_id
       LEFT JOIN services s ON s.id = b.service_id
       LEFT JOIN users hu ON hu.id = cp.handled_by
       ${whereClause}
       ORDER BY cp.created_at DESC
       LIMIT $${params.length + 1} OFFSET $${params.length + 2}`,
      [...params, limit, offset]
    );

    return res.json({
      success: true,
      complaints: rows,
      pagination: buildPagination(page, limit, total),
    });
  } catch (err) {
    console.error('[Admin] Complaints list error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load complaints.' });
  }
});

router.get('/complaints/:id', async (req, res) => {
  try {
    const { rows } = await db.query(
      `SELECT cp.*, cu.full_name AS customer_name, cu.email AS customer_email,
              COALESCE(NULLIF(pp.business_name, ''), pu.full_name) AS provider_name,
              s.title AS service_title,
              hu.full_name AS handled_by_name
       FROM complaints cp
       JOIN users cu ON cu.id = cp.customer_id
       LEFT JOIN users pu ON pu.id = cp.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = pu.id
       LEFT JOIN bookings b ON b.id = cp.booking_id
       LEFT JOIN services s ON s.id = b.service_id
       LEFT JOIN users hu ON hu.id = cp.handled_by
       WHERE cp.id = $1`,
      [req.params.id]
    );
    if (rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Complaint not found.' });
    }
    const complaint = rows[0];
    const [evRes, histRes, completionEvRes] = await Promise.all([
      db.query(
        `SELECT id, uploader_role, file_url, public_id, mime_type, caption, created_at
         FROM complaint_evidence
         WHERE complaint_id = $1
         ORDER BY created_at DESC`,
        [complaint.id]
      ),
      db.query(
        `SELECT status, note, actor_role, created_at
         FROM complaint_history
         WHERE complaint_id = $1
         ORDER BY created_at ASC`,
        [complaint.id]
      ),
      complaint.booking_id
        ? db.query(
            `SELECT id, file_url, public_id, mime_type, caption, created_at
             FROM booking_completion_evidence
             WHERE booking_id = $1
             ORDER BY created_at DESC`,
            [complaint.booking_id]
          )
        : Promise.resolve({ rows: [] }),
    ]);

    complaint.evidence = [
      ...evRes.rows.map((ev) => ({
        id: ev.id,
        uploader_role: ev.uploader_role,
        url: getSignedDocumentUrl(ev.public_id, 'image', ev.file_url),
        mime_type: ev.mime_type || '',
        caption: ev.caption || '',
        created_at: ev.created_at,
      })),
      ...completionEvRes.rows.map((ev) => ({
        id: ev.id,
        uploader_role: 'provider_completion',
        url: getSignedDocumentUrl(ev.public_id, 'image', ev.file_url),
        mime_type: ev.mime_type || '',
        caption: ev.caption || 'Service completion evidence',
        created_at: ev.created_at,
      })),
    ];
    complaint.history = histRes.rows;

    return res.json({ success: true, complaint });
  } catch (err) {
    console.error('[Admin] Complaint detail error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load complaint details.' });
  }
});

router.patch('/complaints/:id', async (req, res) => {
  try {
    const status = String(req.body.status || '').trim();
    const adminNotes = String(req.body.admin_notes || '').trim();
    const resolutionSummary = String(req.body.resolution_summary || '').trim();

    if (!['Open', 'Under Review', 'Resolved', 'Rejected'].includes(status)) {
      return res.status(400).json({ success: false, message: 'Invalid complaint status.' });
    }

    const updated = await db.withTransaction(async (client) => {
      const existingRes = await client.query(
        'SELECT * FROM complaints WHERE id = $1 FOR UPDATE',
        [req.params.id]
      );
      if (existingRes.rows.length === 0) {
        return { notFound: true };
      }
      const existing = existingRes.rows[0];
      if (['Resolved', 'Rejected'].includes(existing.status)) {
        const err = new Error(`Dispute is already closed as "${existing.status}" and cannot be modified.`);
        err.statusCode = 409;
        throw err;
      }

      const resolvedAtSql = ['Resolved', 'Rejected'].includes(status) ? 'NOW()' : 'NULL';
      const { rows } = await client.query(
        `UPDATE complaints
         SET status = $1,
             admin_notes = $2,
             resolution_summary = $3,
             handled_by = $4,
             resolved_at = ${resolvedAtSql},
             updated_at = NOW()
         WHERE id = $5
         RETURNING *`,
        [status, adminNotes, resolutionSummary, req.user.id, req.params.id]
      );
      await client.query(
        `INSERT INTO complaint_history (complaint_id, status, note, changed_by, actor_role)
         VALUES ($1, $2, $3, $4, 'admin')`,
        [
          req.params.id,
          status,
          resolutionSummary || adminNotes || `Admin updated status to ${status}`,
          req.user.id,
        ]
      );
      await logAdminAudit(client, req, 'COMPLAINT_UPDATED', 'complaints', req.params.id, {
        previous_status: existing.status,
        status,
      });
      return { row: rows[0] };
    });

    if (updated.notFound) {
      return res.status(404).json({ success: false, message: 'Complaint not found.' });
    }

    const comp = updated.row;
    if (['Under Review', 'Resolved', 'Rejected'].includes(status)) {
      const notifType = status === 'Under Review' ? 'complaint_under_review' : 'complaint_update';
      createAndSendNotification({
        userId: comp.customer_id,
        title: `Dispute ${status}`,
        message: `Your dispute "${comp.subject}" is now ${status}.`,
        type: notifType,
        categoryTag: 'Dispute',
        referenceId: comp.id,
      }).catch((err) => console.warn('[Notify] Complaint notify failed:', err.message));

      if (comp.provider_id) {
        createAndSendNotification({
          userId: comp.provider_id,
          title: `Dispute ${status}`,
          message: `Dispute ${comp.complaint_code} ("${comp.subject}") is now ${status}.`,
          type: notifType,
          categoryTag: 'Dispute',
          referenceId: comp.id,
        }).catch((err) => console.warn('[Notify] Provider dispute notify failed:', err.message));
      }
    }

    return res.json({
      success: true,
      message: 'Complaint updated.',
      complaint: comp,
    });
  } catch (err) {
    const status = Number(err.statusCode || 500);
    if (status >= 400 && status < 500) {
      return res.status(status).json({ success: false, message: err.message });
    }
    console.error('[Admin] Complaint update error:', err);
    return res.status(500).json({ success: false, message: 'Failed to update complaint.' });
  }
});

router.get('/bookings', async (req, res) => {
  try {
    const search = String(req.query.search || '').trim();
    const status = String(req.query.status || '').trim();
    const page = Math.max(1, Number(req.query.page || 1));
    const limit = Math.min(Math.max(1, Number(req.query.limit || 20)), 50);
    const offset = (page - 1) * limit;

    const conditions = [];
    const params = [];
    if (status && status.toLowerCase() !== 'all') {
      params.push(status);
      conditions.push(`LOWER(b.status) = LOWER($${params.length})`);
    }
    if (search) {
      params.push(`%${search}%`);
      conditions.push(
        `(s.title ILIKE $${params.length} OR cu.full_name ILIKE $${params.length} OR pu.full_name ILIKE $${params.length} OR b.booking_code ILIKE $${params.length})`
      );
    }

    const whereClause = conditions.length > 0 ? `WHERE ${conditions.join(' AND ')}` : '';
    const countRes = await db.query(
      `SELECT COUNT(*)::int AS total
       FROM bookings b
       LEFT JOIN services s ON s.id = b.service_id
       LEFT JOIN service_packages sp ON sp.id = b.package_id
       JOIN users cu ON cu.id = b.customer_id
       JOIN users pu ON pu.id = b.provider_id
       ${whereClause}`,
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
       ${whereClause}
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
    console.error('[Admin] Bookings list error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load bookings.' });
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
    const historyRes = await db.query(
      'SELECT status, note, created_at FROM booking_status_history WHERE booking_id = $1 ORDER BY created_at ASC',
      [rows[0].id]
    );
    return res.json({
      success: true,
      booking: formatBookingRow(rows[0], historyRes.rows),
    });
  } catch (err) {
    console.error('[Admin] Booking detail error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load booking details.' });
  }
});

router.get('/reports', async (req, res) => {
  try {
    const startDate = String(req.query.start_date || '2000-01-01').slice(0, 10);
    const endDate = String(req.query.end_date || '2099-12-31').slice(0, 10);

    const summaryRes = await db.query(
      `SELECT
         (SELECT COUNT(*)::int FROM users WHERE role = 'customer') AS total_customers,
         (SELECT COUNT(*)::int FROM users WHERE role = 'provider') AS total_providers,
         (SELECT COUNT(*)::int FROM users WHERE created_at::date BETWEEN $1::date AND $2::date) AS new_registrations,
         (SELECT COUNT(*)::int FROM bookings WHERE created_at::date BETWEEN $1::date AND $2::date) AS total_bookings,
         (SELECT COUNT(*)::int FROM bookings WHERE status = 'Completed' AND created_at::date BETWEEN $1::date AND $2::date) AS completed_bookings,
         (SELECT COUNT(*)::int FROM bookings WHERE status = 'Cancelled' AND created_at::date BETWEEN $1::date AND $2::date) AS cancelled_bookings,
         (SELECT COUNT(*)::int FROM bookings WHERE status = 'Rejected' AND created_at::date BETWEEN $1::date AND $2::date) AS rejected_bookings`,
      [startDate, endDate]
    );

    const popularityRes = await db.query(
      `SELECT c.id AS category_id, c.name AS category_name,
              COUNT(DISTINCT s.id)::int AS service_count,
              COUNT(b.id)::int AS booking_count
       FROM categories c
       LEFT JOIN services s ON s.category_id = c.id
       LEFT JOIN bookings b ON b.service_id = s.id AND b.created_at::date BETWEEN $1::date AND $2::date
       GROUP BY c.id
       ORDER BY booking_count DESC, service_count DESC`,
      [startDate, endDate]
    );

    return res.json({
      success: true,
      report: {
        start_date: startDate,
        end_date: endDate,
        ...summaryRes.rows[0],
        category_popularity: popularityRes.rows,
      },
    });
  } catch (err) {
    console.error('[Admin] Reports error:', err);
    return res.status(500).json({ success: false, message: 'Failed to generate report.' });
  }
});

router.get('/profile', async (req, res) => {
  return res.json({
    success: true,
    user: serializeUser(req.user),
  });
});

router.put('/profile', async (req, res) => {
  try {
    const fullName = String(req.body.full_name || req.user.full_name).trim();
    const phone = String(req.body.phone || req.user.phone || '').trim();
    if (fullName.length < 2) {
      return res.status(400).json({ success: false, message: 'Full name is required.' });
    }

    // Never allow client role escalation
    const { rows } = await db.query(
      `UPDATE users SET full_name = $1, phone = $2, updated_at = NOW()
       WHERE id = $3
       RETURNING id, full_name, email, phone, role, avatar_url, avatar_public_id, is_verified, is_active, created_at`,
      [fullName, phone, req.user.id]
    );

    return res.json({
      success: true,
      message: 'Profile updated.',
      user: serializeUser(rows[0]),
    });
  } catch (err) {
    console.error('[Admin] Profile update error:', err);
    return res.status(500).json({ success: false, message: 'Failed to update admin profile.' });
  }
});

router.patch('/profile/password', async (req, res) => {
  try {
    const currentPassword = String(req.body.current_password || '');
    const newPassword = String(req.body.new_password || '');
    const confirmPassword = String(req.body.confirm_password || '');

    if (!currentPassword || newPassword.length < 6 || newPassword !== confirmPassword) {
      return res.status(400).json({
        success: false,
        message: 'Valid current password and matching new password (min 6 chars) are required.',
      });
    }

    const { rows } = await db.query('SELECT password_hash FROM users WHERE id = $1', [req.user.id]);
    const valid = rows.length > 0 && (await bcrypt.compare(currentPassword, rows[0].password_hash));
    if (!valid) {
      return res.status(401).json({ success: false, message: 'Current password is incorrect.' });
    }

    const hash = await bcrypt.hash(newPassword, 10);
    await db.query('UPDATE users SET password_hash = $1, updated_at = NOW() WHERE id = $2', [
      hash,
      req.user.id,
    ]);

    return res.json({ success: true, message: 'Password changed successfully.' });
  } catch (err) {
    console.error('[Admin] Password update error:', err);
    return res.status(500).json({ success: false, message: 'Failed to change password.' });
  }
});

module.exports = router;
