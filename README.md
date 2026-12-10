# Stride

Stride is an Android application built with Kotlin and Jetpack Compose. Its feature set includes personal money tracking, habits and goals, foreign-exchange conversion, transaction import/parsing, receipt scanning, and AI-assisted insights. Firebase services support authentication and cloud data, while Room provides local persistence.

## Development setup

1. Open the project in the latest stable Android Studio version that supports the Android Gradle Plugin configured in this repository.
2. Use JDK 21 to run Gradle (the version used by CI); the Android module currently targets Java 11 bytecode.
3. Provide the Firebase configuration required by your environment. The Google Services Gradle plugin is configured to warn when its configuration file is absent, but Firebase-backed features will not work correctly without a valid project configuration.
4. Keep local secrets in the ignored `.env` file. Use `.env.example` to document required variable names without committing secret values.
5. Sync Gradle, then build and run the `:app` configuration on an Android device or emulator.

## Useful Gradle checks

Run these from the repository root:

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebugAndroidTest
./gradlew :app:lintDebug
```

The repository's configured Android SDK and Gradle/JDK requirements must be installed before these checks can run.

## Architecture at a glance

- **UI:** Jetpack Compose and Material 3.
- **Application state:** Android lifecycle-aware ViewModels.
- **Local persistence:** Room and DataStore.
- **Cloud services:** Firebase Authentication, Firestore, and Firebase AI.
- **Networking:** Retrofit/OkHttp with Moshi.
- **Testing:** JUnit, coroutine test utilities, Robolectric, and Compose UI test dependencies.

Keep UI composables focused on presentation. Put business rules and persistence operations behind repositories/ViewModels so they can be tested independently.

## Security and data-handling checklist

Stride can contain sensitive financial and personal information. Before shipping a production build:

- Never ship demo PINs, recovery codes, API keys, or credentials in source code or user-facing error messages.
- Local PIN and recovery hashes use versioned PBKDF2 derivation, with legacy SHA-256 verification retained for upgrade after successful PIN entry. The Room vault is configured for SQLCipher encryption; its high-entropy passphrase is wrapped by a non-exportable Android Keystore AES-GCM key.
- Existing plaintext Room databases are converted to an encrypted copy, integrity-checked, and only then have the plaintext source removed. Exercise this migration on supported Android devices before release; loss of the Keystore key or wrapped-key metadata intentionally fails closed rather than silently creating a new database key.
- Local PIN and recovery attempts are throttled with escalating lockout delays. Keep recovery codes private and out of logs or support messages.
- Android Auto Backup is disabled, and backup/data-transfer rules exclude private app data. Revisit this only alongside a reviewed, explicit export-and-restore design.
- Enforce Firebase Authentication and Firestore Security Rules on the server. Client-side checks are not an authorization boundary.
- Avoid logging transaction contents, authentication material, receipt data, or AI prompts containing personal information.
- Treat SMS and receipt parsing as untrusted input. Show users a review step before saving imported transactions and prevent duplicate imports.
- Keep release signing material and all environment-specific secrets outside version control.

## Contribution workflow

Make changes on a feature branch, add or update tests for behavior changes, and run the Gradle checks above before opening a pull request. Do not commit generated build output, local configuration, signing keys, or production user data.
