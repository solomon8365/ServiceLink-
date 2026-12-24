# ServiceLink Administrator Module REST API Contract (Stage 6)

This document defines the Node.js + Express + PostgreSQL REST API contract consumed by the ServiceLink Android Administrator module (`com.servicelink.app`).

> **Backend Availability Note:** Only `GET /api/admin/dashboard` was referenced in `docs/API_AUTH_CONTRACT.md`. All endpoints below are documented as the required Stage 6 REST contract to be implemented in the separate Node.js + Express backend (no Node.js backend repository exists inside this Android workspace).

---

## Mandatory Security & Authorization Rules

1. **JWT + Admin Middleware (`authenticateJWT` + `requireRole('admin')`):**
   - Every `/api/admin/*` route must require a valid `Authorization: Bearer <jwt_token>` header AND verify `req.user.role === 'admin'` on the server (returning `401` if unauthenticated, `403` if Customer or Provider).
   - Never trust client-supplied role flags or allow privilege escalation (`PATCH /api/admin/profile` must ignore any `role` or `permissions` field in the body).
2. **Self-Protection Guard:**
   - `PATCH /api/admin/users/:id/status` must reject attempts where `targetUserId === req.user.id` and `is_active === false` (`400 Bad Request` or `409 Conflict`: `"Administrators cannot deactivate their own active account."`).
3. **Audit Logging (`admin_audit_logs`):**
   - Every sensitive administrative mutation (user activate/deactivate, provider approve/reject, category create/update/delete, complaint status/notes update) must insert an immutable audit log entry inside the PostgreSQL transaction (`admin_id`, `action_type`, `target_table`, `target_id`, `details`, `ip_address`, `created_at`).
4. **Secure Provider Documents:**
   - Provider verification documents (`verification_documents` / license / ID URLs) are only returned on admin-protected endpoints (`/api/admin/providers`, `/api/admin/providers/:id`) or authorized signed URLs, never on public customer provider endpoints.
5. **Category Deletion Safety:**
   - `DELETE /api/admin/categories/:id` must count linked `services` (`SELECT COUNT(*) FROM services WHERE category_id = $1`). If `count > 0`, return `409 Conflict` (`"Cannot delete category while active or existing services belong to it. Deactivate it instead."`).

---

## PostgreSQL Schema Alignment

- `users`: `id`, `full_name`, `email` (unique), `phone`, `password_hash`, `role` (`'customer' | 'provider' | 'admin'`), `is_verified`, `is_active` (`BOOLEAN DEFAULT true`), `created_at`, `updated_at`
- `provider_profiles`: `id`, `user_id` (FK -> `users.id`), `business_name`, `bio`, `specialty`, `location`, `avatar_url`, `public_contact`, `years_of_experience`, `verification_status` (`'pending' | 'verified' | 'rejected'`), `verification_notes`, `rejection_reason`, `verified_by` (FK -> `users.id`), `verified_at`, `verification_documents` (`JSONB`), `created_at`
- `categories`: `id`, `name` (unique, case-insensitive check), `description`, `icon_key`, `image_url`, `is_active` (`BOOLEAN DEFAULT true`), `created_at`, `updated_at`
- `complaints`: `id`, `complaint_code`, `customer_id` (FK -> `users.id`), `provider_id` (FK -> `users.id`), `booking_id` (FK -> `bookings.id`), `subject`, `description`, `status` (`'Open' | 'Under Review' | 'Resolved' | 'Rejected'`), `admin_notes`, `resolution_summary`, `handled_by` (FK -> `users.id`), `resolved_at`, `created_at`, `updated_at`
- `admin_audit_logs`: `id`, `admin_id` (FK -> `users.id`), `action_type`, `target_type`, `target_id`, `details` (`JSONB`), `created_at`

---

## Admin Endpoints

### 1. Administrator Dashboard
- **GET `/api/admin/dashboard`**
  - **Response (`200 OK`):**
  ```json
  {
    "success": true,
    "stats": {
      "total_users": 148,
      "total_customers": 110,
      "total_providers": 36,
      "verified_providers": 29,
      "pending_verifications": 5,
      "total_services": 84,
      "total_bookings": 412,
      "pending_bookings": 18,
      "completed_bookings": 340,
      "total_complaints": 7
    },
    "recent_users": [ ],
    "recent_bookings": [ ],
    "recent_complaints": [ ]
  }
  ```

### 2. User Management
- **GET `/api/admin/users`**
  - **Query Params:** `search` (name or email), `role` (`customer` | `provider` | `admin`), `status` (`active` | `inactive`), `page`, `limit`
  - **Response (`200 OK`):** `{ "success": true, "users": [ ... ], "pagination": { ... } }`
- **GET `/api/admin/users/:id`**
  - **Response (`200 OK`):** `{ "success": true, "user": { "id": "...", "full_name": "...", "email": "...", "phone": "...", "role": "customer", "is_verified": true, "is_active": true, "created_at": "2026-12-01T10:00:00Z", "total_bookings": 4 } }`
- **PATCH `/api/admin/users/:id/status`**
  - **Request JSON:** `{ "is_active": false, "reason": "Policy violation" }`
  - **Server Rule:** Reject self-deactivation (`id === req.user.id && is_active === false`) with `400`/`409`. Write to `admin_audit_logs`.
  - **Response (`200 OK`):** `{ "success": true, "message": "User account status updated.", "user": { ... } }`

### 3. Provider Management & Verification Workflow
- **GET `/api/admin/providers`**
  - **Query Params:** `search`, `verification_status` (`verified` | `pending` | `rejected` | `unverified`), `page`, `limit`
  - **Response (`200 OK`):** `{ "success": true, "providers": [ ... ], "pagination": { ... } }`
- **GET `/api/admin/providers/:id`**
  - **Response (`200 OK`):**
  ```json
  {
    "success": true,
    "provider": {
      "id": "prov-1",
      "user_id": "usr-p1",
      "full_name": "Samuel K.",
      "business_name": "Samuel K. Plumbing",
      "email": "samuel@example.com",
      "phone": "+15550194820",
      "specialty": "Plumbing",
      "categories": ["Plumbing"],
      "location": "Central District",
      "years_of_experience": 7,
      "verification_status": "pending",
      "is_verified": false,
      "rejection_reason": "",
      "verified_at": null,
      "verified_by_name": "",
      "created_at": "2026-12-05T09:30:00Z",
      "verification_documents": [
        { "title": "Trade License", "url": "https://res.cloudinary.com/.../license.jpg", "document_type": "license" },
        { "title": "Government ID", "url": "https://res.cloudinary.com/.../id.jpg", "document_type": "identity" }
      ]
    },
    "services": [ ],
    "verification_history": [
      { "decision": "pending", "reason": "Initial submission", "decided_by": "System", "decided_at": "2026-12-05T09:30:00Z" }
    ]
  }
  ```
- **PATCH `/api/admin/providers/:id/verify`**
  - **Request JSON:** `{ "decision": "verified", "note": "License verified" }` or `{ "decision": "rejected", "reason": "Expired trade license" }`
  - **Server Rules:** Never approve automatically; require explicit admin decision (`verified` or `rejected`), require non-empty `reason` when `decision === 'rejected'`, update `provider_profiles` and `users.is_verified`, record `admin_audit_logs` + verification decision history, and notify the provider.
  - **Response (`200 OK`):** `{ "success": true, "message": "Provider verification updated.", "provider": { ... } }`

### 4. Service Category Management
- **GET `/api/admin/categories`**
  - **Response (`200 OK`):** `{ "success": true, "categories": [ { "id": "cat-1", "name": "Plumbing", "description": "...", "icon_key": "plumbing", "image_url": "...", "is_active": true, "service_count": 12 } ] }`
- **POST `/api/admin/categories`**
  - **Request JSON:** `{ "name": "Plumbing", "description": "...", "icon_key": "plumbing", "image_url": "...", "is_active": true }`
  - **Server Rules:** Enforce unique case-insensitive `name` (`409` on duplicate). Write audit log.
  - **Response (`201 Created`):** `{ "success": true, "message": "Category created.", "category": { ... } }`
- **PUT `/api/admin/categories/:id`**
  - **Request JSON:** Same fields as create (also supports toggling `is_active`).
  - **Response (`200 OK`):** `{ "success": true, "message": "Category updated.", "category": { ... } }`
- **DELETE `/api/admin/categories/:id`**
  - **Server Rules:** Check `services` referencing `category_id`. Return `409 Conflict` if `service_count > 0`. Write audit log on delete.
  - **Response (`200 OK`):** `{ "success": true, "message": "Category deleted." }`

### 5. Complaint Management
- **GET `/api/admin/complaints`**
  - **Query Params:** `status` (`Open` | `Under Review` | `Resolved` | `Rejected`), `search`, `page`, `limit`
  - **Response (`200 OK`):** `{ "success": true, "complaints": [ ... ], "pagination": { ... } }`
- **GET `/api/admin/complaints/:id`**
  - **Response (`200 OK`):** `{ "success": true, "complaint": { ... } }`
- **PATCH `/api/admin/complaints/:id`**
  - **Request JSON:** `{ "status": "Under Review", "admin_notes": "Contacted provider", "resolution_summary": "" }`
  - **Server Rules:** Only explicit administrator actions update status; write audit log and notify involved party if resolved/rejected.
  - **Response (`200 OK`):** `{ "success": true, "message": "Complaint updated.", "complaint": { ... } }`

### 6. System-Wide Booking Monitoring (Read-Only)
- **GET `/api/admin/bookings`**
  - **Query Params:** `search`, `status`, `page`, `limit`
  - **Response (`200 OK`):** `{ "success": true, "bookings": [ ... ], "pagination": { ... } }`
- **GET `/api/admin/bookings/:id`**
  - **Response (`200 OK`):** `{ "success": true, "booking": { ... } }` (includes `status_history`, `rejection_reason`, `cancellation_reason`, `customer_name`, `provider_name`, `service_title`, `price`).

### 7. System Reports
- **GET `/api/admin/reports`**
  - **Query Params:** `start_date` (`YYYY-MM-DD`, optional), `end_date` (`YYYY-MM-DD`, optional)
  - **Response (`200 OK`):**
  ```json
  {
    "success": true,
    "report": {
      "start_date": "2026-11-15",
      "end_date": "2026-12-15",
      "total_customers": 110,
      "total_providers": 36,
      "new_registrations": 24,
      "total_bookings": 412,
      "completed_bookings": 340,
      "cancelled_bookings": 22,
      "rejected_bookings": 14,
      "category_popularity": [
        { "category_id": "cat-1", "category_name": "Plumbing", "booking_count": 118, "service_count": 16 }
      ]
    }
  }
  ```

### 8. Administrator Profile & Password Change
- **GET `/api/admin/profile`**
  - **Response (`200 OK`):** `{ "success": true, "user": { ... } }`
- **PUT `/api/admin/profile`**
  - **Request JSON:** `{ "full_name": "System Admin", "phone": "+15550001111" }` (email/role changes restricted; server ignores `role`).
  - **Response (`200 OK`):** `{ "success": true, "message": "Profile updated.", "user": { ... } }`
- **PATCH `/api/admin/profile/password`** (or `POST /api/auth/change-password`)
  - **Request JSON:** `{ "current_password": "...", "new_password": "...", "confirm_password": "..." }`
  - **Response (`200 OK`):** `{ "success": true, "message": "Password changed successfully." }`
