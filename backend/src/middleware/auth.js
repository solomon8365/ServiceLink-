const jwt = require('jsonwebtoken');
const db = require('../config/db');

function getJwtSecret() {
  const secret = process.env.JWT_SECRET;
  if (!secret || secret.trim().length < 16) {
    throw new Error('JWT_SECRET environment variable must be configured (at least 16 characters).');
  }
  return secret;
}

function signToken(user) {
  return jwt.sign(
    {
      sub: user.id,
      role: user.role,
      username: user.username,
      email: user.email,
    },
    getJwtSecret(),
    { expiresIn: process.env.JWT_EXPIRES_IN || '7d' }
  );
}

async function authenticateJWT(req, res, next) {
  const header = req.headers.authorization || '';
  if (!header.startsWith('Bearer ')) {
    return res.status(401).json({
      success: false,
      message: 'Authentication required. Missing Bearer token.',
    });
  }

  const token = header.slice('Bearer '.length).trim();
  if (!token) {
    return res.status(401).json({
      success: false,
      message: 'Authentication required. Empty token.',
    });
  }

  try {
    const decoded = jwt.verify(token, getJwtSecret());
    const { rows } = await db.query(
      `SELECT id, full_name, username, email, phone, role, avatar_url, avatar_public_id, is_verified, is_active, created_at
       FROM users
       WHERE id = $1`,
      [decoded.sub]
    );

    if (rows.length === 0) {
      return res.status(401).json({
        success: false,
        message: 'Session invalid. User account no longer exists.',
      });
    }

    const user = rows[0];
    if (!user.is_active) {
      return res.status(403).json({
        success: false,
        message: 'Your account has been deactivated. Please contact support.',
      });
    }

    req.user = user;
    return next();
  } catch (err) {
    if (err.name === 'TokenExpiredError') {
      return res.status(401).json({
        success: false,
        message: 'Session expired. Please sign in again.',
      });
    }
    return res.status(401).json({
      success: false,
      message: 'Invalid authentication token.',
    });
  }
}

function requireRole(...allowedRoles) {
  const normalized = allowedRoles.map((r) => String(r).toLowerCase());
  return (req, res, next) => {
    if (!req.user || !normalized.includes(String(req.user.role).toLowerCase())) {
      return res.status(403).json({
        success: false,
        message: 'Access denied for your account role.',
      });
    }
    return next();
  };
}

module.exports = {
  getJwtSecret,
  signToken,
  authenticateJWT,
  requireRole,
};
