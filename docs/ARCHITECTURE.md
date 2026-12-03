# JUSU DRIVE architecture

## Product architecture
JUSU DRIVE is a native Android application. Direct mode connects each user to their own Pinata account. No JUSU-hosted backend is required.

## Direct Pinata flow
1. The user creates a dedicated Pinata API key with file read and write permissions.
2. The Android app verifies access against the Pinata V3 Files API.
3. The app encrypts each selected file locally using a fresh random AES-256-GCM key.
4. The encrypted bytes are uploaded directly to Pinata. The original filename and MIME type are kept in the encrypted local index; a random remote object name is used.
5. The per-file key is wrapped using a non-exportable Android Keystore key. The local file index is also encrypted before persistence.
6. Downloads retrieve the ciphertext from an IPFS gateway and authenticate/decrypt it locally.

## Network visibility
The current implementation uploads ciphertext to Pinata's **public IPFS network**. This is intentional for compatibility with standard Pinata accounts: Pinata Private IPFS is listed as an Enterprise feature. Public-network CIDs and encrypted bytes may be visible to anyone who obtains the CID, but the file contents remain encrypted if the per-file key is kept secret. This does not hide traffic metadata or CID existence. A future Enterprise option can use Pinata Private IPFS and signed access links.

## Security boundaries
- Never embed JTT's Pinata JWT or any shared credential in the APK, source code, Gradle configuration, CI artifacts, or documentation.
- A user-provided API key stored on a device may still be exposed on a rooted or compromised device. Use a dedicated restricted key and revoke it if the device is lost.
- The app currently stores decryption keys only in the local Android Keystore-protected vault. If app data is removed or the device is lost, the files cannot currently be decrypted elsewhere. Encrypted backup/recovery and key exchange are required before cross-device sync or sharing.
- Do not upload private plaintext. IPFS CIDs are identifiers, not access-control permissions.

## Annex with Memory
Optional, OFF by default. Android DocumentsProvider can expose cloud documents to compatible Storage Access Framework pickers. It does not physically merge IPFS with flash storage or increase RAM.

## Backend status
The backend directory is retained as an inactive prototype/reference. The Android direct-storage path does not depend on it. No backend deployment is required.
