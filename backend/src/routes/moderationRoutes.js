const express = require('express');
const db = require('../config/db');
const { authenticateJWT, requireRole } = require('../middleware/auth');
const { createAndSendNotification, notifyAllAdmins } = require('../services/notificationService');
const {
  ALLOWED_REPORT_REASONS,
  getModerationThresholds,
  countActiveServiceReports,
  evaluateServiceModeration,
} = require('../services/moderationService');

const router = express.Router();

// Customer: list own submitted service reports
router.get('/services/reports/my', authenticateJWT, requireRole('customer'), async (req, res) => {
  try {
    const { rows } = await db.query(
      `SELECT sr.*, s.title AS service_title, s.moderation_status AS service_moderation_status,
              COALESCE(NULLIF(pp.business_name, ''), pu.full_name) AS provider_name
       FROM service_reports sr
       JOIN services s ON s.id = sr.service_id
       JOIN users pu ON pu.id = s.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = pu.id
       WHERE sr.customer_id = $1
       ORDER BY sr.created_at DESC
       LIMIT 50`,
      [req.user.id]
    );
    return res.json({ success: true, reports: rows });
  } catch (err) {
    console.error('[Moderation] My reports error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load your service reports.' });
  }
});

// Customer: report a service listing
router.post('/services/:id/report', authenticateJWT, requireRole('customer'), async (req, res) => {
  try {
    const reason = String(req.body?.reason || '').trim().toLowerCase();
    const details = String(req.body?.details || '').trim();
    const evidenceUrl = req.body?.evidence_url ? String(req.body.evidence_url).trim() : null;
    const evidencePublicId = req.body?.evidence_public_id ? String(req.body.evidence_public_id).trim() : '';

    if (!ALLOWED_REPORT_REASONS.has(reason)) {
      return res.status(400).json({
        success: false,
        message: 'Invalid report reason.',
      });
    }
    if (details.length > 2000) {
      return res.status(400).json({
        success: false,
        message: 'Details must be 2000 characters or less.',
      });
    }

    const result = await db.withTransaction(async (client) => {
      const svcRes = await client.query(
        `SELECT id, provider_id, title, is_active, COALESCE(moderation_status, 'approved') AS moderation_status
         FROM services
         WHERE id = $1
         FOR UPDATE`,
        [req.params.id]
      );
      if (svcRes.rows.length === 0) {
        const err = new Error('Service not found.');
        err.statusCode = 404;
        throw err;
      }
      const service = svcRes.rows[0];
      if (service.provider_id === req.user.id) {
        const err = new Error('You cannot report your own service.');
        err.statusCode = 400;
        throw err;
      }

      const dupRes = await client.query(
        `SELECT id FROM service_reports WHERE service_id = $1 AND customer_id = $2`,
        [service.id, req.user.id]
      );
      if (dupRes.rows.length > 0) {
        const err = new Error('You have already reported this service.');
        err.statusCode = 409;
        throw err;
      }

      const insRes = await client.query(
        `INSERT INTO service_reports (service_id, customer_id, reason, details, evidence_url, evidence_public_id)
         VALUES ($1, $2, $3, $4, NULLIF($5, ''), $6)
         RETURNING *`,
        [service.id, req.user.id, reason, details, evidenceUrl || '', evidencePublicId]
      );

      const evalResult = await evaluateServiceModeration(client, service.id, service.moderation_status);
      return { report: insRes.rows[0], service, evalResult };
    });

    const { report, service, evalResult } = result;
    if (evalResult.transition === 'flagged') {
      notifyAllAdmins({
        title: 'Service Flagged for Review',
        message: `"${service.title}" reached ${evalResult.reportCount} unique customer reports.`,
        type: 'service_flagged',
        categoryTag: 'Moderation',
        referenceId: service.id,
      }).catch((e) => console.warn('[Notify] Flagged notify failed:', e.message));
    } else if (evalResult.transition === 'temporarily_suspended') {
      createAndSendNotification({
        userId: service.provider_id,
        title: 'Service Temporarily Suspended',
        message: `"${service.title}" was temporarily suspended due to ${evalResult.reportCount} customer reports. You may submit an appeal.`,
        type: 'service_suspended',
        categoryTag: 'Moderation',
        referenceId: service.id,
      }).catch((e) => console.warn('[Notify] Suspend notify failed:', e.message));

      notifyAllAdmins({
        title: 'Service Auto-Suspended',
        message: `"${service.title}" was automatically suspended (${evalResult.reportCount} reports).`,
        type: 'service_suspended',
        categoryTag: 'Moderation',
        referenceId: service.id,
      }).catch((e) => console.warn('[Notify] Admin suspend notify failed:', e.message));
    }

    return res.status(201).json({
      success: true,
      message: 'Report submitted.',
      report,
      moderation_status: evalResult.nextStatus,
    });
  } catch (err) {
    if (err.code === '23505') {
      return res.status(409).json({ success: false, message: 'You have already reported this service.' });
    }
    if (err.statusCode) {
      return res.status(err.statusCode).json({ success: false, message: err.message });
    }
    console.error('[Moderation] Submit report error:', err);
    return res.status(500).json({ success: false, message: 'Failed to submit service report.' });
  }
});

// Provider: view moderation status, events, and appeals for own service
router.get('/provider/services/:id/moderation', authenticateJWT, requireRole('provider'), async (req, res) => {
  try {
    const svcRes = await db.query(
      `SELECT id, provider_id, title, is_active,
              COALESCE(moderation_status, 'approved') AS moderation_status,
              COALESCE(moderation_reason, '') AS moderation_reason,
              moderated_at
       FROM services
       WHERE id = $1`,
      [req.params.id]
    );
    if (svcRes.rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Service not found.' });
    }
    if (svcRes.rows[0].provider_id !== req.user.id) {
      return res.status(403).json({ success: false, message: 'You do not own this service.' });
    }

    const eventsRes = await db.query(
      `SELECT id, action, actor_type, reason, report_count_snapshot, created_at
       FROM service_moderation_events
       WHERE service_id = $1
       ORDER BY created_at DESC
       LIMIT 30`,
      [req.params.id]
    );
    const appealsRes = await db.query(
      `SELECT id, message, evidence_url, status, admin_note, reviewed_at, created_at
       FROM service_moderation_appeals
       WHERE service_id = $1 AND provider_id = $2
       ORDER BY created_at DESC`,
      [req.params.id, req.user.id]
    );

    return res.json({
      success: true,
      service: svcRes.rows[0],
      events: eventsRes.rows,
      appeals: appealsRes.rows,
    });
  } catch (err) {
    console.error('[Moderation] Provider status error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load moderation details.' });
  }
});

// Provider: submit appeal for a flagged or temporarily suspended service
router.post('/provider/services/:id/appeal', authenticateJWT, requireRole('provider'), async (req, res) => {
  try {
    const message = String(req.body?.message || '').trim();
    const evidenceUrl = req.body?.evidence_url ? String(req.body.evidence_url).trim() : null;
    if (message.length < 10 || message.length > 2000) {
      return res.status(400).json({
        success: false,
        message: 'Appeal message must be between 10 and 2000 characters.',
      });
    }

    const result = await db.withTransaction(async (client) => {
      const svcRes = await client.query(
        `SELECT id, provider_id, title, COALESCE(moderation_status, 'approved') AS moderation_status
         FROM services
         WHERE id = $1
         FOR UPDATE`,
        [req.params.id]
      );
      if (svcRes.rows.length === 0) {
        const err = new Error('Service not found.');
        err.statusCode = 404;
        throw err;
      }
      const service = svcRes.rows[0];
      if (service.provider_id !== req.user.id) {
        const err = new Error('You do not own this service.');
        err.statusCode = 403;
        throw err;
      }
      if (!['flagged', 'temporarily_suspended'].includes(service.moderation_status)) {
        const err = new Error('Only flagged or temporarily suspended services can be appealed.');
        err.statusCode = 409;
        throw err;
      }

      const pendingRes = await client.query(
        `SELECT id FROM service_moderation_appeals WHERE service_id = $1 AND status = 'pending'`,
        [service.id]
      );
      if (pendingRes.rows.length > 0) {
        const err = new Error('An appeal is already pending review for this service.');
        err.statusCode = 409;
        throw err;
      }

      const appealRes = await client.query(
        `INSERT INTO service_moderation_appeals (service_id, provider_id, message, evidence_url)
         VALUES ($1, $2, $3, NULLIF($4, ''))
         RETURNING *`,
        [service.id, req.user.id, message, evidenceUrl || '']
      );
      await client.query(
        `INSERT INTO service_moderation_events (service_id, action, actor_type, actor_id, reason)
         VALUES ($1, 'appeal_submitted', 'provider', $2, $3)`,
        [service.id, req.user.id, message.slice(0, 300)]
      );
      return { appeal: appealRes.rows[0], service };
    });

    notifyAllAdmins({
      title: 'New Moderation Appeal',
      message: `Provider appealed moderation on "${result.service.title}".`,
      type: 'service_appeal_submitted',
      categoryTag: 'Moderation',
      referenceId: result.service.id,
    }).catch((e) => console.warn('[Notify] Appeal notify failed:', e.message));

    return res.status(201).json({
      success: true,
      message: 'Appeal submitted.',
      appeal: result.appeal,
    });
  } catch (err) {
    if (err.code === '23505') {
      return res.status(409).json({ success: false, message: 'An appeal is already pending review.' });
    }
    if (err.statusCode) {
      return res.status(err.statusCode).json({ success: false, message: err.message });
    }
    console.error('[Moderation] Submit appeal error:', err);
    return res.status(500).json({ success: false, message: 'Failed to submit appeal.' });
  }
});

// Admin: moderation queue
router.get('/admin/moderation/services', authenticateJWT, requireRole('admin'), async (req, res) => {
  try {
    const statusFilter = String(req.query.moderation_status || '').trim();
    const params = [];
    let whereClause = `WHERE COALESCE(s.moderation_status, 'approved') <> 'approved'`;
    if (statusFilter && ['flagged', 'temporarily_suspended', 'permanently_deactivated'].includes(statusFilter)) {
      params.push(statusFilter);
      whereClause = `WHERE s.moderation_status = $1`;
    }

    const { rows } = await db.query(
      `SELECT s.id, s.title, s.price, s.is_active,
              COALESCE(s.moderation_status, 'approved') AS moderation_status,
              COALESCE(s.moderation_reason, '') AS moderation_reason,
              s.moderated_at,
              COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS provider_name,
              COUNT(DISTINCT sr.id) FILTER (WHERE sr.status IN ('pending', 'validated'))::int AS active_report_count,
              COUNT(DISTINCT sma.id) FILTER (WHERE sma.status = 'pending')::int AS pending_appeal_count
       FROM services s
       JOIN users u ON u.id = s.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = u.id
       LEFT JOIN service_reports sr ON sr.service_id = s.id
       LEFT JOIN service_moderation_appeals sma ON sma.service_id = s.id
       ${whereClause}
       GROUP BY s.id, pp.business_name, u.full_name
       ORDER BY s.moderated_at DESC NULLS LAST, active_report_count DESC
       LIMIT 50`,
      params
    );

    const thresholds = await getModerationThresholds(db);
    return res.json({ success: true, services: rows, thresholds });
  } catch (err) {
    console.error('[Moderation] Admin queue error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load moderation queue.' });
  }
});

// Admin: full moderation details for a service
router.get('/admin/moderation/services/:id', authenticateJWT, requireRole('admin'), async (req, res) => {
  try {
    const svcRes = await db.query(
      `SELECT s.id, s.provider_id, s.title, s.description, s.price, s.is_active,
              COALESCE(s.moderation_status, 'approved') AS moderation_status,
              COALESCE(s.moderation_reason, '') AS moderation_reason,
              s.moderated_at,
              COALESCE(NULLIF(pp.business_name, ''), u.full_name) AS provider_name
       FROM services s
       JOIN users u ON u.id = s.provider_id
       LEFT JOIN provider_profiles pp ON pp.user_id = u.id
       WHERE s.id = $1`,
      [req.params.id]
    );
    if (svcRes.rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Service not found.' });
    }

    const [reportsRes, eventsRes, appealsRes] = await Promise.all([
      db.query(
        `SELECT sr.*, cu.full_name AS customer_name
         FROM service_reports sr
         JOIN users cu ON cu.id = sr.customer_id
         WHERE sr.service_id = $1
         ORDER BY sr.created_at DESC`,
        [req.params.id]
      ),
      db.query(
        `SELECT * FROM service_moderation_events WHERE service_id = $1 ORDER BY created_at DESC LIMIT 50`,
        [req.params.id]
      ),
      db.query(
        `SELECT * FROM service_moderation_appeals WHERE service_id = $1 ORDER BY created_at DESC`,
        [req.params.id]
      ),
    ]);

    return res.json({
      success: true,
      service: svcRes.rows[0],
      reports: reportsRes.rows,
      events: eventsRes.rows,
      appeals: appealsRes.rows,
    });
  } catch (err) {
    console.error('[Moderation] Admin detail error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load service moderation details.' });
  }
});

// Admin: approve (validate) or reject an individual customer report
router.patch('/admin/moderation/reports/:reportId', authenticateJWT, requireRole('admin'), async (req, res) => {
  try {
    const decision = String(req.body?.status || '').trim().toLowerCase();
    const note = String(req.body?.review_note || '').trim();
    if (!['validated', 'rejected'].includes(decision)) {
      return res.status(400).json({ success: false, message: 'status must be validated or rejected.' });
    }

    const updated = await db.withTransaction(async (client) => {
      const repRes = await client.query(
        `UPDATE service_reports
         SET status = $1, review_note = $2, reviewed_by = $3, reviewed_at = NOW(), updated_at = NOW()
         WHERE id = $4
         RETURNING *`,
        [decision, note, req.user.id, req.params.reportId]
      );
      if (repRes.rows.length === 0) return null;
      const report = repRes.rows[0];
      const activeCount = await countActiveServiceReports(client, report.service_id);
      const eventAction = decision === 'validated' ? 'report_validated' : 'report_rejected';

      await client.query(
        `INSERT INTO service_moderation_events (service_id, action, actor_type, actor_id, reason, report_count_snapshot)
         VALUES ($1, $2, 'admin', $3, $4, $5)`,
        [report.service_id, eventAction, req.user.id, note || `Report marked ${decision}`, activeCount]
      );
      await client.query(
        `INSERT INTO admin_audit_logs (admin_id, action_type, target_type, target_id, details, ip_address)
         VALUES ($1, $2, 'service_reports', $3, $4::jsonb, $5)`,
        [
          req.user.id,
          `SERVICE_REPORT_${decision.toUpperCase()}`,
          report.id,
          JSON.stringify({ service_id: report.service_id, status: decision, review_note: note }),
          req.ip || '',
        ]
      );
      return { report, activeCount };
    });

    if (!updated) {
      return res.status(404).json({ success: false, message: 'Report not found.' });
    }
    return res.json({ success: true, message: 'Report updated.', ...updated });
  } catch (err) {
    console.error('[Moderation] Admin report decision error:', err);
    return res.status(500).json({ success: false, message: 'Failed to update report.' });
  }
});

// Admin: restore, temporarily suspend, or permanently deactivate a service
router.patch('/admin/moderation/services/:id', authenticateJWT, requireRole('admin'), async (req, res) => {
  try {
    const action = String(req.body?.action || '').trim().toLowerCase();
    const reason = String(req.body?.reason || '').trim();
    if (!['restore', 'suspend', 'deactivate'].includes(action)) {
      return res.status(400).json({
        success: false,
        message: 'action must be restore, suspend, or deactivate.',
      });
    }
    if (['suspend', 'deactivate'].includes(action) && !reason) {
      return res.status(400).json({
        success: false,
        message: 'A reason is required when suspending or deactivating a service.',
      });
    }

    const nextStatus =
      action === 'restore'
        ? 'approved'
        : action === 'suspend'
          ? 'temporarily_suspended'
          : 'permanently_deactivated';
    const eventAction =
      action === 'restore'
        ? 'restored'
        : action === 'suspend'
          ? 'temporarily_suspended'
          : 'permanently_deactivated';

    const updated = await db.withTransaction(async (client) => {
      const { rows } = await client.query(
        `UPDATE services
         SET moderation_status = $1,
             moderation_reason = $2,
             moderated_at = NOW(),
             moderated_by = $3,
             is_active = CASE WHEN $1 = 'permanently_deactivated' THEN FALSE ELSE is_active END,
             updated_at = NOW()
         WHERE id = $4
         RETURNING *`,
        [nextStatus, action === 'restore' ? '' : reason, req.user.id, req.params.id]
      );
      if (rows.length === 0) return null;

      const activeCount = await countActiveServiceReports(client, req.params.id);
      await client.query(
        `INSERT INTO service_moderation_events (service_id, action, actor_type, actor_id, reason, report_count_snapshot)
         VALUES ($1, $2, 'admin', $3, $4, $5)`,
        [req.params.id, eventAction, req.user.id, reason || 'Admin decision', activeCount]
      );
      await client.query(
        `INSERT INTO admin_audit_logs (admin_id, action_type, target_type, target_id, details, ip_address)
         VALUES ($1, $2, 'services', $3, $4::jsonb, $5)`,
        [
          req.user.id,
          `SERVICE_${eventAction.toUpperCase()}`,
          req.params.id,
          JSON.stringify({ moderation_status: nextStatus, reason }),
          req.ip || '',
        ]
      );
      return rows[0];
    });

    if (!updated) {
      return res.status(404).json({ success: false, message: 'Service not found.' });
    }

    createAndSendNotification({
      userId: updated.provider_id,
      title:
        action === 'restore'
          ? 'Service Restored'
          : action === 'suspend'
            ? 'Service Temporarily Suspended'
            : 'Service Permanently Deactivated',
      message:
        action === 'restore'
          ? `"${updated.title}" has been restored to public listings.`
          : `"${updated.title}" was ${action === 'suspend' ? 'temporarily suspended' : 'permanently deactivated'}: ${reason}`,
      type: `service_${eventAction}`,
      categoryTag: 'Moderation',
      referenceId: updated.id,
    }).catch((e) => console.warn('[Notify] Service moderation notify failed:', e.message));

    return res.json({ success: true, message: 'Service moderation updated.', service: updated });
  } catch (err) {
    console.error('[Moderation] Admin service decision error:', err);
    return res.status(500).json({ success: false, message: 'Failed to update service moderation.' });
  }
});

// Admin: approve or reject a provider appeal
router.patch('/admin/moderation/appeals/:appealId', authenticateJWT, requireRole('admin'), async (req, res) => {
  try {
    const decision = String(req.body?.status || '').trim().toLowerCase();
    const note = String(req.body?.admin_note || '').trim();
    if (!['approved', 'rejected'].includes(decision)) {
      return res.status(400).json({ success: false, message: 'status must be approved or rejected.' });
    }

    const updated = await db.withTransaction(async (client) => {
      const appRes = await client.query(
        `UPDATE service_moderation_appeals
         SET status = $1, admin_note = $2, reviewed_by = $3, reviewed_at = NOW(), updated_at = NOW()
         WHERE id = $4 AND status = 'pending'
         RETURNING *`,
        [decision, note, req.user.id, req.params.appealId]
      );
      if (appRes.rows.length === 0) return null;
      const appeal = appRes.rows[0];

      if (decision === 'approved') {
        await client.query(
          `UPDATE services
           SET moderation_status = 'approved', moderation_reason = '', moderated_at = NOW(), moderated_by = $1, updated_at = NOW()
           WHERE id = $2`,
          [req.user.id, appeal.service_id]
        );
      }

      const activeCount = await countActiveServiceReports(client, appeal.service_id);
      await client.query(
        `INSERT INTO service_moderation_events (service_id, action, actor_type, actor_id, reason, report_count_snapshot)
         VALUES ($1, $2, 'admin', $3, $4, $5)`,
        [appeal.service_id, `appeal_${decision}`, req.user.id, note || `Appeal ${decision}`, activeCount]
      );
      await client.query(
        `INSERT INTO admin_audit_logs (admin_id, action_type, target_type, target_id, details, ip_address)
         VALUES ($1, $2, 'service_moderation_appeals', $3, $4::jsonb, $5)`,
        [
          req.user.id,
          `SERVICE_APPEAL_${decision.toUpperCase()}`,
          appeal.id,
          JSON.stringify({ service_id: appeal.service_id, status: decision, admin_note: note }),
          req.ip || '',
        ]
      );
      return appeal;
    });

    if (!updated) {
      return res.status(404).json({ success: false, message: 'Pending appeal not found.' });
    }

    createAndSendNotification({
      userId: updated.provider_id,
      title: decision === 'approved' ? 'Appeal Approved' : 'Appeal Rejected',
      message:
        decision === 'approved'
          ? 'Your service appeal was approved and your listing has been restored.'
          : `Your service appeal was rejected.${note ? ` Note: ${note}` : ''}`,
      type: 'appeal_reviewed',
      categoryTag: 'Moderation',
      referenceId: updated.service_id,
    }).catch((e) => console.warn('[Notify] Appeal review notify failed:', e.message));

    return res.json({ success: true, message: 'Appeal updated.', appeal: updated });
  } catch (err) {
    console.error('[Moderation] Admin appeal decision error:', err);
    return res.status(500).json({ success: false, message: 'Failed to update appeal.' });
  }
});

module.exports = router;
