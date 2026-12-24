const { cloudinary, isCloudinaryConfigured } = require('../config/cloudinary');

const ALLOWED_IMAGE_MIME_TYPES = new Set([
  'image/jpeg',
  'image/jpg',
  'image/png',
  'image/webp',
]);

const ALLOWED_DOCUMENT_MIME_TYPES = new Set([
  'image/jpeg',
  'image/jpg',
  'image/png',
  'image/webp',
  'application/pdf',
]);

const ALLOWED_FOLDERS = new Set(['services', 'avatars', 'categories', 'documents']);
const MAX_IMAGE_BYTES = 5 * 1024 * 1024;

function sanitizeFolder(folder) {
  const raw = String(folder || 'services').trim().toLowerCase();
  return ALLOWED_FOLDERS.has(raw) ? raw : 'services';
}

function uploadImageBuffer(buffer, folder) {
  if (!isCloudinaryConfigured()) {
    const err = new Error(
      'Cloudinary media storage is not configured on the server. Set valid CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY, and CLOUDINARY_API_SECRET in backend/.env.'
    );
    err.statusCode = 503;
    throw err;
  }

  const targetFolder = `servicelink/${sanitizeFolder(folder)}`;

  return new Promise((resolve, reject) => {
    const stream = cloudinary.uploader.upload_stream(
      {
        folder: targetFolder,
        resource_type: 'image',
        overwrite: false,
        unique_filename: true,
        transformation: [{ quality: 'auto', fetch_format: 'auto' }],
      },
      (error, result) => {
        if (error || !result) {
          const rawMsg = String(error?.message || '');
          if (error?.http_code === 401 || /unknown api key|invalid signature|must supply api_key/i.test(rawMsg)) {
            const safeErr = new Error('Cloudinary credentials are invalid or not configured on the server.');
            safeErr.statusCode = 503;
            return reject(safeErr);
          }
          return reject(error || new Error('Cloudinary upload failed.'));
        }
        if (!result.secure_url || !result.secure_url.startsWith('https://')) {
          return reject(new Error('Cloudinary did not return an HTTPS secure_url.'));
        }
        return resolve({
          image_url: result.secure_url,
          public_id: result.public_id,
          width: result.width || null,
          height: result.height || null,
          format: result.format || null,
          bytes: result.bytes || null,
        });
      }
    );

    stream.end(buffer);
  });
}

function uploadVerificationDocumentBuffer(buffer, mimeType = 'image/jpeg') {
  if (!isCloudinaryConfigured()) {
    const err = new Error(
      'Cloudinary media storage is not configured on the server. Set valid CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY, and CLOUDINARY_API_SECRET in backend/.env.'
    );
    err.statusCode = 503;
    throw err;
  }

  const isPdf = String(mimeType || '').toLowerCase() === 'application/pdf';
  const resourceType = isPdf ? 'raw' : 'image';

  return new Promise((resolve, reject) => {
    const stream = cloudinary.uploader.upload_stream(
      {
        folder: 'servicelink/documents',
        resource_type: resourceType,
        type: 'authenticated',
        overwrite: false,
        unique_filename: true,
      },
      (error, result) => {
        if (error || !result) {
          const rawMsg = String(error?.message || '');
          if (error?.http_code === 401 || /unknown api key|invalid signature|must supply api_key/i.test(rawMsg)) {
            const safeErr = new Error('Cloudinary credentials are invalid or not configured on the server.');
            safeErr.statusCode = 503;
            return reject(safeErr);
          }
          return reject(error || new Error('Cloudinary document upload failed.'));
        }
        if (!result.secure_url || !result.secure_url.startsWith('https://')) {
          return reject(new Error('Cloudinary did not return an HTTPS secure_url.'));
        }
        return resolve({
          file_url: result.secure_url,
          public_id: result.public_id,
          resource_type: result.resource_type || resourceType,
          format: result.format || (isPdf ? 'pdf' : null),
          bytes: result.bytes || null,
        });
      }
    );

    stream.end(buffer);
  });
}

function uploadEvidenceBuffer(buffer, mimeType = 'image/jpeg') {
  if (!isCloudinaryConfigured()) {
    const err = new Error(
      'Cloudinary media storage is not configured on the server. Set valid CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY, and CLOUDINARY_API_SECRET in backend/.env.'
    );
    err.statusCode = 503;
    throw err;
  }

  return new Promise((resolve, reject) => {
    const stream = cloudinary.uploader.upload_stream(
      {
        folder: 'servicelink/evidence',
        resource_type: 'image',
        type: 'authenticated',
        overwrite: false,
        unique_filename: true,
        transformation: [{ quality: 'auto', fetch_format: 'auto' }],
      },
      (error, result) => {
        if (error || !result) {
          const rawMsg = String(error?.message || '');
          if (error?.http_code === 401 || /unknown api key|invalid signature|must supply api_key/i.test(rawMsg)) {
            const safeErr = new Error('Cloudinary credentials are invalid or not configured on the server.');
            safeErr.statusCode = 503;
            return reject(safeErr);
          }
          return reject(error || new Error('Cloudinary evidence upload failed.'));
        }
        if (!result.secure_url || !result.secure_url.startsWith('https://')) {
          return reject(new Error('Cloudinary did not return an HTTPS secure_url.'));
        }
        return resolve({
          file_url: result.secure_url,
          public_id: result.public_id,
          resource_type: result.resource_type || 'image',
          mime_type: String(mimeType || 'image/jpeg').toLowerCase(),
          bytes: result.bytes || null,
        });
      }
    );

    stream.end(buffer);
  });
}

function getSignedDocumentUrl(publicId, resourceType = 'image', fallbackUrl = '') {
  const safeId = String(publicId || '').trim();
  if (!safeId || !isCloudinaryConfigured()) {
    return fallbackUrl;
  }
  try {
    return cloudinary.url(safeId, {
      resource_type: resourceType || 'image',
      type: 'authenticated',
      sign_url: true,
      secure: true,
    });
  } catch {
    return fallbackUrl;
  }
}

async function deleteCloudinaryAssetIfChanged(oldPublicId, newPublicId = '', resourceType = 'image') {
  const safeOld = String(oldPublicId || '').trim();
  const safeNew = String(newPublicId || '').trim();
  if (!safeOld || safeOld === safeNew) {
    return;
  }
  if (!safeOld.startsWith('servicelink/')) {
    return;
  }
  if (!isCloudinaryConfigured()) {
    return;
  }
  try {
    await cloudinary.uploader.destroy(safeOld, { resource_type: resourceType || 'image', invalidate: true });
  } catch (err) {
    console.warn(`[Cloudinary] Failed to delete replaced asset "${safeOld}":`, err.message);
  }
}

module.exports = {
  ALLOWED_IMAGE_MIME_TYPES,
  ALLOWED_DOCUMENT_MIME_TYPES,
  MAX_IMAGE_BYTES,
  sanitizeFolder,
  uploadImageBuffer,
  uploadVerificationDocumentBuffer,
  uploadEvidenceBuffer,
  getSignedDocumentUrl,
  deleteCloudinaryAssetIfChanged,
};
