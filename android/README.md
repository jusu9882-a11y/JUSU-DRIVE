# Android app

Open the `android/` directory in Android Studio with JDK 17.

## Current state
Initial Compose application shell only. It does not yet authenticate, upload, download, or connect to Pinata.

## Planned modules
- Account authentication and session handling
- Encrypted upload/download pipeline
- Room metadata cache and WorkManager queue
- Annex with Memory (opt-in Android DocumentsProvider)
- File/folder management and offline availability

Do not add Pinata credentials to this project.
