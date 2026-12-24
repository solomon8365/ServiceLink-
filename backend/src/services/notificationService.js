const db = require('../config/db');
const { admin, isFirebaseReady } = require('../config/firebase');

const INVALID_TOKEN_CODES = new Set([
  'messaging/registration-token-not-registered',
  'messaging/invalid-registration-token',
]);

/**
 * Persists a notification in PostgreSQL and sends non-blocking FCM push notifications
 * to all active devices registered for targetUserId.
 *
 * Push delivery errors NEVER abort or fail the calling business operation.
 */
function mapNotificationPrefKey(type) {
  const t = String(type || '').toLowerCase();
  if (t.includes('message')) return 'messages';
  if (t.includes('booking_accepted') || t.includes('booking_rejected')) return 'provider_responses';
  if (t.includes('booking')) return 'booking_updates';
  if (t.includes('reminder')) return 'reminders';
  if (t.includes('promo')) return 'promotions';
  return null;
}

async function createAndSendNotification({
  userId,
  title,
  message,
  type = 'general',
  categoryTag = 'Update',
  referenceId = '',
  data = {},
  dbClient = null,
}) {
  if (!userId || !title || !message) {
    return null;
  }

  const executor = dbClient || db;
  const prefKey = mapNotificationPrefKey(type);
  if (prefKey) {
    try {
      const prefRes = await executor.query(
        'SELECT notification_prefs FROM user_preferences WHERE user_id = $1',
        [userId]
      );
      const prefs = prefRes.rows[0]?.notification_prefs;
      if (prefs && typeof prefs === 'object' && prefs[prefKey] === false) {
        return null;
      }
    } catch {
      // Do not fail notification delivery if preferences query is mocked or unavailable
    }
  }

  const serializedData = JSON.stringify({
    type: String(type || 'general'),
    category_tag: String(categoryTag || 'Update'),
    reference_id: String(referenceId || ''),
    ...data,
  });

  const { rows } = await executor.query(
    `INSERT INTO notifications (user_id, title, message, type, category_tag, reference_id, data)
     VALUES ($1, $2, $3, $4, $5, $6, $7::jsonb)
     RETURNING id, user_id, title, message, type, category_tag, reference_id, data, is_read, created_at`,
    [
      userId,
      String(title).slice(0, 200),
      String(message),
      String(type || 'general').slice(0, 60),
      String(categoryTag || 'Update').slice(0, 60),
      String(referenceId || '').slice(0, 120),
      serializedData,
    ]
  );

  const notification = rows[0];

  // Dispatch FCM outside transaction lock / non-blocking
  setImmediate(() => {
    dispatchFcmToUser(notification).catch((err) => {
      console.warn('[FCM] Non-blocking dispatch error:', err.message);
    });
  });

  return notification;
}

async function dispatchFcmToUser(notification) {
  if (!isFirebaseReady() || !notification) {
    return;
  }

  const { rows: tokenRows } = await db.query(
    `SELECT id, fcm_token
     FROM device_fcm_tokens
     WHERE user_id = $1 AND is_active = TRUE`,
    [notification.user_id]
  );

  if (tokenRows.length === 0) {
    return;
  }

  const tokens = tokenRows.map((row) => row.fcm_token);
  const fcmData = {
    notification_id: String(notification.id),
    title: String(notification.title),
    body: String(notification.message),
    type: String(notification.type || 'general'),
    category_tag: String(notification.category_tag || 'Update'),
    reference_id: String(notification.reference_id || ''),
  };

  const response = await admin.messaging().sendEachForMulticast({
    tokens,
    notification: {
      title: notification.title,
      body: notification.message,
    },
    data: fcmData,
    android: {
      priority: 'high',
      notification: {
        channelId: resolveAndroidChannelId(notification.type, notification.category_tag),
        clickAction: 'FLUTTER_NOTIFICATION_CLICK',
      },
    },
  });

  if (response.failureCount > 0) {
    const staleTokens = [];
    response.responses.forEach((resp, idx) => {
      if (!resp.success && resp.error && INVALID_TOKEN_CODES.has(resp.error.code)) {
        staleTokens.push(tokens[idx]);
      }
    });

    if (staleTokens.length > 0) {
      await db.query(
        `UPDATE device_fcm_tokens
         SET is_active = FALSE, updated_at = NOW()
         WHERE fcm_token = ANY($1::text[])`,
        [staleTokens]
      );
    }
  }
}

function resolveAndroidChannelId(type, categoryTag) {
  const combined = `${type || ''} ${categoryTag || ''}`.toLowerCase();
  if (combined.includes('booking') || combined.includes('review')) {
    return 'servicelink_bookings';
  }
  if (combined.includes('account') || combined.includes('verif') || combined.includes('complaint')) {
    return 'servicelink_account';
  }
  return 'servicelink_general';
}

async function notifyAllAdmins({
  title,
  message,
  type = 'admin_alert',
  categoryTag = 'System',
  referenceId = '',
  data = {},
}) {
  const { rows: admins } = await db.query(
    `SELECT id FROM users WHERE role = 'admin' AND is_active = TRUE`
  );
  for (const adminUser of admins) {
    await createAndSendNotification({
      userId: adminUser.id,
      title,
      message,
      type,
      categoryTag,
      referenceId,
      data,
    });
  }
}

module.exports = {
  createAndSendNotification,
  notifyAllAdmins,
};
