# JUSU DRIVE

**JUSU TECH TEAM (JTT)** — Android cloud storage powered by Pinata IPFS.

## Project status
Initial repository scaffold. Android UI and backend foundations are being added incrementally. This is not yet a production-ready cloud drive or installable APK.

## Architecture
- Android: Kotlin, Jetpack Compose, Material 3.
- Backend: Node.js + TypeScript + Express.
- Storage: Pinata IPFS; files must be encrypted on-device before upload.
- Metadata: durable database (PostgreSQL planned).
- Optional Android integration: Annex with Memory using Android DocumentsProvider.

## Security
- Never put the Pinata JWT in Android code, Gradle properties, GitHub files, or an APK.
- Store `PINATA_JWT` only as a backend deployment secret/environment variable.
- The JWT shared in chat should be revoked and replaced.
- IPFS CIDs are content identifiers, not access-control permissions. Encrypt private files before upload.
- Do not deploy until authentication, persistent metadata, authorization, encryption-key recovery, quotas, and security tests are implemented.

## Development
See `android/README.md` and `backend/README.md`.
