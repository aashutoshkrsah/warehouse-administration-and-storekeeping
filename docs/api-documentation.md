# REST API Documentation

**Base URL:** `http://localhost:8080/api`  
**Authentication:** Bearer JWT (`Authorization: Bearer <token>`) on all endpoints except `/api/auth/login` and `/api/auth/logout`.

## Authentication & Account Endpoints (`/api/auth`)

| Method | Endpoint | Access | Description |
|---|---|---|---|
| `POST` | `/api/auth/login` | Public | Authenticate by username or email + BCrypt password (supports `portal: STOREKEEPER`/`ADMIN`); returns JWT & user profile |
| `POST` | `/api/auth/admin/login` | Public | Dedicated Admin portal login (`ADMIN` role required; `STOREKEEPER` receives `403 Forbidden`) |
| `POST` | `/api/auth/register` | Public | Self-register a new `STOREKEEPER` account and send welcome email |
| `POST` | `/api/auth/forgot-password` | Public | Generate 30-minute reset token and send email link via SMTP |
| `GET` | `/api/auth/reset-password/validate?token=` | Public | Validate a password reset / account-setup token |
| `POST` | `/api/auth/reset-password` | Public | Set new password using a valid reset token |
| `POST` | `/api/auth/logout` | Public | Stateless logout acknowledgment |
| `GET` | `/api/auth/me` | Authenticated | Fetch currently authenticated user's profile and role |
| `PUT` | `/api/auth/change-password` | Authenticated | Change own password (`currentPassword`, `newPassword`, `confirmPassword`) |

## User Management Endpoints (`/api/users` — `ADMIN` Only)

| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/api/users?search=&role=&active=` | `ADMIN` | List and filter user accounts |
| `GET` | `/api/users/{id}` | `ADMIN` | Get user details by ID |
| `POST` | `/api/users` | `ADMIN` | Create a new user account with BCrypt-hashed password |
| `PUT` | `/api/users/{id}` | `ADMIN` | Edit user details, role, and status (guards against self-deactivation/last-admin removal) |
| `PATCH` | `/api/users/{id}/status` | `ADMIN` | Activate or deactivate a user account |
| `PATCH` | `/api/users/{id}/reset-password` | `ADMIN` | Reset a user's password |

## Master Data Endpoints

| Resource | `GET` Access | `POST` / `PUT` / `DELETE` Access |
|---|---|---|
| `/api/items/**` | `ADMIN`, `STOREKEEPER` | `ADMIN` only (`STOREKEEPER` receives `403 Forbidden`) |
| `/api/categories/**` | `ADMIN`, `STOREKEEPER` | `ADMIN` only (`STOREKEEPER` receives `403 Forbidden`) |
| `/api/warehouses/**` | `ADMIN`, `STOREKEEPER` | `ADMIN` only (`STOREKEEPER` receives `403 Forbidden`) |
| `/api/suppliers/**` | `ADMIN`, `STOREKEEPER` | `ADMIN` only (`STOREKEEPER` receives `403 Forbidden`) |

## Transactional, Stock, Movement, Report & Dashboard Endpoints

| Resource | Allowed Methods | Access |
|---|---|---|
| `/api/stock-receipts`, `/api/stock-receipts/{id}` | `GET`, `POST` | `ADMIN`, `STOREKEEPER` |
| `/api/stock-issues`, `/api/stock-issues/{id}` | `GET`, `POST` | `ADMIN`, `STOREKEEPER` |
| `/api/stock` | `GET` | `ADMIN`, `STOREKEEPER` |
| `/api/movements` | `GET` | `ADMIN`, `STOREKEEPER` |
| `/api/reports/stock-by-item`, `/api/reports/movements`, `/api/reports/low-stock` | `GET` | `ADMIN`, `STOREKEEPER` |
| `/api/dashboard/summary`, `/recent-movements`, `/low-stock`, `/recent-receipts`, `/recent-issues` | `GET` | `ADMIN`, `STOREKEEPER` |
