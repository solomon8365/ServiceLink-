const express = require('express');
const db = require('../config/db');
const { authenticateJWT } = require('../middleware/auth');

const router = express.Router();

// Register or refresh an FCM device token for the authenticated user
router.post('/devices/fcm-token', authenticateJWT, async (req, res) => {
  try {
    const fcmToken = String(req.body.fcm_token || '').trim();
    const platform = String(req.body.platform || 'android').trim().toLowerCase().slice(0, 30);
    const deviceName = String(req.body.device_name || '').trim().slice(0, 120);

    if (!fcmToken || fcmToken.length < 20) {
      return res.status(400).json({
        success: false,
        message: 'A valid fcm_token is required.',
      });
    }

    await db.query(
      `INSERT INTO device_fcm_tokens (user_id, fcm_token, platform, device_name, is_active, last_seen_at, updated_at)
       VALUES ($1, $2, $3, $4, TRUE, NOW(), NOW())
       ON CONFLICT (fcm_token)
       DO UPDATE SET
         user_id = EXCLUDED.user_id,
         platform = EXCLUDED.platform,
         device_name = EXCLUDED.device_name,
         is_active = TRUE,
         last_seen_at = NOW(),
         updated_at = NOW()`,
      [req.user.id, fcmToken, platform || 'android', deviceName]
    );

    return res.json({
      success: true,
      message: 'Device FCM token registered.',
    });
  } catch (err) {
    console.error('[FCM] Register token error:', err);
    return res.status(500).json({
      success: false,
      message: 'Failed to register device notification token.',
    });
  }
});

// Unregister an FCM device token on logout
router.delete('/devices/fcm-token', authenticateJWT, async (req, res) => {
  try {
    const fcmToken = String(req.query.fcm_token || req.body?.fcm_token || '').trim();
    if (fcmToken) {
      await db.query(
        `UPDATE device_fcm_tokens
         SET is_active = FALSE, updated_at = NOW()
         WHERE user_id = $1 AND fcm_token = $2`,
        [req.user.id, fcmToken]
      );
    } else {
      await db.query(
        `UPDATE device_fcm_tokens
         SET is_active = FALSE, updated_at = NOW()
         WHERE user_id = $1`,
        [req.user.id]
      );
    }
    return res.json({
      success: true,
      message: 'Device FCM token unregistered.',
    });
  } catch (err) {
    console.error('[FCM] Unregister token error:', err);
    return res.status(500).json({
      success: false,
      message: 'Failed to unregister device notification token.',
    });
  }
});

async function fetchUnreadCount(userId) {
  const { rows } = await db.query(
    `SELECT COUNT(*)::int AS unread_count
     FROM notifications
     WHERE user_id = $1 AND is_read = FALSE`,
    [userId]
  );
  return rows[0]?.unread_count || 0;
}

router.get('/notifications', authenticateJWT, async (req, res) => {
  try {
    const limit = Math.min(Math.max(Number(req.query.limit || 50), 1), 100);
    const { rows } = await db.query(
      `SELECT id, title, message, type, category_tag, reference_id, data, is_read, created_at
       FROM notifications
       WHERE user_id = $1
       ORDER BY created_at DESC
       LIMIT $2`,
      [req.user.id, limit]
    );
    const unreadCount = await fetchUnreadCount(req.user.id);

    return res.json({
      success: true,
      notifications: rows,
      unread_count: unreadCount,
    });
  } catch (err) {
    console.error('[Notifications] List error:', err);
    return res.status(500).json({
      success: false,
      message: 'Failed to load notifications.',
    });
  }
});

router.get('/notifications/unread-count', authenticateJWT, async (req, res) => {
  try {
    const unreadCount = await fetchUnreadCount(req.user.id);
    return res.json({
      success: true,
      unread_count: unreadCount,
    });
  } catch (err) {
    console.error('[Notifications] Unread count error:', err);
    return res.status(500).json({
      success: false,
      message: 'Failed to load unread notification count.',
    });
  }
});

router.patch('/notifications/read-all', authenticateJWT, async (req, res) => {
  try {
    await db.query(
      `UPDATE notifications
       SET is_read = TRUE
       WHERE user_id = $1 AND is_read = FALSE`,
      [req.user.id]
    );
    return res.json({
      success: true,
      message: 'All notifications marked as read.',
      unread_count: 0,
    });
  } catch (err) {
    console.error('[Notifications] Mark all read error:', err);
    return res.status(500).json({
      success: false,
      message: 'Failed to mark notifications as read.',
    });
  }
});

router.patch('/notifications/:id/read', authenticateJWT, async (req, res) => {
  try {
    const { rows } = await db.query(
      `UPDATE notifications
       SET is_read = TRUE
       WHERE id = $1 AND user_id = $2
       RETURNING id, title, message, type, category_tag, reference_id, data, is_read, created_at`,
      [req.params.id, req.user.id]
    );
    if (rows.length === 0) {
      return res.status(404).json({
        success: false,
        message: 'Notification not found.',
      });
    }
    const unreadCount = await fetchUnreadCount(req.user.id);
    return res.json({
      success: true,
      notification: rows[0],
      unread_count: unreadCount,
    });
  } catch (err) {
    console.error('[Notifications] Mark read error:', err);
    return res.status(500).json({
      success: false,
      message: 'Failed to mark notification as read.',
    });
  }
});

router.delete('/notifications/:id', authenticateJWT, async (req, res) => {
  try {
    const { rowCount } = await db.query(
      `DELETE FROM notifications
       WHERE id = $1 AND user_id = $2`,
      [req.params.id, req.user.id]
    );
    if (rowCount === 0) {
      return res.status(404).json({
        success: false,
        message: 'Notification not found.',
      });
    }
    const unreadCount = await fetchUnreadCount(req.user.id);
    return res.json({
      success: true,
      message: 'Notification deleted.',
      unread_count: unreadCount,
    });
  } catch (err) {
    console.error('[Notifications] Delete error:', err);
    return res.status(500).json({
      success: false,
      message: 'Failed to delete notification.',
    });
  }
});

module.exports = router;
