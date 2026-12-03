# JUSU DRIVE API

Initial TypeScript/Express service scaffold.

## Run locally
1. Install Node.js 20 or newer.
2. Copy `.env.example` to `.env`.
3. Set strong random values for secrets in your local environment.
4. Run `npm install`.
5. Run `npm run dev`.

## Pinata
Pinata integration is not active in this initial scaffold. The next backend milestone adds authenticated upload authorization and metadata endpoints. Keep the Pinata JWT only in deployment environment secrets. Never commit `.env`.

The JWT previously shared in chat must be revoked and replaced before use.
