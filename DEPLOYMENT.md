# Deployment

## Backend: Render or Railway

The backend Dockerfile performs a multi-stage Java 25 build.

Set these environment variables:

- `DB_URL`
- `DB_USER`
- `DB_PASSWORD`
- `SUPABASE_URL`
- `SUPABASE_JWT_SECRET` (only for legacy HS256 projects; leave unset for normal JWKS projects)
- `CORS_ALLOWED_ORIGINS` to the exact frontend URL, for example `https://bloodbridge.vercel.app`
- `PORT` to `8081` or to the platform-provided port

The database must already contain the profiles, donors, blood_requests,
donor_connections, notifications, and admin_audit_logs tables. Hibernate uses
`validate`. Flyway baselines this existing schema at version 1 and applies
versioned changes from `src/main/resources/db/migration` before Hibernate
validates the mappings. The first upgraded deployment needs permission to
create the Flyway history table and apply the migration DDL.

Service-layer authorization is required because the database connection
bypasses Supabase RLS. Admin endpoints are additionally limited to 120 requests
per minute per authenticated administrator per application instance. This
in-memory limit is a guardrail, not a distributed rate limiter.

The API uses stateless bearer tokens in the `Authorization` header rather than
authentication cookies, so CSRF protection is not applicable to its current
authentication model. Keep CORS origins restricted to the exact frontend
origins. If authentication moves to cookies, add CSRF protection before rollout.

## Frontend: Vercel

In `frontend/`, set:

- `VITE_SUPABASE_URL`
- `VITE_SUPABASE_ANON_KEY`
- `VITE_API_URL=https://your-backend-host`

Use `npm run build` as the build command and `dist` as the output directory.
The Supabase keys in the frontend must be public anon keys, never a service-role key.

Set `CORS_ALLOWED_ORIGINS` on the backend to the exact Vercel origin. Do not
include a trailing slash.
