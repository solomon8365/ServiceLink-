const express = require('express');
const multer = require('multer');
const db = require('../config/db');
const { authenticateJWT, requireRole } = require('../middleware/auth');
const {
  ALLOWED_IMAGE_MIME_TYPES,
  ALLOWED_DOCUMENT_MIME_TYPES,
  MAX_IMAGE_BYTES,
  uploadImageBuffer,
  uploadVerificationDocumentBuffer,
  uploadEvidenceBuffer,
  getSignedDocumentUrl,
  deleteCloudinaryAssetIfChanged,
} = require('../services/mediaService');

const router = express.Router();

const upload = multer({
  storage: multer.memoryStorage(),
  limits: {
    fileSize: MAX_IMAGE_BYTES,
  },
  fileFilter: (req, file, cb) => {
    if (!ALLOWED_IMAGE_MIME_TYPES.has(String(file.mimetype || '').toLowerCase())) {
      const err = new Error('Only JPEG, PNG, and WEBP images are supported.');
      err.statusCode = 400;
      return cb(err);
    }
    return cb(null, true);
  },
});

const uploadDoc = multer({
  storage: multer.memoryStorage(),
  limits: {
    fileSize: MAX_IMAGE_BYTES,
  },
  fileFilter: (req, file, cb) => {
    if (!ALLOWED_DOCUMENT_MIME_TYPES.has(String(file.mimetype || '').toLowerCase())) {
      const err = new Error('Only JPEG, PNG, WEBP, and PDF documents are supported.');
      err.statusCode = 400;
      return cb(err);
    }
    return cb(null, true);
  },
});

async function handleImageUpload(req, res) {
  try {
    if (!req.file || !req.file.buffer) {
      return res.status(400).json({
        success: false,
        message: 'Image file is required.',
      });
    }

    const folder = req.body?.folder || 'services';
    const oldPublicId = String(req.body?.old_public_id || '').trim();

    const uploaded = await uploadImageBuffer(req.file.buffer, folder);

    // Optional verified cleanup of an old asset owned by the caller
    if (oldPublicId && (await isPublicIdOwnedByUserOrAdmin(oldPublicId, req.user))) {
      await deleteCloudinaryAssetIfChanged(oldPublicId, uploaded.public_id);
    }

    return res.status(201).json({
      success: true,
      message: 'Image uploaded successfully.',
      image_url: uploaded.image_url,
      public_id: uploaded.public_id,
      width: uploaded.width,
      height: uploaded.height,
      format: uploaded.format,
      bytes: uploaded.bytes,
    });
  } catch (err) {
    const status = err.statusCode || 500;
    console.error('[Media] Upload error:', err.message);
    return res.status(status).json({
      success: false,
      message: err.message || 'Image upload failed.',
    });
  }
}

async function isPublicIdOwnedByUserOrAdmin(publicId, user) {
  if (!publicId || !user) {
    return false;
  }
  if (user.role === 'admin') {
    return true;
  }
  const { rows } = await db.query(
    `SELECT 1 FROM users WHERE id = $1 AND avatar_public_id = $2
     UNION ALL
     SELECT 1 FROM provider_profiles WHERE user_id = $1 AND avatar_public_id = $2
     UNION ALL
     SELECT 1 FROM services WHERE provider_id = $1 AND image_public_id = $2
     UNION ALL
     SELECT 1 FROM provider_verification_documents WHERE provider_id = $1 AND public_id = $2
     UNION ALL
     SELECT 1 FROM booking_completion_evidence WHERE provider_id = $1 AND public_id = $2
     UNION ALL
     SELECT 1 FROM complaint_evidence WHERE uploaded_by = $1 AND public_id = $2
     LIMIT 1`,
    [user.id, publicId]
  );
  return rows.length > 0;
}

function uploadMiddleware(req, res, next) {
  upload.single('image')(req, res, (err) => {
    if (!err) {
      return next();
    }
    if (err instanceof multer.MulterError && err.code === 'LIMIT_FILE_SIZE') {
      return res.status(413).json({
        success: false,
        message: 'Image exceeds the 5 MB upload limit.',
      });
    }
    return res.status(err.statusCode || 400).json({
      success: false,
      message: err.message || 'Invalid upload payload.',
    });
  });
}

function uploadDocMiddleware(req, res, next) {
  uploadDoc.single('document')(req, res, (err) => {
    if (!err) {
      return next();
    }
    if (err instanceof multer.MulterError && err.code === 'LIMIT_FILE_SIZE') {
      return res.status(413).json({
        success: false,
        message: 'Document exceeds the 5 MB upload limit.',
      });
    }
    return res.status(err.statusCode || 400).json({
      success: false,
      message: err.message || 'Invalid document payload.',
    });
  });
}

// Primary Stage 7 endpoint: POST /api/v1/media/images
router.post('/v1/media/images', authenticateJWT, uploadMiddleware, handleImageUpload);

// Secure quality/dispute evidence upload: POST /api/v1/media/evidence
router.post(
  '/v1/media/evidence',
  authenticateJWT,
  requireRole('customer', 'provider'),
  uploadMiddleware,
  async (req, res) => {
    try {
      if (!req.file || !req.file.buffer) {
        return res.status(400).json({
          success: false,
          message: 'Evidence image file is required.',
        });
      }
      const mimeType = String(req.file.mimetype || 'image/jpeg').toLowerCase();
      const uploaded = await uploadEvidenceBuffer(req.file.buffer, mimeType);
      return res.status(201).json({
        success: true,
        message: 'Evidence uploaded successfully.',
        file_url: uploaded.file_url,
        public_id: uploaded.public_id,
        mime_type: uploaded.mime_type,
        bytes: uploaded.bytes,
      });
    } catch (err) {
      const status = err.statusCode || 500;
      console.error('[Media] Evidence upload error:', err.message);
      return res.status(status).json({
        success: false,
        message: err.message || 'Evidence upload failed.',
      });
    }
  }
);

// Secure provider verification document upload: POST /api/v1/media/documents
router.post(
  '/v1/media/documents',
  authenticateJWT,
  requireRole('provider'),
  uploadDocMiddleware,
  async (req, res) => {
    try {
      if (!req.file || !req.file.buffer) {
        return res.status(400).json({
          success: false,
          message: 'Document file is required.',
        });
      }
      const mimeType = String(req.file.mimetype || '').toLowerCase();
      const uploaded = await uploadVerificationDocumentBuffer(req.file.buffer, mimeType);
      return res.status(201).json({
        success: true,
        message: 'Document uploaded successfully.',
        file_url: uploaded.file_url,
        public_id: uploaded.public_id,
        resource_type: uploaded.resource_type,
        mime_type: mimeType,
        format: uploaded.format,
        bytes: uploaded.bytes,
      });
    } catch (err) {
      const status = err.statusCode || 500;
      console.error('[Media] Document upload error:', err.message);
      return res.status(status).json({
        success: false,
        message: err.message || 'Document upload failed.',
      });
    }
  }
);

// Authenticated access URL for verification documents (owner provider or admin only)
router.get('/v1/media/documents/:docId/access', authenticateJWT, async (req, res) => {
  try {
    const { rows } = await db.query(
      `SELECT id, provider_id, title, document_type, file_url, public_id, resource_type, mime_type
       FROM provider_verification_documents
       WHERE id = $1`,
      [req.params.docId]
    );
    if (rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Document not found.' });
    }
    const doc = rows[0];
    const isAllowed = req.user.role === 'admin' || doc.provider_id === req.user.id;
    if (!isAllowed) {
      return res.status(403).json({ success: false, message: 'Access denied for this document.' });
    }
    const accessUrl = getSignedDocumentUrl(doc.public_id, doc.resource_type, doc.file_url);
    return res.json({
      success: true,
      access_url: accessUrl,
      document: {
        id: doc.id,
        title: doc.title,
        document_type: doc.document_type,
        mime_type: doc.mime_type,
      },
    });
  } catch (err) {
    console.error('[Media] Document access error:', err.message);
    return res.status(500).json({ success: false, message: 'Failed to generate document access URL.' });
  }
});

// Stage 5 compatibility alias: POST /api/uploads/image
router.post('/uploads/image', authenticateJWT, uploadMiddleware, handleImageUpload);

// Optional explicit media removal endpoint with strict ownership check
router.delete('/v1/media/images', authenticateJWT, async (req, res) => {
  try {
    const publicId = String(req.query.public_id || req.body?.public_id || '').trim();
    if (!publicId) {
      return res.status(400).json({
        success: false,
        message: 'public_id is required.',
      });
    }

    const allowed = await isPublicIdOwnedByUserOrAdmin(publicId, req.user);
    if (!allowed) {
      return res.status(403).json({
        success: false,
        message: 'You do not have permission to delete this media asset.',
      });
    }

    await deleteCloudinaryAssetIfChanged(publicId, '');
    return res.json({
      success: true,
      message: 'Image deleted from media storage.',
    });
  } catch (err) {
    console.error('[Media] Delete error:', err.message);
    return res.status(500).json({
      success: false,
      message: 'Failed to delete image.',
    });
  }
});

module.exports = router;
