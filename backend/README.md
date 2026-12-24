# ServiceLink Node.js + Express + PostgreSQL Backend

Implements the REST API for Stages 3-7 (`Auth`, `Customer`, `Provider`, `Admin`, `Cloudinary Media`, and `Firebase FCM + PostgreSQL Notifications`).

Authentication remains the existing custom JWT implementation (`jsonwebtoken` + `bcryptjs`). Supabase PostgreSQL is used only as the database via the `pg` driver; Supabase Auth is not used.

## Prerequisites
1. Install **Node.js 18+ LTS** (`https://nodejs.org/`).
2. Use the existing Supabase PostgreSQL database (Session Pooler) or a local PostgreSQL 14+ instance.

## Database Setup

### Existing Supabase PostgreSQL (recommended)
Do not create or modify database objects as part of normal backend startup. Use the existing Supabase Session Pooler connection in `backend/.env` and verify with the read-only health endpoint. Schema/migration checks are a separate, approval-gated operation.

Session Pooler details:
- Host: `aws-1-eu-west-1.pooler.supabase.com`
- Port: `5432`
- Database: `postgres`
- User: `postgres.kimfvfspgpltrgtidrhm`
- SSL: required

Keep the database password only in local `backend/.env`; never commit it and never place it in the Android app.

### Local PostgreSQL (development alternative)
```powershell
psql -U postgres -c "CREATE DATABASE servicelink;"
psql -U postgres -d servicelink -f sql/001_schema.sql
psql -U postgres -d servicelink -f sql/003_seed.sql
```
*(If upgrading an existing Stage 1-6 database, also run `sql/002_stage7_migration.sql` only after review/approval.)*

## Environment Setup
1. Copy `.env.example` to `.env`:
   ```powershell
   Copy-Item .env.example .env
   ```
2. Fill in:
   - `DATABASE_URL` with the Supabase Session Pooler URL and the real local-only password (or discrete `PGHOST`, `PGUSER`, `PGPASSWORD`, `PGDATABASE` variables)
   - `JWT_SECRET` (minimum 16 characters; custom JWT auth)
   - `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` (only when testing media uploads)
   - `FIREBASE_SERVICE_ACCOUNT_PATH` (downloaded from Firebase Console -> Project Settings -> Service Accounts; only when testing FCM push)

`PGSSL_REJECT_UNAUTHORIZED=true` is the default in the example. For Supabase, SSL is enabled automatically when the connection URL uses `sslmode=require` or a `*.supabase.com` host.

## Install & Run
```powershell
cd backend
npm install
npm start
```

Verify health from your browser or PowerShell:
```powershell
curl http://192.168.137.1:3000/api/health
```

`GET /health` checks that the process is up. `GET /api/health` performs a read-only `SELECT 1` database check and reports database, Cloudinary, and Firebase configuration status.

## Physical Phone Connection Checklist
- Ensure `gradle.properties` has `SERVICELINK_API_BASE_URL=http://192.168.137.1:3000/api/` (your current LAN/hotspot IP) or use USB `adb reverse tcp:3000 tcp:3000` with `http://127.0.0.1:3000/api/`.
- Allow TCP port `3000` in Windows Defender Firewall for Private/Public networks if connecting over Wi-Fi/Hotspot:
  ```powershell
  New-NetFirewallRule -DisplayName "ServiceLink Express 3000" -Direction Inbound -LocalPort 3000 -Protocol TCP -Action Allow
  ```
