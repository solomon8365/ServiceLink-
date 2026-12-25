const express = require('express');
const bcrypt = require('bcryptjs');
const db = require('../config/db');
const { authenticateJWT, signToken } = require('../middleware/auth');
const { createRateLimiter } = require('../middleware/rateLimit');
const { notifyAllAdmins } = require('../services/notificationService');
const { deleteCloudinaryAssetIfChanged } = require('../services/mediaService');

const router = express.Router();
const authRateLimiter = createRateLimiter({
  windowMs: 15 * 60 * 1000,
  max: 30,
  message: 'Too many authentication attempts. Please wait a few minutes and try again.',
});

const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const USERNAME_REGEX = /^[a-z0-9][a-z0-9._-]{1,28}[a-z0-9]$/;
const ALLOWED_SELF_REGISTER_ROLES = new Set(['customer', 'provider']);
const DEFAULT_DAYS = [
  'Monday',
  'Tuesday',
  'Wednesday',
  'Thursday',
  'Friday',
  'Saturday',
  'Sunday',
];

function normalizeUsername(value) {
  return String(value || '').trim().toLowerCase();
}

function isValidUsername(username) {
  return USERNAME_REGEX.test(username) && !username.includes('..');
}

function serializeUser(row) {
  return {
    id: row.id,
    full_name: row.full_name,
    username: row.username || '',
    email: row.email,
    phone: row.phone || '',
    role: row.role,
    avatar_url: row.avatar_url || null,
    avatar_public_id: row.avatar_public_id || null,
    is_verified: Boolean(row.is_verified),
    is_active: Boolean(row.is_active),
    created_at: row.created_at,
  };
}

router.post('/auth/register', authRateLimiter, async (req, res) => {
  try {
    const fullName = String(req.body.full_name || '').trim();
    const username = normalizeUsername(req.body.username);
    const email = String(req.body.email || '').trim().toLowerCase();
    const phone = String(req.body.phone || '').trim();
    const password = String(req.body.password || '');
    const confirmPassword =
      req.body.confirm_password !== undefined ? String(req.body.confirm_password) : password;
    const requestedRole = String(req.body.role || 'customer').trim().toLowerCase();

    if (requestedRole === 'admin' || requestedRole === 'administrator') {
      return res.status(403).json({
        success: false,
        message: 'Administrator accounts cannot be self-registered.',
      });
    }

    if (!ALLOWED_SELF_REGISTER_ROLES.has(requestedRole)) {
      return res.status(400).json({
        success: false,
        message: 'Role must be either customer or provider.',
      });
    }

    if (fullName.length < 2) {
      return res.status(400).json({
        success: false,
        message: 'Full name must be at least 2 characters.',
      });
    }
    if (!isValidUsername(username)) {
      return res.status(400).json({
        success: false,
        message:
          'Username must be 3 to 30 characters using letters, numbers, dots, underscores, or hyphens, and start and end with a letter or number.',
        errors: [{ field: 'username', message: 'Invalid username format.' }],
      });
    }
    if (!EMAIL_REGEX.test(email)) {
      return res.status(400).json({
        success: false,
        message: 'Please provide a valid email address.',
      });
    }
    if (password.length < 6) {
      return res.status(400).json({
        success: false,
        message: 'Password must be at least 6 characters.',
      });
    }
    if (password !== confirmPassword) {
      return res.status(400).json({
        success: false,
        message: 'Passwords do not match.',
      });
    }

    const existingUsername = await db.query(
      'SELECT id FROM users WHERE LOWER(username) = LOWER($1)',
      [username]
    );
    if (existingUsername.rows.length > 0) {
      return res.status(409).json({
        success: false,
        message: 'This username is already taken.',
        errors: [{ field: 'username', message: 'Username is already taken.' }],
      });
    }

    const existing = await db.query('SELECT id FROM users WHERE LOWER(email) = LOWER($1)', [email]);
    if (existing.rows.length > 0) {
      return res.status(409).json({
        success: false,
        message: 'An account with this email is already registered.',
        errors: [{ field: 'email', message: 'Email is already registered.' }],
      });
    }

    const passwordHash = await bcrypt.hash(password, 10);
    const isCustomer = requestedRole === 'customer';

    const createdUser = await db.withTransaction(async (client) => {
      const { rows } = await client.query(
        `INSERT INTO users (full_name, username, email, phone, password_hash, role, is_verified, is_active)
         VALUES ($1, $2, $3, $4, $5, $6, $7, TRUE)
         RETURNING id, full_name, username, email, phone, role, avatar_url, avatar_public_id, is_verified, is_active, created_at`,
        [fullName, username, email, phone, passwordHash, requestedRole, isCustomer]
      );
      const user = rows[0];

      if (requestedRole === 'provider') {
        await client.query(
          `INSERT INTO provider_profiles (user_id, business_name, public_contact, verification_status)
           VALUES ($1, $2, $3, 'pending')`,
          [user.id, fullName, phone]
        );
        await client.query(
          `INSERT INTO verification_history (provider_id, decision, reason, decided_by)
           VALUES ($1, 'pending', 'Initial provider registration', 'System')`,
          [user.id]
        );
        for (let i = 0; i < DEFAULT_DAYS.length; i++) {
          await client.query(
            `INSERT INTO provider_availability (provider_id, day_of_week, day_label, is_available, start_time, end_time)
             VALUES ($1, $2, $3, FALSE, '09:00', '17:00')`,
            [user.id, i + 1, DEFAULT_DAYS[i]]
          );
        }
      }

      return user;
    });

    if (requestedRole === 'provider') {
      notifyAllAdmins({
        title: 'New Provider Verification Request',
        message: `${createdUser.full_name} registered as a Service Provider and is awaiting verification.`,
        type: 'provider_verification',
        categoryTag: 'Provider Verification',
        referenceId: createdUser.id,
      }).catch((err) => console.warn('[Notify] Admin provider alert failed:', err.message));
    }

    const token = signToken(createdUser);
    return res.status(201).json({
      success: true,
      message: 'Account registered successfully.',
      token,
      user: serializeUser(createdUser),
    });
  } catch (err) {
    console.error('[Auth] Register error:', err);
    return res.status(500).json({
      success: false,
      message: 'Failed to register account. Please try again.',
    });
  }
});

router.post('/auth/login', authRateLimiter, async (req, res) => {
  try {
    const username = normalizeUsername(req.body.username);
    const password = String(req.body.password || '');

    if (!isValidUsername(username) || !password) {
      return res.status(400).json({
        success: false,
        message: 'Valid username and password are required.',
      });
    }

    const { rows } = await db.query(
      `SELECT id, full_name, username, email, phone, password_hash, role, avatar_url, avatar_public_id, is_verified, is_active, created_at
       FROM users
       WHERE LOWER(username) = LOWER($1)`,
      [username]
    );

    if (rows.length === 0) {
      return res.status(401).json({
        success: false,
        message: 'Invalid username or password.',
      });
    }

    const user = rows[0];
    const validPassword = await bcrypt.compare(password, user.password_hash);
    if (!validPassword) {
      return res.status(401).json({
        success: false,
        message: 'Invalid username or password.',
      });
    }

    if (!user.is_active) {
      return res.status(403).json({
        success: false,
        message: 'Your account has been deactivated by an administrator.',
      });
    }

    const token = signToken(user);
    return res.json({
      success: true,
      message: 'Login successful.',
      token,
      user: serializeUser(user),
    });
  } catch (err) {
    console.error('[Auth] Login error:', err);
    return res.status(500).json({
      success: false,
      message: 'Failed to sign in. Please try again.',
    });
  }
});

router.get('/auth/me', authenticateJWT, async (req, res) => {
  return res.json({
    success: true,
    user: serializeUser(req.user),
  });
});

router.post('/auth/logout', authenticateJWT, async (req, res) => {
  try {
    const fcmToken = String(req.body?.fcm_token || '').trim();
    if (fcmToken) {
      await db.query(
        `UPDATE device_fcm_tokens
         SET is_active = FALSE, updated_at = NOW()
         WHERE user_id = $1 AND fcm_token = $2`,
        [req.user.id, fcmToken]
      );
    }
    return res.json({
      success: true,
      message: 'Logged out successfully.',
    });
  } catch (err) {
    console.error('[Auth] Logout error:', err);
    return res.json({
      success: true,
      message: 'Logged out successfully.',
    });
  }
});

router.put('/users/me/profile', authenticateJWT, async (req, res) => {
  try {
    const fullName =
      req.body.full_name !== undefined ? String(req.body.full_name).trim() : req.user.full_name;
    const phone = req.body.phone !== undefined ? String(req.body.phone).trim() : req.user.phone;
    const avatarUrl =
      req.body.avatar_url !== undefined ? String(req.body.avatar_url).trim() : req.user.avatar_url;
    const avatarPublicId =
      req.body.avatar_public_id !== undefined
        ? String(req.body.avatar_public_id).trim()
        : req.user.avatar_public_id;

    if (fullName.length < 2) {
      return res.status(400).json({
        success: false,
        message: 'Full name must be at least 2 characters.',
      });
    }

    const previousPublicId = req.user.avatar_public_id;

    const { rows } = await db.query(
      `UPDATE users
       SET full_name = $1,
           phone = $2,
           avatar_url = NULLIF($3, ''),
           avatar_public_id = NULLIF($4, ''),
           updated_at = NOW()
       WHERE id = $5
       RETURNING id, full_name, username, email, phone, role, avatar_url, avatar_public_id, is_verified, is_active, created_at`,
      [fullName, phone, avatarUrl || '', avatarPublicId || '', req.user.id]
    );

    if (previousPublicId && avatarPublicId && previousPublicId !== avatarPublicId) {
      await deleteCloudinaryAssetIfChanged(previousPublicId, avatarPublicId);
    }

    return res.json({
      success: true,
      message: 'Profile updated successfully.',
      user: serializeUser(rows[0]),
    });
  } catch (err) {
    console.error('[Users] Profile update error:', err);
    return res.status(500).json({
      success: false,
      message: 'Failed to update user profile.',
    });
  }
});

router.put('/users/me/avatar', authenticateJWT, async (req, res) => {
  try {
    const avatarUrl = String(req.body.avatar_url || '').trim();
    const avatarPublicId = String(req.body.avatar_public_id || '').trim();

    if (!avatarUrl.startsWith('https://')) {
      return res.status(400).json({
        success: false,
        message: 'A valid HTTPS avatar_url is required.',
      });
    }

    const previousPublicId = req.user.avatar_public_id;

    const { rows } = await db.query(
      `UPDATE users
       SET avatar_url = $1,
           avatar_public_id = NULLIF($2, ''),
           updated_at = NOW()
       WHERE id = $3
       RETURNING id, full_name, username, email, phone, role, avatar_url, avatar_public_id, is_verified, is_active, created_at`,
      [avatarUrl, avatarPublicId, req.user.id]
    );

    if (req.user.role === 'provider') {
      await db.query(
        `UPDATE provider_profiles
         SET avatar_url = $1, avatar_public_id = NULLIF($2, ''), updated_at = NOW()
         WHERE user_id = $3`,
        [avatarUrl, avatarPublicId, req.user.id]
      );
    }

    if (previousPublicId && previousPublicId !== avatarPublicId) {
      await deleteCloudinaryAssetIfChanged(previousPublicId, avatarPublicId);
    }

    return res.json({
      success: true,
      message: 'Profile photo updated successfully.',
      user: serializeUser(rows[0]),
    });
  } catch (err) {
    console.error('[Users] Avatar update error:', err);
    return res.status(500).json({
      success: false,
      message: 'Failed to update profile photo.',
    });
  }
});

module.exports = {
  router,
  serializeUser,
  normalizeUsername,
  isValidUsername,
};
