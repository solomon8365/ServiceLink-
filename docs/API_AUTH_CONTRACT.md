# ServiceLink Authentication REST API Contract (Stage 3)

This document defines the Node.js + Express + PostgreSQL REST API contract expected by the ServiceLink Android client (`com.servicelink.app`).

## Base URL Configuration
- **Debug / LAN Testing:** `http://<YOUR_PC_LAN_IP>:3000/api/` (configured in `gradle.properties` via `SERVICELINK_API_BASE_URL`)
- **Production:** `https://<YOUR_DOMAIN>/api/` (configured via `SERVICELINK_PROD_API_BASE_URL`)

## PostgreSQL `users` & `provider_profiles` Alignment
- `users`: `id`, `full_name`, `email` (unique), `phone`, `password_hash` (bcrypt), `role` (`'customer' | 'provider' | 'admin'`), `is_verified`, `is_active`, `created_at`
- `provider_profiles`: `id`, `user_id` (FK -> `users.id`), `verification_status` (`'pending' | 'verified' | 'rejected'`), `bio`, `service_area`

## Endpoints

### 1. Register User
- **Method & Path:** `POST /api/auth/register`
- **Public:** Yes
- **Request JSON:**
```json
{
  "full_name": "Alex Morgan",
  "email": "alex@example.com",
  "phone": "+15552345678",
  "password": "StrongPassword123",
  "confirm_password": "StrongPassword123",
  "role": "customer"
}
```
> Allowed self-registration roles: `"customer"` or `"provider"`. Backend must reject `"admin"` self-registration with `403`.

- **Success Response (`201 Created` or `200 OK`):**
```json
{
  "success": true,
  "message": "Account registered successfully.",
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "user": {
    "id": "uuid-or-id",
    "full_name": "Alex Morgan",
    "email": "alex@example.com",
    "phone": "+15552345678",
    "role": "customer",
    "is_verified": false
  }
}
```

### 2. Login User
- **Method & Path:** `POST /api/auth/login`
- **Public:** Yes
- **Request JSON:**
```json
{
  "email": "alex@example.com",
  "password": "StrongPassword123"
}
```
- **Success Response (`200 OK`):**
```json
{
  "success": true,
  "message": "Login successful.",
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "user": {
    "id": "uuid-or-id",
    "full_name": "Alex Morgan",
    "email": "alex@example.com",
    "phone": "+15552345678",
    "role": "customer",
    "is_verified": true
  }
}
```

### 3. Get Current Authenticated User
- **Method & Path:** `GET /api/auth/me`
- **Headers:** `Authorization: Bearer <jwt_token>`
- **Success Response (`200 OK`):**
```json
{
  "success": true,
  "user": {
    "id": "uuid-or-id",
    "full_name": "Alex Morgan",
    "email": "alex@example.com",
    "phone": "+15552345678",
    "role": "customer",
    "is_verified": true
  }
}
```

### 4. Logout (Optional Server Token Revocation / Audit)
- **Method & Path:** `POST /api/auth/logout`
- **Headers:** `Authorization: Bearer <jwt_token>`
- **Success Response (`200 OK`):**
```json
{
  "success": true,
  "message": "Logged out successfully."
}
```

### 5. Role-Protected Admin Check Example
- **Method & Path:** `GET /api/admin/dashboard`
- **Headers:** `Authorization: Bearer <jwt_token>`
- **Server Authorization:** Must verify JWT AND `req.user.role === 'admin'`; otherwise return `403 Forbidden`.

## Standard Error Response JSON (`400`, `401`, `403`, `409`, `500`)
```json
{
  "success": false,
  "message": "Invalid email or password.",
  "errors": [
    {
      "field": "email",
      "message": "Email is already registered."
    }
  ]
}
```
