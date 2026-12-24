# ServiceLink

Native Android (Java 17 + XML) and Node.js/Express service marketplace backed by Supabase PostgreSQL.

## Architecture
- **Android (`app/`)**: Java 17, XML layouts, Material Components, Retrofit, OkHttp, Gson, Glide, OpenStreetMap (`osmdroid`), and `FusedLocationProviderClient`. Package: `com.servicelink.app`.
- **Backend (`backend/`)**: Node.js, Express.js, JWT authentication, role-based access (`customer`, `provider`, `admin`), WebSocket messaging, Cloudinary media uploads, and PostgreSQL (`pg`).
- **Database (`backend/sql/`)**: Ordered SQL migrations `001_schema.sql` through `012_service_moderation.sql`.

## Setup

### 1. Backend
1. Copy `backend/.env.example` to `backend/.env` and fill in your local `DATABASE_URL`, `JWT_SECRET`, and optional `CLOUDINARY_*` / `FIREBASE_SERVICE_ACCOUNT_*` values. Never commit `backend/.env`.
2. Install dependencies and run tests:
   ```bash
   cd backend
   npm install
   node --test tests/*.test.js
   ```
3. Start the server:
   ```bash
   node src/server.js
   ```

### 2. Android
1. Open the project in Android Studio (JDK 17).
2. Configure `SERVICELINK_API_BASE_URL` in `gradle.properties` (for USB testing with `http://127.0.0.1:3000/api/`, run `adb reverse tcp:3000 tcp:3000`).
3. Build and run unit tests:
   ```bash
   ./gradlew :app:assembleDebug :app:testDebugUnitTest
   ```

> **Security**: Never commit `.env`, `local.properties`, `serviceAccountKey.json`, `google-services.json`, or signing keystores (`.jks`/`.keystore`). The Android app communicates with PostgreSQL strictly through the Express backend.
