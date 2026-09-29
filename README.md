# HRIS Mobile Android

Native Android companion for HRIS SaaS. The current candidate provides secure
authentication, Attendance with encrypted retry/receipts, QR capture, Employee
self-service, Supervisor approvals, published payslips, and the Employee V2-derived
Compose theme. The repository contains no production URL, signing material, or
production enablement.

## Baseline

GPS follow-up (2026-09-16): the Attendance capture button now requests foreground
device GPS with precise permission, a visible 15-second timeout, accuracy display,
and retry. Fine/coarse permissions are requested together following the
[Android permission guidance](https://developer.android.com/develop/sensors-and-location/location/permissions/runtime).
Fixes expire after 60 seconds and are cleared on backgrounding or Site/date change;
take the selfie first, then acquire GPS before submitting. Coordinates, accuracy and
capture time use the existing Mobile V1 payload and encrypted outbox. Server policy
still decides acceptance. Structural checks pass. After the initial Gradle startup
stall, the authorized `:app:compileDebugKotlin` rerun passed in 2m 23s on 2026-09-16
(8 tasks: 2 executed, 6 up-to-date). No new APK, device installation, GPS UAT or
release acceptance is claimed for this source change.

| Item | Value |
|---|---|
| Application ID / namespace | `id.my.feira.app.hris.mobile` |
| Language / UI | Kotlin / Jetpack Compose / Material 3 |
| Minimum SDK | API 26 (Android 8.0) |
| Target / compile SDK | API 36 |
| Build | Gradle Wrapper, AGP 9.3.0, Kotlin Compose Compiler 2.3.21, JDK 17 |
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
./gradlew.bat testDebugUnitTest assembleDebug lintDebug
./scripts/check-debug-artifact.ps1
```

To install only after a physical device is authorized and visible to ADB:

```text
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Environment boundary

`hrisDebugBaseUrl` is an optional local debug property. Release builds accept the API
URL and signing inputs only from protected local Gradle properties or environment
variables. `verifyReleaseReadiness` rejects a missing/non-HTTPS URL, incomplete signing
values, or a missing keystore. Never commit a URL, secret, token, or signing material.

## A3 security boundary

Access tokens live only in process memory. The rotating refresh token, device-session
identifier, and bootstrap cache are encrypted using an Android Keystore AES-GCM key;
they are not stored in DataStore, Room, backups, or logs. A rejected/revoked refresh
clears the local credential and account cache. The server remains the authorization
authority: bootstrap roles/capabilities are presentation state only.

## Verification status

### Profile Archive UAT presentation

Debug/UAT builds allow screenshots for visual acceptance; release builds retain the
window-level secure-capture flag. Profile Archive consumes the existing private
personal projection and shows the most operationally useful 60% of its fields first.
Each label and value uses a bounded stacked row with 5 dp separation so long values
such as Address wrap without colliding. `Read more...` reveals the remaining fields
and `Show less` restores the bounded initial view. No synthetic profile data is used
at runtime; unavailable server fields render as `-`.

Local verification on 2026-09-29: `testDebugUnitTest` passed 54/54 with no skips,
`assembleDebug` and `lintDebug` passed, and the resulting debug APK SHA-256 is
`909fdf0d1da35508da10c2d44f20b40fbbe286395ed55901407b5ff828ffe91f`.
No ADB device was connected, so physical screenshot/layout acceptance remains UAT.

### Dashboard request recovery

The active Izin/Koreksi dashboard supports Cuti, Izin, Sakit, Izin Khusus,
Error-In/Out and Correct-In/Out. Attempted requests are encrypted per account before
transport; uncertain results keep the same UUID and body across retries and screen
recreation. Confirmed rejection allows a new request, while success shows the server
receipt ID. This does not enable offline Leave/correction acceptance.

History uses canonical Leave `request_kind` and additive Mobile API correction
`regularization_type`/`time` fields. Older servers retain generic correction labels
until the companion backend update is installed. Partial history errors remain
visible; cancelled/draft/unknown states are not displayed as pending. File input is
bounded to 2 MB before Base64 encoding. Device UAT and deployment remain separate
from local unit/build/lint verification.

The A2 foundation is locally verified on macOS with Eclipse Temurin JDK 17.0.20.1,
Android SDK Platform 36, Build Tools 36.0.0, and platform-tools: `clean assembleDebug
lintDebug` succeeds. CI is supplementary and does not replace clean-shell or
physical-device verification. Lint's policy-controlled target/version update notices are expected:
the frozen API-36 baseline and portrait-only V1 support envelope must not be widened
merely to silence an update check.

Windows PowerShell verification on 2026-09-01 used Temurin JDK 17.0.17 and Android SDK
Platform 36, Build Tools 36.0.0, and platform-tools. `clean assembleDebug lintDebug`
passed in the normal checkout with 49 tasks (23 executed, 26 cached) and produced debug
APK SHA-256 `13e5e685da48170a65a3b0c6376b389d51c0524eca60474c9a3f0abb1a2e1b46`. A fresh
`origin/main` clone at `1108b08a2dbad64478eaf634f1e405e04fe82113` repeated the gate in
22 seconds (22 executed, 26 cached, 1 up-to-date), generated HTML/SARIF lint reports,
and reproduced the same APK checksum.

Physical-device smoke evidence on 2026-09-01: that exact debug APK installed and
cold-launched twice on an authorized Xiaomi `2201116SG` running Android 13/API 33
(1080×2400), with `MainActivity` focused after 2.582 seconds and 2.223 seconds. UI
automation confirmed the non-sensitive shell and `0.1.0-a2-debug` metadata. A3 adds only
the normal `INTERNET` permission for its HTTPS client; it still declares no camera,
location, or other sensitive permission. This is one
mid-range device smoke check only; the API 26 and current-API device matrix is still
required before A2 exit.

A3 local verification on 2026-09-01: `testDebugUnitTest` passed 2/2 (concurrent
refresh serialisation and revoked-refresh fail-closed cache clearing), `assembleDebug`
and `lintDebug` passed. APK SHA-256
`3d6e023f7dfa097f876093d4501ccf0603368aceac386df07a52d2055cfd7ddc` installed and
cold-launched on the same Android 13/API 33 device. A live login/revocation UI test is
deferred: the local client has no configured HTTPS endpoint and the backend remains
`MOBILE_API_ENABLED=0`. The device was locked when the post-install UI hierarchy was
captured, so this is launch/install evidence, not UI acceptance evidence.

## A4 local sync scaffold

A4 is started as a contained local scaffold. Room 2.8.4, KSP 2.3.6, and WorkManager
2.11.2 provide a reviewable version-1 outbox schema, account-bound compare-and-set
claims, lease recovery, bounded retry/backoff with jitter, terminal states, and unique
work names derived from opaque server account references. The only accepted operation
type is `synthetic.echo`. The worker currently recovers expired leases only; network
submission, Attendance operations, and production enablement remain disabled.

Local JVM verification now has 7 PASS / 0 FAIL / 0 SKIP across authentication refresh,
revocation clearing, outbox state transitions, bounded backoff, and account-isolated
work naming. Room's exported schema is under `app/schemas/`.

## A7 capability checkpoint

The resumed A7 slice parses server-returned Employee capabilities from bootstrap.
Local JVM tests use `org.json:json` through `testImplementation` because the Android
SDK JSON stubs do not execute on the JVM. The dependency is not packaged in the app.
Malformed JSON returns no snapshot; absent capabilities do not enable features.

This is not a completed Employee self-service flow. The backend still disables Leave
and Notifications with `NOT_RELEASED_IN_A1`; their submission/feed adapters and the
regularization flow are not implemented here. The current signed-in activity renders
Attendance, so capability text in `AuthRoot` is not proof of an accessible ESS screen.
Device acceptance and full A7 exit remain pending.

Targeted regression:

```powershell
./gradlew.bat testDebugUnitTest --tests 'id.my.feira.app.hris.mobile.auth.BootstrapSnapshotParserTest' --tests 'id.my.feira.app.hris.mobile.auth.RefreshGateTest'
```

Full local gate: `./gradlew.bat clean testDebugUnitTest assembleDebug lintDebug`.

Resumed verification on 2026-09-15: targeted parser/refresh tests passed 5/5; the
full JVM suite passed 14/14 with no failures or skips; debug APK assembly passed.
Lint initially failed on the SDK path's unescaped Windows drive separator in ignored
`local.properties`. After correcting it, `lintDebug --rerun-tasks` passed without
adding a baseline or suppression. The backend Mobile API/Attendance regression
passed 17/17 on disposable databases. Device/E2E acceptance remains pending.

## References

- HRIS Mobile API contract is owned by the backend repository at
  `contracts/mobile/openapi-v1.yaml` and is not copied here until reviewed provenance
  and a checksum are recorded.
- Android architecture and phase gates: `hris-saas/docs/05-MODULES/android-mobile-blueprint.md`.

## A12 release preparation

The frozen local candidate is `1.0.0-rc1` (`versionCode 8`), API 26–36. Release setup,
Data Safety inventory, and store copy are under `docs/play/`. The source tree contains
no production URL or signing material. A bundle is distributable only after
`verifyReleaseReadiness`, release lint/build, and `scripts/check-release-artifact.ps1`
all pass with owner-controlled inputs. Play upload remains a separate owner action.

## A13 controlled-pilot preparation

The acceptance matrix, issue log, and rollback runbook are under `docs/pilot/`. A
non-mutating device metadata/cold-launch check is available at
`scripts/check-a13-device-smoke.ps1`. Closed distribution remains blocked until the
signed A12 gate and all named A13 owners and workflow evidence are complete.

## Accelerated A4/A6/A7 delivery (2026-09-15)

This checkpoint supersedes the earlier capability-only/A4 scaffold descriptions.
Attendance is encrypted before transactional enqueue, delivered by an account-bound
WorkManager worker, and shown separately as pending/accepted/rejected in Antrean.
The activity and worker share one serialized refresh gate. Terminal payloads retain
only the server receipt/error. Private today context supports cached startup.

Employee tabs include schedule, Leave, correction and sanitized notifications when
server capabilities allow them. Drafts are encrypted and account-scoped; attachments
are bounded to 2 MB. Online submissions preserve their UUID across uncertain replies.
Server approval rules remain canonical.

Offline acceptance is server-controlled: default age setting zero permits only a
60-second delivery window. Changed business dates/expired captures require correction.
Server receipt time remains authoritative; this is not multi-day offline timekeeping.
QR must pass server signature/expiry/Site/action validation when delivered.

Attendance delivery follow-up (2026-09-23): submit now persists an encrypted intent,
schedules recovery, and attempts that exact transaction immediately on an IO thread.
Manual sync and WorkManager use the same account-bound delivery adapter. Atomic claims
prevent concurrent delivery, and completion is fenced by the claim's lease. Pending
transactions are reused for the same action/business date; older days do not block a
new day's submission. Manual sync bypasses local network backoff (including legacy
rows without diagnostics), but respects recorded server busy/rate-limit backoff.
Automatic retry jitter stays below the corresponding WorkManager retry interval to
avoid missing the first retry tick. A retrying row does not stop other due rows.

Retry diagnostics and correlation references are encrypted with the original request;
the adapter sends only the unchanged request, including its original timestamp and
event ID. Existing unwrapped outbox rows remain readable. Terminal rows retain only
the server result. Antrean distinguishes pending from terminal outcomes and waits for
actual manual delivery completion. Only a matching accepted receipt can mark a row
synced; a check-in made through the web does not establish success for a different
Android event. Device/UAT verification and a 500-user Mobile API load test are still
required; local regression tests do not establish production capacity.

The SQL lease/account regression can also be run without Android:

```text
python3 -m unittest discover -s scripts -p test_outbox_sql.py
```

This uses disposable in-memory SQLite and the actual DAO statements. It does not
replace Room/Keystore, process-death, or physical-device acceptance. Rollback to an
older APK must account for the new encrypted retry metadata envelope; do not downgrade
with pending rows without a tested compatible reader and a data-preserving procedure.

The earlier checkpoint compiled; later changes were published without new tests/build
at the user's request. Device acceptance for the changed delivery, QR and ESS flows
remains pending. Source promotion does not deploy or enable the backend.

## A14 production release controls

Local release-record and rollout-evidence tooling is documented in
[the A14 runbook](docs/release/A14_RELEASE_RUNBOOK.md). It checks exact artifact and
contract hashes, owner evidence, stage metrics and post-release review without
contacting production. UAT and actual production rollout remain pending.

## Attendance dashboard header

The Attendance banner displays the signed-in bootstrap `displayName` at 26 sp
(previously the 29 sp Masuk / Pulang heading). The motivational text remains on one
line and scrolls continuously when it overflows. The borderless header grid places
Project and account name at upper left and the account photo at upper right. The
marquee shares the next row with the device clock. Menu then notification buttons
occupy the bottom-left cells; the duty badge sits below the clock at bottom right.
The clock caption and Discipline slogan are removed.
The banner label is `ATTENDANCE: {Project}`, using only today's canonical Site name.
The separate Site/date header and language mock button are removed. Logout replaces
the People/Empower/Progress slogan beside the company name. Header buttons use
contrasting icons and 48 dp touch targets. Company branding remains static until the Mobile API supplies tenant
branding; a Client name is never substituted for the Project or tenant.

Profile photos use authenticated `GET /api/v1/mobile/me/profile-photo` through the
shared account/refresh gate. The backend derives the photo from the existing profile
source and returns a metadata-free JPEG thumbnail (up to 256x256 / 128 KiB) with no
public path. Android bounds and validates the response, blocks redirects, keeps the
bitmap in composition memory only, and provides loading/empty/error/retry states.
The backend endpoint must be deployed before the connected app can display photos.

## Foreground location acquisition

Attendance uses high-accuracy Fused Location for current device coordinates. After
3 seconds, available platform fused/GPS/network providers also participate; acquisition
is bounded to 30 seconds. Precise permission is required, samples older than 15 seconds
are rejected, and captured fixes expire after 60 seconds from their sensor timestamp.
Leaving the foreground cancels capture and clears the fix. Accuracy is shown to the
user; geofence and receipt acceptance remain server-owned. No Site-coordinate fallback
or background-location permission is used.
