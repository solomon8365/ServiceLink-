const express = require('express');
const cors = require('cors');
const helmet = require('helmet');
const morgan = require('morgan');

const db = require('./config/db');
const { isCloudinaryConfigured } = require('./config/cloudinary');
const { isFirebaseReady } = require('./config/firebase');
const { router: authRoutes } = require('./routes/authRoutes');
const { router: customerRoutes } = require('./routes/customerRoutes');
const providerRoutes = require('./routes/providerRoutes');
const adminRoutes = require('./routes/adminRoutes');
const mediaRoutes = require('./routes/mediaRoutes');
const notificationRoutes = require('./routes/notificationRoutes');
const complaintRoutes = require('./routes/complaintRoutes');
const assistantRoutes = require('./routes/assistantRoutes');
const messagingRoutes = require('./routes/messagingRoutes');
const { router: settingsRoutes } = require('./routes/settingsRoutes');
const packageRoutes = require('./routes/packageRoutes');
const moderationRoutes = require('./routes/moderationRoutes');

const app = express();

app.set('trust proxy', 1);

const allowedOrigins = String(process.env.CORS_ORIGIN || '')
  .split(',')
  .map((o) => o.trim())
  .filter(Boolean);

app.use(helmet());
app.use(
  cors(
    allowedOrigins.length > 0
      ? {
          origin(origin, callback) {
            if (!origin || allowedOrigins.includes(origin)) {
              return callback(null, true);
            }
            return callback(new Error('Not allowed by CORS'));
          },
        }
      : undefined
  )
);
app.use(express.json({ limit: '2mb' }));
app.use(express.urlencoded({ extended: true }));
app.use(morgan('dev'));

app.get('/health', (req, res) => {
  return res.json({
    status: 'ok',
    service: 'ServiceLink API',
  });
});

app.get('/api/health', async (req, res) => {
  try {
    await db.query('SELECT 1');
    return res.json({
      success: true,
      status: 'ok',
      service: 'ServiceLink API',
      database: 'connected',
      cloudinary: isCloudinaryConfigured() ? 'configured' : 'not_configured',
      firebase_fcm: isFirebaseReady() ? 'configured' : 'not_configured',
    });
  } catch (err) {
    return res.status(503).json({
      success: false,
      status: 'error',
      service: 'ServiceLink API',
      database: 'disconnected',
      message: process.env.NODE_ENV === 'production' ? 'Database connection unavailable.' : err.message,
    });
  }
});

// Media routes define both /v1/media/images and /uploads/image
app.use('/api', mediaRoutes);

// Mount core API routes on both /api and /api/v1 for full compatibility
for (const prefix of ['/api', '/api/v1']) {
  app.use(prefix, authRoutes);
  app.use(prefix, moderationRoutes);
  app.use(prefix, customerRoutes);
  app.use(prefix, notificationRoutes);
  app.use(prefix, assistantRoutes);
  app.use(prefix, messagingRoutes);
  app.use(prefix, settingsRoutes);
  app.use(prefix, packageRoutes);
  app.use(`${prefix}/provider`, providerRoutes);
  app.use(`${prefix}/admin`, adminRoutes);
  app.use(`${prefix}/complaints`, complaintRoutes);
}

app.use((req, res) => {
  res.status(404).json({
    success: false,
    message: `Route not found: ${req.method} ${req.originalUrl}`,
  });
});

app.use((err, req, res, next) => {
  if (err && err.type === 'entity.parse.failed') {
    return res.status(400).json({
      success: false,
      message: 'Invalid JSON request body.',
    });
  }
  if (err && err.code === '22P02') {
    return res.status(400).json({
      success: false,
      message: 'Invalid identifier format.',
    });
  }
  console.error('[Express] Unhandled error:', err);
  const status = Number(err && err.statusCode) || 500;
  const safeMessage =
    status >= 500 && process.env.NODE_ENV === 'production'
      ? 'Internal server error.'
      : (err && err.message) || 'Internal server error.';
  return res.status(status).json({
    success: false,
    message: safeMessage,
  });
});

module.exports = app;
