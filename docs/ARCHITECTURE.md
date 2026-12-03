# JUSU DRIVE architecture

## Product architecture
JUSU DRIVE is a native Android application. It does not require a JUSU-hosted backend for its direct-storage mode. Each user connects their own Pinata account and uses a dedicated, restricted Pinata API key.

## Direct Pinata flow
1. The user creates a dedicated API key in their own Pinata account.
2. The Android app verifies access against the Pinata V3 Files API.
3. The app encrypts the credential using AES-256-GCM with a non-exportable Android Keystore key. Only ciphertext is persisted in app-private preferences.
4. The app communicates directly with Pinata over HTTPS using the user's credential.
5. Private files must be encrypted on-device before upload. File names and metadata should avoid revealing sensitive information.

## Security boundaries and limitations
- Never embed JTT's Pinata JWT or any shared credential in the APK, source code, Gradle configuration, CI artifacts, or documentation.
- A user-provided API key stored on a device is safer than a shared application key, but cannot be guaranteed safe on a rooted, debug-compromised, or otherwise compromised device. Users should create a dedicated key with the minimum required permissions and revoke it if the device is lost.
- Pinata cautions that its API is not designed for front-end use because API keys can be exposed. Direct BYO-key mode is an explicit product trade-off, not equivalent to server-side signing.
- Do not upload private plaintext. Client-side encryption and key recovery must be implemented and tested before private file uploads are enabled.
- IPFS CIDs are content identifiers, not access-control permissions. Use Pinata's private network and authenticated retrieval for private content.
- Pinata account quotas, billing, rate limits, and storage ownership belong to each connected user.

## Annex with Memory
Optional, OFF by default. Android DocumentsProvider exposes cloud documents to compatible Storage Access Framework pickers. It does not physically merge IPFS with flash storage or increase RAM.

## Backend status
The backend directory is retained as an inactive prototype/reference. The Android direct-storage path must not depend on it. No backend deployment is required for the selected BYO-Pinata architecture.
