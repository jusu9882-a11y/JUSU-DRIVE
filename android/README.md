# JUSU DRIVE Android app

Open the android directory in Android Studio with JDK 17.

## Direct Pinata setup
1. Create a dedicated API key in your own Pinata account. Grant only the permissions needed for the features you use.
2. In JUSU DRIVE Settings, enter the key and select **Verify and save securely**.
3. The app verifies the key with Pinata's V3 Files API and encrypts it using Android Keystore before saving it locally.
4. Do not share your key or use a main account key with broad permissions.

## Security
Android Keystore protects the encryption key from ordinary app-data extraction. It does not make a credential invulnerable on a rooted or compromised device. Revoke a lost device's key from Pinata.

## Current state
The app has a Compose shell and direct Pinata credential connection. Actual encrypted file upload/download, cloud listing UI, local metadata database, background sync, and Annex with Memory are not yet implemented. No hosted JUSU backend is required by the selected direct mode.
