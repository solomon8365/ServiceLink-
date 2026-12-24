const express = require('express');
const { authenticateJWT, requireRole } = require('../middleware/auth');
const messagingService = require('../services/messagingService');

const router = express.Router();

router.post(
  '/conversations',
  authenticateJWT,
  requireRole('customer', 'provider'),
  async (req, res) => {
    try {
      const body = req.body && typeof req.body === 'object' ? req.body : {};
      const result = await messagingService.createOrGetConversation({
        actorId: req.user.id,
        actorRole: req.user.role,
        customerId: body.customer_id || null,
        providerId: body.provider_id || null,
        bookingId: body.booking_id || null,
      });

      return res.status(result.created ? 201 : 200).json({
        success: true,
        conversation: result.conversation,
      });
    } catch (err) {
      if (err.statusCode) {
        return res.status(err.statusCode).json({ success: false, message: err.message });
      }
      console.error('[Messaging] Create conversation error:', err.message);
      return res.status(500).json({ success: false, message: 'Failed to create conversation.' });
    }
  }
);

router.get(
  '/conversations',
  authenticateJWT,
  requireRole('customer', 'provider'),
  async (req, res) => {
    try {
      const conversations = await messagingService.listConversations(req.user.id);
      return res.json({
        success: true,
        conversations,
      });
    } catch (err) {
      console.error('[Messaging] List conversations error:', err.message);
      return res.status(500).json({ success: false, message: 'Failed to load conversations.' });
    }
  }
);

router.get(
  '/conversations/:id/messages',
  authenticateJWT,
  requireRole('customer', 'provider'),
  async (req, res) => {
    try {
      const result = await messagingService.getMessages(req.params.id, req.user.id, {
        limit: req.query.limit,
      });
      return res.json({
        success: true,
        conversation: result.conversation,
        messages: result.messages,
      });
    } catch (err) {
      if (err.statusCode) {
        return res.status(err.statusCode).json({ success: false, message: err.message });
      }
      console.error('[Messaging] Get messages error:', err.message);
      return res.status(500).json({ success: false, message: 'Failed to load messages.' });
    }
  }
);

router.post(
  '/conversations/:id/messages',
  authenticateJWT,
  requireRole('customer', 'provider'),
  async (req, res) => {
    try {
      const body = req.body && typeof req.body === 'object' ? req.body : {};
      const message = await messagingService.sendMessage({
        conversationId: req.params.id,
        senderId: req.user.id,
        messageText: body.message_text,
        messageType: body.message_type,
      });
      return res.status(201).json({
        success: true,
        message,
      });
    } catch (err) {
      if (err.statusCode) {
        return res.status(err.statusCode).json({ success: false, message: err.message });
      }
      console.error('[Messaging] Send message error:', err.message);
      return res.status(500).json({ success: false, message: 'Failed to send message.' });
    }
  }
);

router.patch(
  '/conversations/:id/read',
  authenticateJWT,
  requireRole('customer', 'provider'),
  async (req, res) => {
    try {
      const result = await messagingService.markConversationRead(req.params.id, req.user.id);
      return res.json({
        success: true,
        ...result,
      });
    } catch (err) {
      if (err.statusCode) {
        return res.status(err.statusCode).json({ success: false, message: err.message });
      }
      console.error('[Messaging] Mark read error:', err.message);
      return res.status(500).json({ success: false, message: 'Failed to mark conversation as read.' });
    }
  }
);

router.get(
  '/messages/unread-count',
  authenticateJWT,
  requireRole('customer', 'provider'),
  async (req, res) => {
    try {
      const unreadCount = await messagingService.getTotalUnreadCount(req.user.id);
      return res.json({
        success: true,
        unread_count: unreadCount,
      });
    } catch (err) {
      console.error('[Messaging] Unread count error:', err.message);
      return res.status(500).json({ success: false, message: 'Failed to load unread message count.' });
    }
  }
);

module.exports = router;
