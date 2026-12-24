const fs = require('fs');
const path = require('path');
const admin = require('firebase-admin');

let firebaseInitialized = false;

function initFirebase() {
  if (firebaseInitialized || admin.apps.length > 0) {
    firebaseInitialized = true;
    return true;
  }

  try {
    let serviceAccount = null;

    if (process.env.FIREBASE_SERVICE_ACCOUNT_JSON) {
      serviceAccount = JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT_JSON);
    } else if (process.env.FIREBASE_SERVICE_ACCOUNT_PATH) {
      const resolvedPath = path.resolve(process.cwd(), process.env.FIREBASE_SERVICE_ACCOUNT_PATH);
      if (fs.existsSync(resolvedPath)) {
        serviceAccount = JSON.parse(fs.readFileSync(resolvedPath, 'utf8'));
      }
    }

    if (!serviceAccount) {
      console.warn(
        '[Firebase] Service account not configured (FIREBASE_SERVICE_ACCOUNT_PATH / JSON). ' +
          'Push delivery is disabled; DB notifications continue to work.'
      );
      return false;
    }

    admin.initializeApp({
      credential: admin.credential.cert(serviceAccount),
    });
    firebaseInitialized = true;
    console.log('[Firebase] Firebase Admin SDK initialized for FCM.');
    return true;
  } catch (err) {
    console.error('[Firebase] Failed to initialize Firebase Admin SDK:', err.message);
    return false;
  }
}

initFirebase();

function isFirebaseReady() {
  return firebaseInitialized && admin.apps.length > 0;
}

module.exports = {
  admin,
  isFirebaseReady,
};
