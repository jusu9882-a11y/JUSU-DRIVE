# JUSU DRIVE

**JUSU TECH TEAM (JTT)** — native Android cloud storage powered by Pinata IPFS.

## Architecture
- Android: Kotlin, Jetpack Compose, Material 3.
- Storage: direct Pinata V3 API connection using each user's own Pinata account and dedicated API key.
- No JUSU-hosted backend is required for the selected direct-storage mode.
- Credentials are encrypted at rest using AES-256-GCM and Android Keystore.
- Private file encryption, metadata management, upload/download and optional Annex with Memory integration are being implemented in stages.

## Important security notes
- Never put JTT's Pinata JWT or a shared credential in Android code, Gradle properties, GitHub files, or an APK.
- Users must create their own dedicated, restricted Pinata API key. The key remains a device-held credential and may be exposed if a device is compromised; revoke it if the device is lost.
- Pinata advises against exposing API keys in front-end applications. BYO-key direct mode is a deliberate trade-off; it is not as secure as server-side signing.
- Private files must be encrypted on-device before upload. Do not treat a CID as access control.
- The Android app is not yet a production-ready cloud drive or installable release.

## Current implementation
- Native Compose application shell.
- Encrypted local storage for the user's Pinata credential.
- Direct Pinata V3 API credential verification.
- File upload/download, client-side file encryption, folder metadata, and DocumentsProvider integration remain future implementation work.

## Development
Open the android directory in Android Studio with JDK 17.
