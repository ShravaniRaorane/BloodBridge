# BloodBridge

BloodBridge is a Spring Boot and React blood-donor matching application.

## Architecture

```text
Vite/React frontend
  -> Supabase Auth (anon key)
  -> Spring Boot REST API (Bearer JWT)
  -> PostgreSQL/Supabase

Spring Security verifies JWTs and resolves the database profile role.
Service classes enforce ownership and admin authorization.
```

The database is the source of truth. Hibernate is configured with
`ddl-auto=validate` and does not generate schema changes.

## Backend setup

1. Create a Supabase project and provision the baseline schema using your
   database setup process. This repository includes incremental Flyway
   migrations for schema hardening; Hibernate uses `ddl-auto=validate` and will
   not create the baseline tables.
2. Copy `.env.example` to `.env` and configure `DB_URL`, `DB_USER`,
   `DB_PASSWORD`, `SUPABASE_URL`, optional `SUPABASE_JWT_SECRET`,
   `CORS_ALLOWED_ORIGINS`, `PORT`, and `ADMIN_EMAILS`.
3. Start locally from the project root:

```powershell
.\run-local.ps1
```

The backend defaults to port 8081.

`ADMIN_EMAILS` is a comma-separated list of approved administrator email
addresses. Matching is case-insensitive and ignores surrounding whitespace.
An empty value is fail-closed: no account can receive administrator access.
Configure it locally in `.env`; in production, set `ADMIN_EMAILS` as an
environment variable/secret on the application host and restart the backend.

To grant administrator access, both steps are required:

```sql
update profiles
set role = 'admin', updated_at = now()
where id = '00000000-0000-0000-0000-000000000000';
```

Replace the UUID with the verified profile ID, then add the exact email on that
profile to `ADMIN_EMAILS`. Both the database role and the server-side email
allowlist must match. A profile role alone is not sufficient; the client cannot
set a role or grant itself access.

## Frontend setup

```powershell
cd frontend
Copy-Item .env.example .env.local
npm install
npm run dev
```

Set `VITE_SUPABASE_URL`, `VITE_SUPABASE_ANON_KEY`, and
`VITE_API_URL=http://localhost:8081`. Only the Supabase anon key belongs in the
frontend.

## API endpoints

| Area | Method | Path |
|---|---|---|
| Public | GET | `/api/public/stats` |
| Public | GET | `/api/public/urgent-requests` |
| Auth | GET | `/api/auth/me` |
| Profile | PUT | `/api/profile/me` |
| Donors | POST | `/api/donors` |
| Donors | GET/PUT/DELETE | `/api/donors/me` |
| Donors | PATCH | `/api/donors/availability` |
| Requests | POST | `/api/requests` |
| Requests | GET | `/api/requests/me` |
| Requests | GET/DELETE | `/api/requests/{id}` |
| Requests | PATCH | `/api/requests/{id}/status` |
| Matching | GET | `/api/matching/donors` |
| Matching | POST | `/api/matching/connections` |
| Connections | GET | `/api/connections/me` |
| Connections | GET | `/api/requests/{id}/connections` |
| Connections | PATCH | `/api/connections/{id}` |
| Notifications | GET | `/api/notifications` |
| Notifications | GET | `/api/notifications/unread-count` |
| Notifications | PATCH | `/api/notifications/{id}/read` |
| Notifications | PATCH | `/api/notifications/read-all` |
| Admin | GET | `/api/admin/dashboard` |
| Admin | GET | `/api/admin/donors` (search, bloodGroup, city, page, size) |
| Admin | PATCH | `/api/admin/donors/{id}/deactivate` |
| Admin | GET | `/api/admin/requests` (status, bloodGroup, city, urgency, flagged, page, size) |
| Admin | PATCH | `/api/admin/requests/{id}/status` |
| Admin | PATCH | `/api/admin/requests/{id}/flag` |
| Admin | GET | `/api/admin/audit-logs` (latest 50) |

## Security

The backend database connection bypasses RLS. Every owner/admin check is enforced
in service classes and confirmed against the database, not trusted from token
role or email claims. `ROLE_ADMIN` requires both a database profile role of
`admin` and a matching email in the server-only `ADMIN_EMAILS` allowlist;
otherwise the effective role is `seeker`. Admin mutations are audit logged.
Donor/requester contact details are returned only after an accepted connection
and where consent exists. Admin donor directory responses never include phone
numbers. Public responses omit patient names, contact numbers, and phones.

## Testing

```powershell
mvn clean test
cd frontend
npm test
npm run build
```

## Tested vs not tested

- Tested: Maven unit tests and compatibility/policy service tests.
- Tested: frontend Vitest validation and protected-route tests.
- Tested: frontend Vite production build.
- Not tested: live Supabase authentication, live PostgreSQL integration,
  deployed hosting, browser E2E flows, and email delivery.
