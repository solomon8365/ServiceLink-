const express = require('express');
const db = require('../config/db');
const { authenticateJWT, requireRole } = require('../middleware/auth');
const { validateComplaintPayload } = require('../utils/bookingValidation');
const { createAndSendNotification, notifyAllAdmins } = require('../services/notificationService');
const { getSignedDocumentUrl } = require('../services/mediaService');

const router = express.Router();

const ALLOWED_COMPLAINT_CATEGORIES = new Set([
  'incomplete_work',
  'poor_quality',
  'no_show',
  'overcharge',
  'damage',
  'behavior',
  'other',
]);

function buildComplaintCode() {
  return `CMP-${Date.now().toString().slice(-8)}`;
}

function isUuid(value) {
  return /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(String(value || ''));
}

router.post('/', authenticateJWT, requireRole('customer'), async (req, res) => {
  try {
    const { subject, description } = validateComplaintPayload({
      subject: req.body.subject,
      description: req.body.description,
    });

    const rawCategory = String(req.body.category || 'other').trim().toLowerCase();
    const category = ALLOWED_COMPLAINT_CATEGORIES.has(rawCategory) ? rawCategory : 'other';
    const evidenceItems = Array.isArray(req.body.evidence) ? req.body.evidence.slice(0, 5) : [];

    const providerIdRaw = req.body.provider_id;
    const bookingIdRaw = req.body.booking_id;
    const providerId = providerIdRaw ? String(providerIdRaw).trim() : null;
    const bookingId = bookingIdRaw ? String(bookingIdRaw).trim() : null;

    if (providerId && !isUuid(providerId)) {
      return res.status(400).json({ success: false, message: 'Invalid provider_id.' });
    }
    if (bookingId && !isUuid(bookingId)) {
      return res.status(400).json({ success: false, message: 'Invalid booking_id.' });
    }

    let resolvedProviderId = providerId || null;

    if (bookingId) {
      const bookingRes = await db.query(
        `SELECT id, customer_id, provider_id
         FROM bookings
         WHERE id = $1`,
        [bookingId]
      );
      if (bookingRes.rows.length === 0) {
        return res.status(404).json({ success: false, message: 'Referenced booking was not found.' });
      }
      const booking = bookingRes.rows[0];
      if (booking.customer_id !== req.user.id) {
        return res.status(403).json({ success: false, message: 'You can only submit complaints for your own bookings.' });
      }
      if (providerId && booking.provider_id !== providerId) {
        return res.status(400).json({ success: false, message: 'provider_id does not match the referenced booking.' });
      }
      if (!resolvedProviderId) {
        resolvedProviderId = booking.provider_id || null;
      }
    }

    if (resolvedProviderId) {
      const provRes = await db.query(
        `SELECT id FROM users WHERE id = $1 AND role = 'provider'`,
        [resolvedProviderId]
      );
      if (provRes.rows.length === 0) {
        return res.status(400).json({ success: false, message: 'Referenced provider was not found.' });
      }
    }

    const complaintCode = buildComplaintCode();
    const complaint = await db.withTransaction(async (client) => {
      const { rows } = await client.query(
        `INSERT INTO complaints (
           complaint_code, customer_id, provider_id, booking_id, category, subject, description, status
         )
         VALUES ($1, $2, $3, $4, $5, $6, $7, 'Open')
         RETURNING *`,
        [complaintCode, req.user.id, resolvedProviderId, bookingId, category, subject, description]
      );
      const inserted = rows[0];

      for (const ev of evidenceItems) {
        const fileUrl = String(ev?.file_url || ev?.url || '').trim();
        const publicId = String(ev?.public_id || '').trim();
        const mimeType = String(ev?.mime_type || 'image/jpeg').trim();
        const caption = String(ev?.caption || '').trim().slice(0, 200);
        if (fileUrl.startsWith('https://')) {
          await client.query(
            `INSERT INTO complaint_evidence (
               complaint_id, uploaded_by, uploader_role, file_url, public_id, mime_type, caption
             )
             VALUES ($1, $2, 'customer', $3, $4, $5, $6)`,
            [inserted.id, req.user.id, fileUrl, publicId, mimeType, caption]
          );
        }
      }

      if (bookingId) {
        await client.query(
          `UPDATE bookings SET quality_status = 'disputed', updated_at = NOW() WHERE id = $1`,
          [bookingId]
        );
      }

      await client.query(
        `INSERT INTO complaint_history (complaint_id, status, note, changed_by, actor_role)
         VALUES ($1, 'Open', $2, $3, 'customer')`,
        [inserted.id, `Dispute opened (${category}): ${subject}`, req.user.id]
      );

      return inserted;
    });

    notifyAllAdmins({
      title: 'New Customer Dispute',
      message: `${req.user.full_name || 'A customer'} submitted ${complaint.complaint_code}: ${subject}`,
      type: 'complaint_new',
      categoryTag: 'Complaint',
      referenceId: String(complaint.id),
      data: {
        complaint_id: String(complaint.id),
        complaint_code: String(complaint.complaint_code || ''),
        booking_id: bookingId ? String(bookingId) : '',
      },
    }).catch((err) => console.warn('[Notify] New complaint notify failed:', err.message));

    if (resolvedProviderId) {
      createAndSendNotification({
        userId: resolvedProviderId,
        title: 'Dispute Opened',
        message: `A customer opened dispute ${complaint.complaint_code}: ${subject}`,
        type: 'dispute_opened',
        categoryTag: 'Dispute',
        referenceId: String(complaint.id),
        data: { complaint_id: String(complaint.id), booking_id: bookingId ? String(bookingId) : '' },
      }).catch((err) => console.warn('[Notify] Provider dispute notify failed:', err.message));
    }

    return res.status(201).json({
      success: true,
      message: 'Dispute submitted successfully.',
      complaint,
    });
  } catch (err) {
    if (err && err.code === '23505') {
      return res.status(409).json({
        success: false,
        message: 'An active dispute already exists for this booking.',
      });
    }
    const status = Number(err.statusCode || 500);
    if (status >= 400 && status < 500) {
      return res.status(status).json({ success: false, message: err.message || 'Invalid complaint.' });
    }
    console.error('[Customer] Complaint submit error:', err);
    return res.status(500).json({ success: false, message: 'Failed to submit complaint.' });
  }
});

router.get('/my', authenticateJWT, requireRole('customer'), async (req, res) => {
  try {
    const page = Math.max(1, Number(req.query.page || 1));
    const limit = Math.min(Math.max(1, Number(req.query.limit || 20)), 50);
    const offset = (page - 1) * limit;

    const countRes = await db.query(
      `SELECT COUNT(*)::int AS total FROM complaints WHERE customer_id = $1`,
      [req.user.id]
    );
    const total = countRes.rows[0]?.total || 0;

    const { rows } = await db.query(
      `SELECT cp.*, COALESCE(NULLIF(pp.business_name, ''), pu.full_name) AS provider_name,
              s.title AS service_title
       FROM complaints cp
       LEFT JOIN users pu ON pu.id = cp.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = pu.id
       LEFT JOIN bookings b ON b.id = cp.booking_id
       LEFT JOIN services s ON s.id = b.service_id
       WHERE cp.customer_id = $1
       ORDER BY cp.created_at DESC
       LIMIT $2 OFFSET $3`,
      [req.user.id, limit, offset]
    );

    return res.json({
      success: true,
      complaints: rows,
      pagination: {
        page,
        limit,
        total,
        total_pages: Math.max(1, Math.ceil(total / limit)),
      },
    });
  } catch (err) {
    console.error('[Customer] Complaint history error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load complaints.' });
  }
});

router.get('/:id', authenticateJWT, async (req, res) => {
  try {
    const { rows } = await db.query(
      `SELECT cp.*, cu.full_name AS customer_name,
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
      return res.status(404).json({ success: false, message: 'Dispute not found.' });
    }
    const complaint = rows[0];
    const allowed =
      req.user.role === 'admin' ||
      complaint.customer_id === req.user.id ||
      complaint.provider_id === req.user.id;
    if (!allowed) {
      return res.status(403).json({ success: false, message: 'Access denied for this dispute.' });
    }

    const [evRes, histRes] = await Promise.all([
      db.query(
        `SELECT id, uploaded_by, uploader_role, file_url, public_id, mime_type, caption, created_at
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
    ]);

    return res.json({
      success: true,
      complaint: {
        ...complaint,
        evidence: evRes.rows.map((ev) => ({
          id: ev.id,
          uploader_role: ev.uploader_role,
          url: getSignedDocumentUrl(ev.public_id, 'image', ev.file_url),
          mime_type: ev.mime_type || '',
          caption: ev.caption || '',
          created_at: ev.created_at,
        })),
        history: histRes.rows,
      },
    });
  } catch (err) {
    console.error('[Dispute] Detail error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load dispute details.' });
  }
});

router.post('/:id/evidence', authenticateJWT, requireRole('customer', 'provider'), async (req, res) => {
  try {
    const fileUrl = String(req.body?.file_url || req.body?.url || '').trim();
    const publicId = String(req.body?.public_id || '').trim();
    const mimeType = String(req.body?.mime_type || 'image/jpeg').trim();
    const caption = String(req.body?.caption || '').trim().slice(0, 200);

    if (!fileUrl.startsWith('https://')) {
      return res.status(400).json({ success: false, message: 'A valid HTTPS file_url is required.' });
    }

    const { rows } = await db.query(
      `SELECT id, customer_id, provider_id, status FROM complaints WHERE id = $1`,
      [req.params.id]
    );
    if (rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Dispute not found.' });
    }
    const complaint = rows[0];
    const isCustomer = req.user.role === 'customer' && complaint.customer_id === req.user.id;
    const isProvider = req.user.role === 'provider' && complaint.provider_id === req.user.id;
    if (!isCustomer && !isProvider) {
      return res.status(403).json({ success: false, message: 'You are not a participant in this dispute.' });
    }
    if (!['Open', 'Under Review'].includes(complaint.status)) {
      return res.status(409).json({
        success: false,
        message: 'Cannot attach evidence to a closed dispute.',
      });
    }

    const evidence = await db.withTransaction(async (client) => {
      const ins = await client.query(
        `INSERT INTO complaint_evidence (
           complaint_id, uploaded_by, uploader_role, file_url, public_id, mime_type, caption
         )
         VALUES ($1, $2, $3, $4, $5, $6, $7)
         RETURNING *`,
        [complaint.id, req.user.id, req.user.role, fileUrl, publicId, mimeType, caption]
      );
      await client.query(
        `INSERT INTO complaint_history (complaint_id, status, note, changed_by, actor_role)
         VALUES ($1, $2, $3, $4, $5)`,
        [
          complaint.id,
          complaint.status,
          caption ? `Evidence added: ${caption}` : 'Supporting evidence uploaded',
          req.user.id,
          req.user.role,
        ]
      );
      return ins.rows[0];
    });

    return res.status(201).json({
      success: true,
      message: 'Evidence added to dispute.',
      evidence: {
        id: evidence.id,
        uploader_role: evidence.uploader_role,
        url: getSignedDocumentUrl(evidence.public_id, 'image', evidence.file_url),
        caption: evidence.caption || '',
        created_at: evidence.created_at,
      },
    });
  } catch (err) {
    console.error('[Dispute] Add evidence error:', err);
    return res.status(500).json({ success: false, message: 'Failed to attach dispute evidence.' });
  }
});

router.get('/:id/evidence/:evidenceId/access', authenticateJWT, async (req, res) => {
  try {
    const { rows } = await db.query(
      `SELECT e.id, e.file_url, e.public_id, e.caption, c.customer_id, c.provider_id
       FROM complaint_evidence e
       JOIN complaints c ON c.id = e.complaint_id
       WHERE e.id = $1 AND e.complaint_id = $2`,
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
    console.error('[Dispute] Evidence access error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load evidence URL.' });
  }
});

module.exports = router;
