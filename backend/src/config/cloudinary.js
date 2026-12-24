const { v2: cloudinary } = require('cloudinary');

function isPlaceholderValue(value) {
  const raw = String(value || '').trim();
  if (!raw) {
    return true;
  }
  return /^(?:your[_-\s]|changeme|placeholder|example|replace[_-\s])/i.test(raw)
    || /your_api_key|your_api_secret|your_cloud_name/i.test(raw);
}

function isCloudinaryConfigured() {
  return Boolean(
    !isPlaceholderValue(process.env.CLOUDINARY_CLOUD_NAME) &&
      !isPlaceholderValue(process.env.CLOUDINARY_API_KEY) &&
      !isPlaceholderValue(process.env.CLOUDINARY_API_SECRET)
  );
}

function configureCloudinary() {
  if (isCloudinaryConfigured()) {
    cloudinary.config({
      cloud_name: String(process.env.CLOUDINARY_CLOUD_NAME).trim(),
      api_key: String(process.env.CLOUDINARY_API_KEY).trim(),
      api_secret: String(process.env.CLOUDINARY_API_SECRET).trim(),
      secure: true,
    });
    return true;
  }
  return false;
}

if (!configureCloudinary()) {
  console.warn('[Cloudinary] Missing or placeholder CLOUDINARY_* environment variables; media upload endpoints will return 503.');
}

module.exports = {
  cloudinary,
  isPlaceholderValue,
  isCloudinaryConfigured,
  configureCloudinary,
};
