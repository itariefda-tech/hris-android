# HRIS Mobile Android

Native Android companion shell for HRIS SaaS. This is Phase A2 only: it renders a
non-sensitive build shell and intentionally has no login, API call, Attendance flow,
location, camera, notification, or production configuration.

## Baseline

| Item | Value |
|---|---|
| Application ID / namespace | `id.my.feira.app.hris.mobile` |
| Language / UI | Kotlin / Jetpack Compose / Material 3 |
| Minimum SDK | API 26 (Android 8.0) |
| Target / compile SDK | API 36 |
| Build | Gradle Wrapper, AGP 9.3.0, JDK 17 |
| Distribution | Personal publisher account; internal/closed testing only when separately approved |

## Prerequisites

Install a JDK 17 and Android SDK Command-line Tools. Configure an SDK location by
creating `local.properties` from `local.properties.example`; do not commit it. Install:

```text
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0"
```

On Windows PowerShell, use a local JDK 17 and set `sdk.dir` to the SDK path in
`local.properties`. The project never requires a globally installed Gradle.

## Commands

macOS/Linux:

```bash
./gradlew --version
./gradlew clean assembleDebug lintDebug
./scripts/check-debug-artifact.sh
```

Windows PowerShell:

```powershell
./gradlew.bat --version
./gradlew.bat clean assembleDebug lintDebug
./scripts/check-debug-artifact.ps1
```

To install only after a physical device is authorized and visible to ADB:

```text
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Environment boundary

`hrisDebugBaseUrl` is an optional local Gradle property for a future A3 debug build.
It defaults to empty, is never required for A2, and release builds always contain an
empty value. Never use a production URL or a secret in a Gradle property committed to
this repository.

## Verification status

The repository was created on 2026-08-31. The current authoring machine has no JDK or
Android SDK command-line tools, so local Android compilation/install remains a
documented A2 verification blocker. Run the commands above on a disposable developer
machine before marking A2 complete. CI provides additional evidence but does not
replace clean-shell and physical-device verification.

## References

- HRIS Mobile API contract is owned by the backend repository at
  `contracts/mobile/openapi-v1.yaml` and is not copied here until reviewed provenance
  and a checksum are recorded.
- Android architecture and phase gates: `hris-saas/docs/05-MODULES/android-mobile-blueprint.md`.

