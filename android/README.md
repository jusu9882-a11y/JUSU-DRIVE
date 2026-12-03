# JUSU DRIVE Android app

Open the android directory in Android Studio with JDK 17.

## Direct Pinata setup
1. Create a dedicated API key in your Pinata account.
2. Grant the key file read and write permissions: org:files:read and org:files:write.
3. In JUSU DRIVE Settings, enter the key and select **Verify and save securely**.
4. The app encrypts files on-device before uploading them to Pinata's public IPFS network.
5. Optionally enter your dedicated gateway domain in Settings; otherwise the public Pinata gateway is used.

## Important privacy detail
Uploaded objects are ciphertext, not original plaintext. Public IPFS CIDs and encrypted bytes are publicly retrievable; only a device holding the local decryption key can currently restore the original file. File names and original MIME types stay in the encrypted local index. Pinata Private IPFS requires an Enterprise plan and is not the default mode.

## Security
Android Keystore protects the Pinata credential, local index, and per-file keys at rest. It does not make them invulnerable on a rooted or compromised device. The current local-only key vault does not support device migration or account recovery yet. Back up/recovery and secure sharing must be implemented before claiming cross-device availability.

## Current implementation
- Native Compose app shell and Settings.
- Direct Pinata credential verification and encrypted storage.
- AES-256-GCM file encryption and direct upload.
- Encrypted local metadata/key vault.
- Download and local decryption.
- Cloud listing count for the first page.
