const express = require('express');
const bcrypt = require('bcryptjs');
const db = require('../config/db');
const { authenticateJWT } = require('../middleware/auth');
const { notifyAllAdmins } = require('../services/notificationService');
const { serializeUser } = require('./authRoutes');

const router = express.Router();

const DEFAULT_NOTIFICATION_PREFS = {
  booking_updates: true,
  provider_responses: true,
  messages: true,
  reminders: true,
  promotions: false,
};

const ALLOWED_THEMES = new Set(['light', 'dark', 'system']);
const ALLOWED_LANGUAGES = new Set(['en', 'am']);
const ALLOWED_DATE_FORMATS = new Set(['yyyy-MM-dd', 'dd/MM/yyyy', 'MMM dd, yyyy']);
const ALLOWED_CURRENCIES = new Set(['ETB', 'USD']);

function sanitizeNotificationPrefs(raw) {
  const src = raw && typeof raw === 'object' ? raw : {};
  return {
    booking_updates:
      src.booking_updates !== undefined ? Boolean(src.booking_updates) : DEFAULT_NOTIFICATION_PREFS.booking_updates,
    provider_responses:
      src.provider_responses !== undefined
        ? Boolean(src.provider_responses)
        : DEFAULT_NOTIFICATION_PREFS.provider_responses,
    messages: src.messages !== undefined ? Boolean(src.messages) : DEFAULT_NOTIFICATION_PREFS.messages,
    reminders: src.reminders !== undefined ? Boolean(src.reminders) : DEFAULT_NOTIFICATION_PREFS.reminders,
    promotions: src.promotions !== undefined ? Boolean(src.promotions) : DEFAULT_NOTIFICATION_PREFS.promotions,
  };
}

router.get('/users/me/settings', authenticateJWT, async (req, res) => {
  try {
    const [prefRes, devRes, delRes] = await Promise.all([
      db.query(
        `SELECT notification_prefs, theme_mode, language, date_format, currency_display
         FROM user_preferences
         WHERE user_id = $1`,
        [req.user.id]
      ),
      db.query(
        `SELECT COUNT(*)::int AS active_devices
         FROM user_devices
         WHERE user_id = $1 AND is_active = TRUE`,
        [req.user.id]
      ),
      db.query(
        `SELECT status
         FROM account_deletion_requests
         WHERE user_id = $1
         ORDER BY created_at DESC
         LIMIT 1`,
        [req.user.id]
      ),
    ]);

    const row = prefRes.rows[0];
    return res.json({
      success: true,
      settings: {
        notification_preferences: sanitizeNotificationPrefs(row?.notification_prefs),
        theme_mode: row?.theme_mode || 'system',
        language: row?.language || 'en',
        date_format: row?.date_format || 'yyyy-MM-dd',
        currency_display: row?.currency_display || 'ETB',
        active_devices: Number(devRes.rows[0]?.active_devices || 0),
        deletion_request_status: delRes.rows[0]?.status || '',
      },
    });
  } catch (err) {
    console.error('[Settings] Get settings error:', err);
    return res.status(500).json({ success: false, message: 'Failed to load settings.' });
  }
});

router.put('/users/me/settings', authenticateJWT, async (req, res) => {
  try {
    const body = req.body && typeof req.body === 'object' ? req.body : {};
    const themeMode = String(body.theme_mode || 'system').trim().toLowerCase();
    const language = String(body.language || 'en').trim().toLowerCase();
    const dateFormat = String(body.date_format || 'yyyy-MM-dd').trim();
    const currencyDisplay = String(body.currency_display || 'ETB').trim().toUpperCase();

    if (!ALLOWED_THEMES.has(themeMode)) {
      return res.status(400).json({ success: false, message: 'Invalid theme_mode (light, dark, or system).' });
    }
    if (!ALLOWED_LANGUAGES.has(language)) {
      return res.status(400).json({ success: false, message: 'Invalid language (en or am).' });
    }
    if (!ALLOWED_DATE_FORMATS.has(dateFormat)) {
      return res.status(400).json({ success: false, message: 'Invalid date_format.' });
    }
    if (!ALLOWED_CURRENCIES.has(currencyDisplay)) {
      return res.status(400).json({ success: false, message: 'Invalid currency_display (ETB or USD).' });
    }

    const notificationPrefs = sanitizeNotificationPrefs(body.notification_preferences);

    const { rows } = await db.query(
      `INSERT INTO user_preferences (
         user_id, notification_prefs, theme_mode, language, date_format, currency_display, updated_at
       )
       VALUES ($1, $2::jsonb, $3, $4, $5, $6, NOW())
       ON CONFLICT (user_id)
       DO UPDATE SET
         notification_prefs = EXCLUDED.notification_prefs,
         theme_mode = EXCLUDED.theme_mode,
         language = EXCLUDED.language,
         date_format = EXCLUDED.date_format,
         currency_display = EXCLUDED.currency_display,
         updated_at = NOW()
       RETURNING notification_prefs, theme_mode, language, date_format, currency_display`,
      [req.user.id, JSON.stringify(notificationPrefs), themeMode, language, dateFormat, currencyDisplay]
    );

    const saved = rows[0];
    return res.json({
      success: true,
      message: 'Settings saved.',
      settings: {
        notification_preferences: sanitizeNotificationPrefs(saved.notification_prefs),
        theme_mode: saved.theme_mode,
        language: saved.language,
        date_format: saved.date_format,
        currency_display: saved.currency_display,
      },
    });
  } catch (err) {
    console.error('[Settings] Save settings error:', err);
    return res.status(500).json({ success: false, message: 'Failed to save settings.' });
  }
});

router.patch('/users/me/password', authenticateJWT, async (req, res) => {
  try {
    const currentPassword = String(req.body?.current_password || '');
    const newPassword = String(req.body?.new_password || '');
    const confirmPassword = String(req.body?.confirm_password || '');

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

    return res.json({ success: true, message: 'Password updated successfully.' });
  } catch (err) {
    console.error('[Settings] Change password error:', err);
    return res.status(500).json({ success: false, message: 'Failed to update password.' });
  }
});

router.patch('/users/me/email', authenticateJWT, async (req, res) => {
  try {
    const currentPassword = String(req.body?.current_password || '');
    const newEmail = String(req.body?.email || '').trim().toLowerCase();

    if (!currentPassword) {
      return res.status(400).json({ success: false, message: 'Current password is required.' });
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(newEmail)) {
      return res.status(400).json({ success: false, message: 'Please enter a valid email address.' });
    }

    const userRes = await db.query('SELECT password_hash FROM users WHERE id = $1', [req.user.id]);
    const valid = userRes.rows.length > 0 && (await bcrypt.compare(currentPassword, userRes.rows[0].password_hash));
    if (!valid) {
      return res.status(401).json({ success: false, message: 'Current password is incorrect.' });
    }

    const dupRes = await db.query('SELECT id FROM users WHERE LOWER(email) = $1 AND id <> $2', [
      newEmail,
      req.user.id,
    ]);
    if (dupRes.rows.length > 0) {
      return res.status(409).json({ success: false, message: 'This email address is already in use.' });
    }

    const { rows } = await db.query(
      `UPDATE users SET email = $1, updated_at = NOW()
       WHERE id = $2
       RETURNING id, full_name, email, phone, role, avatar_url, avatar_public_id, is_verified, is_active, created_at`,
      [newEmail, req.user.id]
    );

    return res.json({
      success: true,
      message: 'Email updated successfully.',
      user: serializeUser(rows[0]),
    });
  } catch (err) {
    console.error('[Settings] Change email error:', err);
    return res.status(500).json({ success: false, message: 'Failed to update email.' });
  }
});

router.post('/users/me/logout-all', authenticateJWT, async (req, res) => {
  try {
    await db.query('UPDATE user_devices SET is_active = FALSE, updated_at = NOW() WHERE user_id = $1', [
      req.user.id,
    ]);
    return res.json({ success: true, message: 'All active device sessions signed out.' });
  } catch (err) {
    console.error('[Settings] Logout all error:', err);
    return res.status(500).json({ success: false, message: 'Failed to sign out devices.' });
  }
});

router.post('/users/me/deletion-request', authenticateJWT, async (req, res) => {
  try {
    if (req.user.role === 'admin') {
      return res.status(403).json({
        success: false,
        message: 'Administrator accounts cannot submit self-deletion requests.',
      });
    }

    const currentPassword = String(req.body?.current_password || '');
    const reason = String(req.body?.reason || '').trim().slice(0, 1000);
    if (!currentPassword) {
      return res.status(400).json({ success: false, message: 'Current password is required.' });
    }

    const userRes = await db.query('SELECT password_hash FROM users WHERE id = $1', [req.user.id]);
    const valid = userRes.rows.length > 0 && (await bcrypt.compare(currentPassword, userRes.rows[0].password_hash));
    if (!valid) {
      return res.status(401).json({ success: false, message: 'Current password is incorrect.' });
    }

    const existingReq = await db.query(
      `SELECT id FROM account_deletion_requests WHERE user_id = $1 AND status = 'pending' LIMIT 1`,
      [req.user.id]
    );
    if (existingReq.rows.length > 0) {
      return res.status(409).json({
        success: false,
        message: 'An account deletion request is already pending review.',
      });
    }

    await db.query(
      `INSERT INTO account_deletion_requests (user_id, reason, status)
       VALUES ($1, $2, 'pending')`,
      [req.user.id, reason]
    );

    notifyAllAdmins({
      title: 'Account Deletion Request',
      message: `${req.user.full_name} (${req.user.role}) submitted an account deletion request.`,
      type: 'account_deletion_request',
      categoryTag: 'Account',
      referenceId: req.user.id,
    }).catch((err) => console.warn('[Notify] Admin deletion alert failed:', err.message));

    return res.status(201).json({
      success: true,
      message: 'Account deletion request submitted.',
      deletion_request_status: 'pending',
    });
  } catch (err) {
    console.error('[Settings] Deletion request error:', err);
    return res.status(500).json({ success: false, message: 'Failed to submit account deletion request.' });
  }
});

module.exports = {
  router,
  DEFAULT_NOTIFICATION_PREFS,
  sanitizeNotificationPrefs,
};
