const express = require('express');
const { authenticateJWT, requireRole } = require('../middleware/auth');
const { handleAssistantChat } = require('../services/assistantService');

const router = express.Router();

const MAX_MESSAGE_LENGTH = 500;

router.post('/assistant/chat', authenticateJWT, requireRole('customer'), async (req, res) => {
  try {
    if (!req.body || typeof req.body !== 'object' || Array.isArray(req.body)) {
      return res.status(400).json({
        success: false,
        message: 'Invalid request body.',
      });
    }

    const rawMessage = req.body.message;
    if (typeof rawMessage !== 'string') {
      return res.status(400).json({
        success: false,
        message: 'Message must be a non-empty string.',
      });
    }

    const message = rawMessage.trim();
    if (!message) {
      return res.status(400).json({
        success: false,
        message: 'Please enter a message describing the service you need.',
      });
    }

    if (message.length > MAX_MESSAGE_LENGTH) {
      return res.status(400).json({
        success: false,
        message: `Message cannot exceed ${MAX_MESSAGE_LENGTH} characters.`,
      });
    }

    const conversationId =
      typeof req.body.conversation_id === 'string' && req.body.conversation_id.trim()
        ? req.body.conversation_id.trim().slice(0, 64)
        : 'default';

    const resetContext = req.body.reset_context === true;

    const result = await handleAssistantChat({
      customerId: req.user.id,
      message,
      conversationId,
      resetContext,
    });

    return res.json(result);
  } catch (err) {
    console.error('[Assistant] Chat error:', err);
    return res.status(500).json({
      success: false,
      message: 'Failed to process your assistant request. Please try again.',
    });
  }
});

module.exports = router;
