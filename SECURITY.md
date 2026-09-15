# HRIS Android security baseline

## Protected assets and controls

| Risk | Control in the A10 candidate |
|---|---|
| Token theft | Access token stays in process memory; rotating refresh token and session ID use Android Keystore AES-GCM storage; server revocation and refresh-reuse detection fail closed. |
| Cross-account cached data | Feature caches use opaque account namespaces, AES-GCM encryption, and account cleanup on logout. Undecryptable data is deleted. |
| Screenshot or recent-app capture | `FLAG_SECURE` protects the complete authenticated and authentication UI. |
| Backup or device transfer | Android backup is disabled and both cloud-backup and device-transfer rules exclude the application root. |
| Cleartext production traffic | Main/release configuration denies cleartext. Only the debug resource variant permits named emulator/LAN development hosts. |
| Supervisor role leakage | Attendance loading, polling, and sync scheduling run only when the server enables the Attendance capability. |
| Payslip leakage | The server returns only the authenticated Employee's approved canonical records; the app has no public-storage download. |
| Sensitive response caching | Mobile API responses use private no-store headers and are never browser-cacheable. |

Certificate pinning is intentionally omitted because the project has no approved backup-pin and rotation process. Play Integrity and biometric gating require product/security policy plus Play/device integration; neither is represented as an active control in this candidate.

## Incident and revocation runbook

1. Revoke the affected mobile device session in HRIS; do not disable tenant authorization controls.
2. If refresh-token reuse is detected, keep the full token family revoked and require login again.
3. Disable `MOBILE_API_ENABLED` for containment when compromise is broad; Attendance already accepted by the server remains authoritative.
4. Use correlation IDs and sanitized audit events for investigation. Never request tokens, passwords, selfie bytes, or payslip contents in support logs.
5. Ask the user to clear application data or reinstall only after pending Attendance state has been reconciled with server receipts.
6. Restore service by capability/version rollout after the affected build and session population are identified.

## Direct dependency inventory

The version catalog is the source of truth. The A10 candidate directly uses AndroidX Core, Lifecycle, Activity Compose, Compose Material/UI, Room, WorkManager, ZXing Embedded, KSP, JUnit, and Espresso. Gradle dependency resolution is the transitive inventory; a release SBOM and license review remain an A12 gate.
