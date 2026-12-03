# JUSU DRIVE

**JUSU TECH TEAM (JTT)** — native Android cloud storage using Pinata IPFS.

## Architecture
- Native Android: Kotlin, Jetpack Compose, Material 3.
- Direct Pinata V3 API connection using each user's own Pinata account and dedicated API key.
- No JUSU-hosted backend is required for direct mode.
- File contents are encrypted on-device with AES-256-GCM before upload.
- Each file's random decryption key and the local file index are wrapped/encrypted with Android Keystore.
- Uploads currently use Pinata's **public IPFS network for encrypted ciphertext** so the feature can work without Pinata Enterprise Private IPFS access.
- A public IPFS CID can retrieve the encrypted bytes. The file name and plaintext are not uploaded, but CID/traffic metadata may be visible. Confidentiality depends on keeping the per-file key secret.

## Security and limitations
- Never put JTT's JWT or a shared credential in source code, Gradle files, GitHub, or an APK.
- Users connect their own dedicated Pinata API key with org:files:read and org:files:write permissions.
- Android Keystore protects credentials and file keys at rest, but cannot guarantee safety on a rooted or compromised device.
- Local decryption keys currently exist only on the device that uploaded the file. Device migration, recovery, and secure sharing/key exchange are not implemented yet. Uninstalling/clearing app data can make files unrecoverable.
- Pinata Private IPFS is a separate feature available on Enterprise plans; it can be added as an optional storage mode later.
- The Android app is not yet a production-ready cloud-drive release.

## Implemented
- Native Compose app shell and navigation.
- Direct Pinata credential verification and encrypted credential storage.
- AES-GCM client-side file encryption before upload.
- Direct upload to Pinata IPFS.
- Encrypted local file index and wrapped per-file keys.
- Download and local decryption flow.
- Pinata cloud listing (first page count).

## Still to implement
- Resumable uploads, background transfer queue, pagination, folders, rename/delete.
- Secure cross-device key backup and sharing.
- Annex with Memory (DocumentsProvider) integration.
- Automated tests and a verified release APK.

## Development
Open the android directory in Android Studio with JDK 17.
