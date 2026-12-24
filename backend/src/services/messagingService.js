const db = require('../config/db');
const { createAndSendNotification } = require('./notificationService');
const { broadcastToConversation } = require('../realtime/chatSocketServer');

const MAX_MESSAGE_LENGTH = 2000;
const UUID_REGEX = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

function createHttpError(statusCode, message) {
  const err = new Error(message);
  err.statusCode = statusCode;
  return err;
}

function isValidUuid(value) {
  return UUID_REGEX.test(String(value || '').trim());
}

function formatConversationRow(row, currentUserId) {
  const isCustomer = String(row.customer_id) === String(currentUserId);
  return {
    id: row.id,
    customer_id: row.customer_id,
    provider_id: row.provider_id,
    booking_id: row.booking_id || null,
    booking_code: row.booking_code || null,
    other_participant_id: isCustomer ? row.provider_id : row.customer_id,
    other_participant_name: isCustomer
      ? (row.provider_public_name || 'Service Provider')
      : (row.customer_public_name || 'Customer'),
    other_participant_role: isCustomer ? 'provider' : 'customer',
    last_message_preview: row.last_message_preview || '',
    last_message_at: row.last_message_at || null,
    unread_count: Number(row.unread_count || 0),
    created_at: row.created_at,
    updated_at: row.updated_at,
  };
}

function formatMessageRow(row) {
  return {
    id: row.id,
    conversation_id: row.conversation_id,
    sender_id: row.sender_id,
    sender_name: row.sender_name || '',
    message_text: row.message_text || '',
    message_type: row.message_type || 'text',
    is_read: Boolean(row.is_read),
    created_at: row.created_at,
  };
}

async function getAuthorizedConversation(conversationId, userId) {
  if (!isValidUuid(conversationId)) {
    throw createHttpError(400, 'Invalid conversation ID.');
  }

  const { rows } = await db.query(
    `SELECT c.id, c.customer_id, c.provider_id, c.booking_id, c.last_message_preview,
            c.last_message_at, c.created_at, c.updated_at,
            b.booking_code,
            cu.full_name AS customer_public_name,
            COALESCE(NULLIF(pp.business_name, ''), pu.full_name) AS provider_public_name
     FROM conversations c
     JOIN users cu ON cu.id = c.customer_id
     JOIN users pu ON pu.id = c.provider_id
     LEFT JOIN provider_profiles pp ON pp.user_id = pu.id
     LEFT JOIN bookings b ON b.id = c.booking_id
     WHERE c.id = $1`,
    [conversationId]
  );

  if (!rows || rows.length === 0) {
    throw createHttpError(404, 'Conversation not found.');
  }

  const conv = rows[0];
  if (String(conv.customer_id) !== String(userId) && String(conv.provider_id) !== String(userId)) {
    throw createHttpError(403, 'You are not authorized to access this conversation.');
  }

  return conv;
}

async function createOrGetConversation({ actorId, actorRole, customerId, providerId, bookingId }) {
  if (actorRole !== 'customer' && actorRole !== 'provider') {
    throw createHttpError(403, 'Only customers and providers can participate in conversations.');
  }

  let resolvedCustomerId = null;
  let resolvedProviderId = null;
  let resolvedBookingId = null;

  if (bookingId) {
    if (!isValidUuid(bookingId)) {
      throw createHttpError(400, 'Invalid booking ID.');
    }

    const bookingRes = await db.query(
      `SELECT id, customer_id, provider_id, booking_code
       FROM bookings
       WHERE id = $1`,
      [bookingId]
    );
    if (!bookingRes.rows || bookingRes.rows.length === 0) {
      throw createHttpError(404, 'Booking not found.');
    }

    const booking = bookingRes.rows[0];
    if (String(booking.customer_id) !== String(actorId) && String(booking.provider_id) !== String(actorId)) {
      throw createHttpError(403, 'You are not authorized to create a conversation for this booking.');
    }

    resolvedCustomerId = booking.customer_id;
    resolvedProviderId = booking.provider_id;
    resolvedBookingId = booking.id;

    const existingBookingConv = await db.query(
      `SELECT id FROM conversations WHERE booking_id = $1`,
      [resolvedBookingId]
    );
    if (existingBookingConv.rows && existingBookingConv.rows.length > 0) {
      const full = await getAuthorizedConversation(existingBookingConv.rows[0].id, actorId);
      return { conversation: formatConversationRow(full, actorId), created: false };
    }
  } else {
    if (actorRole === 'customer') {
      resolvedCustomerId = actorId;
      resolvedProviderId = providerId;
    } else {
      resolvedProviderId = actorId;
      resolvedCustomerId = customerId;
    }

    if (!isValidUuid(resolvedCustomerId) || !isValidUuid(resolvedProviderId)) {
      throw createHttpError(400, 'Valid participant ID is required.');
    }
    if (String(resolvedCustomerId) === String(resolvedProviderId)) {
      throw createHttpError(400, 'Cannot create a conversation with yourself.');
    }

    const usersRes = await db.query(
      `SELECT id, role, is_active
       FROM users
       WHERE id = ANY($1::uuid[])`,
      [[resolvedCustomerId, resolvedProviderId]]
    );
    const foundCustomer = (usersRes.rows || []).find((u) => String(u.id) === String(resolvedCustomerId));
    const foundProvider = (usersRes.rows || []).find((u) => String(u.id) === String(resolvedProviderId));
    if (!foundCustomer || !foundCustomer.is_active || foundCustomer.role !== 'customer') {
      throw createHttpError(404, 'Customer participant not found.');
    }
    if (!foundProvider || !foundProvider.is_active || foundProvider.role !== 'provider') {
      throw createHttpError(404, 'Provider participant not found.');
    }

    const existingPairConv = await db.query(
      `SELECT id FROM conversations
       WHERE customer_id = $1 AND provider_id = $2 AND booking_id IS NULL`,
      [resolvedCustomerId, resolvedProviderId]
    );
    if (existingPairConv.rows && existingPairConv.rows.length > 0) {
      const full = await getAuthorizedConversation(existingPairConv.rows[0].id, actorId);
      return { conversation: formatConversationRow(full, actorId), created: false };
    }
  }

  const insertRes = await db.query(
    `INSERT INTO conversations (customer_id, provider_id, booking_id)
     VALUES ($1, $2, $3)
     ON CONFLICT DO NOTHING
     RETURNING id`,
    [resolvedCustomerId, resolvedProviderId, resolvedBookingId]
  );

  let conversationId = insertRes.rows && insertRes.rows[0] ? insertRes.rows[0].id : null;
  if (!conversationId) {
    const fallbackRes = resolvedBookingId
      ? await db.query(`SELECT id FROM conversations WHERE booking_id = $1`, [resolvedBookingId])
      : await db.query(
          `SELECT id FROM conversations WHERE customer_id = $1 AND provider_id = $2 AND booking_id IS NULL`,
          [resolvedCustomerId, resolvedProviderId]
        );
    conversationId = fallbackRes.rows && fallbackRes.rows[0] ? fallbackRes.rows[0].id : null;
  }

  if (!conversationId) {
    throw createHttpError(500, 'Failed to create conversation.');
  }

  const full = await getAuthorizedConversation(conversationId, actorId);
  return {
    conversation: formatConversationRow(full, actorId),
    created: Boolean(insertRes.rows && insertRes.rows.length > 0),
  };
}

async function listConversations(userId) {
  const { rows } = await db.query(
    `SELECT c.id, c.customer_id, c.provider_id, c.booking_id, c.last_message_preview,
            c.last_message_at, c.created_at, c.updated_at,
            b.booking_code,
            cu.full_name AS customer_public_name,
            COALESCE(NULLIF(pp.business_name, ''), pu.full_name) AS provider_public_name,
            COALESCE(u.unread_count, 0)::int AS unread_count
     FROM conversations c
     JOIN users cu ON cu.id = c.customer_id
     JOIN users pu ON pu.id = c.provider_id
     LEFT JOIN provider_profiles pp ON pp.user_id = pu.id
     LEFT JOIN bookings b ON b.id = c.booking_id
     LEFT JOIN (
       SELECT conversation_id, COUNT(*)::int AS unread_count
       FROM messages
       WHERE is_read = FALSE AND sender_id <> $1
       GROUP BY conversation_id
     ) u ON u.conversation_id = c.id
     WHERE c.customer_id = $1 OR c.provider_id = $1
     ORDER BY c.last_message_at DESC NULLS LAST, c.updated_at DESC`,
    [userId]
  );

  return (rows || []).map((row) => formatConversationRow(row, userId));
}

async function getMessages(conversationId, userId, { limit = 50 } = {}) {
  const conv = await getAuthorizedConversation(conversationId, userId);
  const safeLimit = Math.min(Math.max(1, Number(limit) || 50), 100);

  const { rows } = await db.query(
    `SELECT m.id, m.conversation_id, m.sender_id, m.message_text, m.message_type, m.is_read, m.created_at,
            CASE
              WHEN u.role = 'provider' THEN COALESCE(NULLIF(pp.business_name, ''), u.full_name)
              ELSE u.full_name
            END AS sender_name
     FROM messages m
     JOIN users u ON u.id = m.sender_id
     LEFT JOIN provider_profiles pp ON pp.user_id = u.id
     WHERE m.conversation_id = $1
     ORDER BY m.created_at ASC
     LIMIT $2`,
    [conversationId, safeLimit]
  );

  return {
    conversation: formatConversationRow(conv, userId),
    messages: (rows || []).map(formatMessageRow),
  };
}

async function sendMessage({ conversationId, senderId, messageText, messageType = 'text' }) {
  if (typeof messageText !== 'string') {
    throw createHttpError(400, 'Message text must be a string.');
  }
  const trimmed = messageText.trim();
  if (!trimmed) {
    throw createHttpError(400, 'Message cannot be empty.');
  }
  if (trimmed.length > MAX_MESSAGE_LENGTH) {
    throw createHttpError(400, `Message cannot exceed ${MAX_MESSAGE_LENGTH} characters.`);
  }

  const conv = await getAuthorizedConversation(conversationId, senderId);
  const preview = trimmed.slice(0, 120);

  const insertRes = await db.query(
    `INSERT INTO messages (conversation_id, sender_id, message_text, message_type)
     VALUES ($1, $2, $3, $4)
     RETURNING id, conversation_id, sender_id, message_text, message_type, is_read, created_at`,
    [conversationId, senderId, trimmed, messageType === 'system' ? 'system' : 'text']
  );

  await db.query(
    `UPDATE conversations
     SET last_message_preview = $2,
         last_message_at = NOW(),
         updated_at = NOW()
     WHERE id = $1`,
    [conversationId, preview]
  );

  const isSenderCustomer = String(conv.customer_id) === String(senderId);
  const senderPublicName = isSenderCustomer
    ? (conv.customer_public_name || 'Customer')
    : (conv.provider_public_name || 'Service Provider');
  const recipientId = isSenderCustomer ? conv.provider_id : conv.customer_id;

  const formattedMessage = formatMessageRow({
    ...insertRes.rows[0],
    sender_name: senderPublicName,
  });

  // Persist-first, then broadcast to authorized room subscribers
  broadcastToConversation(conversationId, {
    type: 'new_message',
    conversation_id: String(conversationId),
    message: formattedMessage,
  });

  // Privacy-safe notification: never expose message body in notification preview
  createAndSendNotification({
    userId: recipientId,
    title: 'New Message',
    message: `You have a new message from ${senderPublicName}.`,
    type: 'message',
    categoryTag: 'Message',
    referenceId: String(conversationId),
    data: { conversation_id: String(conversationId) },
  }).catch((err) => {
    console.warn('[Messaging] Notification dispatch failed:', err.message);
  });

  return formattedMessage;
}

async function markConversationRead(conversationId, userId) {
  await getAuthorizedConversation(conversationId, userId);

  const { rowCount } = await db.query(
    `UPDATE messages
     SET is_read = TRUE
     WHERE conversation_id = $1 AND sender_id <> $2 AND is_read = FALSE`,
    [conversationId, userId]
  );

  broadcastToConversation(conversationId, {
    type: 'read_receipt',
    conversation_id: String(conversationId),
    reader_id: String(userId),
  });

  return { updated_count: Number(rowCount || 0) };
}

async function getTotalUnreadCount(userId) {
  const { rows } = await db.query(
    `SELECT COUNT(*)::int AS unread_count
     FROM messages m
     JOIN conversations c ON c.id = m.conversation_id
     WHERE (c.customer_id = $1 OR c.provider_id = $1)
       AND m.sender_id <> $1
       AND m.is_read = FALSE`,
    [userId]
  );
  return Number(rows?.[0]?.unread_count || 0);
}

module.exports = {
  MAX_MESSAGE_LENGTH,
  isValidUuid,
  getAuthorizedConversation,
  createOrGetConversation,
  listConversations,
  getMessages,
  sendMessage,
  markConversationRead,
  getTotalUnreadCount,
};
