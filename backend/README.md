# JUSU DRIVE API

Node.js 20+ / TypeScript API for JUSU DRIVE.

## Current endpoints

- `GET /health` — liveness check.
- `POST /v1/auth/register` — create an account (email + password).
- `POST /v1/auth/login` — authenticate and receive a 15-minute bearer token.
- `POST /v1/uploads/sign` — authenticated, short-lived Pinata upload URL for an encrypted binary object (maximum 25 MiB).

## Local setup

1. Create a PostgreSQL database.
2. Copy `.env.example` to `.env` and fill in real values locally.
3. Apply the SQL migration: `psql "$DATABASE_URL" -f migrations/001_users.sql`.
4. Install dependencies: `npm install`.
5. Build: `npm run build`.
6. Start: `npm run dev`.

## Security notes

- The Pinata JWT is read only by the backend from `PINATA_JWT`. Never place it in the Android app, source code, logs, or Git.
- The upload signer accepts only `application/octet-stream`, uses a random encrypted-object filename, limits each upload to 25 MiB, and expires its URL after five minutes. The Android client must encrypt files before uploading.
- Access tokens expire after 15 minutes. Passwords are hashed with bcrypt; login and registration are rate-limited.
- Account email verification, refresh-token rotation, file metadata registration, ownership verification, download authorization, and client-side encryption are not implemented yet. Do not treat this API as production-ready until those are completed and tested.
- The JWT previously exposed in chat must be revoked. Generate a new, scoped Pinata JWT and configure it only as a deployment secret.
