const test = require('node:test');
const assert = require('node:assert/strict');

const {
  ALLOWED_IMAGE_MIME_TYPES,
  MAX_IMAGE_BYTES,
  sanitizeFolder,
  uploadImageBuffer,
} = require('../src/services/mediaService');
const { isPlaceholderValue, isCloudinaryConfigured } = require('../src/config/cloudinary');

test('mediaService allows valid image MIME types and rejects unsafe ones', () => {
  assert.equal(ALLOWED_IMAGE_MIME_TYPES.has('image/jpeg'), true);
  assert.equal(ALLOWED_IMAGE_MIME_TYPES.has('image/png'), true);
  assert.equal(ALLOWED_IMAGE_MIME_TYPES.has('image/webp'), true);
  assert.equal(ALLOWED_IMAGE_MIME_TYPES.has('application/pdf'), false);
  assert.equal(MAX_IMAGE_BYTES, 5 * 1024 * 1024);
});

test('sanitizeFolder constrains uploads to known folders', () => {
  assert.equal(sanitizeFolder('avatars'), 'avatars');
  assert.equal(sanitizeFolder('SERVICES'), 'services');
  assert.equal(sanitizeFolder('../etc/passwd'), 'services');
});

test('isCloudinaryConfigured rejects placeholder credentials and uploadImageBuffer returns 503', () => {
  const prev = {
    name: process.env.CLOUDINARY_CLOUD_NAME,
    key: process.env.CLOUDINARY_API_KEY,
    secret: process.env.CLOUDINARY_API_SECRET,
  };
  try {
    process.env.CLOUDINARY_CLOUD_NAME = 'your_cloud_name';
    process.env.CLOUDINARY_API_KEY = 'your_api_key';
    process.env.CLOUDINARY_API_SECRET = 'your_api_secret';

    assert.equal(isPlaceholderValue('your_api_key'), true);
    assert.equal(isCloudinaryConfigured(), false);
    assert.throws(() => uploadImageBuffer(Buffer.from('test'), 'avatars'), { statusCode: 503 });
  } finally {
    if (prev.name === undefined) delete process.env.CLOUDINARY_CLOUD_NAME;
    else process.env.CLOUDINARY_CLOUD_NAME = prev.name;
    if (prev.key === undefined) delete process.env.CLOUDINARY_API_KEY;
    else process.env.CLOUDINARY_API_KEY = prev.key;
    if (prev.secret === undefined) delete process.env.CLOUDINARY_API_SECRET;
    else process.env.CLOUDINARY_API_SECRET = prev.secret;
  }
});
