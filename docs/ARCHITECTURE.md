# JUSU DRIVE architecture

## Upload
Android selects a file, encrypts it locally with AES-256-GCM, requests a short-lived upload authorization from the backend, uploads ciphertext to Pinata, then registers the resulting CID and metadata with the backend.

## Download
Android requests authorized metadata, retrieves ciphertext by CID, verifies integrity, decrypts locally, and stores plaintext only in app-controlled cache or a user-selected destination.

## Annex with Memory
Optional, OFF by default. Android DocumentsProvider exposes cloud documents to compatible Storage Access Framework pickers. It does not physically merge IPFS with flash storage or increase RAM.

## Security boundaries
- Pinata JWT: backend only.
- Account authentication: backend validates user identity.
- Encryption keys: Android Keystore-backed key management; key recovery design required.
- Metadata: persistent database with per-user authorization.
- IPFS: content addressing is not access control; encrypt private content before upload.
