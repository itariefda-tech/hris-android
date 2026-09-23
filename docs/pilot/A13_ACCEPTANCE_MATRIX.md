# A13 controlled pilot acceptance matrix

Status: `PREPARED / CLOSED_DISTRIBUTION_HOLD`

Candidate source version: `1.0.0-rc1` (`versionCode 8`)

This matrix records only observed evidence. A checked source/build item does not replace
human acceptance of an HRIS workflow or authorize production data use.

## Technical entry gate

- [x] Package identity remains `id.my.feira.app.hris.mobile`.
- [x] API envelope remains `minSdk 26` through `targetSdk 36`.
- [x] Debug candidate builds and installs on Xiaomi Redmi `2201116SG`, Android 13/API 33.
- [x] Debug candidate cold-launches `MainActivity` without an immediate crash.
- [ ] Owner-signed release AAB passes `verifyReleaseReadiness` and signature verification.
- [ ] Approved HTTPS release endpoint and backend commit are recorded outside source.
- [ ] Named pilot tenant, Employee/Supervisor group, Site, shift window, and consent owner exist.
- [ ] Privacy/Data Safety, support, monitoring, backup, and incident owners approve entry.

## Physical-device matrix

| Device category | Required evidence | Status |
|---|---|---|
| Android 8/API 26 minimum | Install, cold/warm launch, permissions, core flow | PENDING |
| Android 11–13 field phone | Redmi API 33 install and cold launch | PARTIAL |
| Android 16/API 36 current | Install, permissions, background restrictions | PENDING |
| Representative low-memory phone | Lifecycle, camera, GPS, outbox recovery | PENDING |

Latest Redmi evidence (2026-09-16): APK SHA-256
`16a673c1487061b3184db2b150457a03c50313684c7a38b19d497c1768373060` installed with
`adb install -r`; the A13 smoke script confirmed model `2201116SG`, API 33, version
`1.0.0-rc1-debug`, focused `MainActivity`, and a 1,807 ms cold launch. UI hierarchy
confirmed the application root was visible. This is launch evidence, not acceptance of
the unchecked business workflows below.

## Employee acceptance

- [ ] Login, bootstrap identity, tenant, Site, role, and version compatibility are correct.
- [ ] Roster and today's Site/shift match the server.
- [ ] GPS check-in and check-out show accepted server receipts exactly once.
- [ ] Selfie policy, denial, retry, and cleanup match the server capability.
- [ ] Valid, expired, wrong-Site, wrong-action, and invalid-signature QR outcomes are correct.
- [ ] Offline enqueue survives force-stop/reboot and resends the same event ID once online.
- [ ] Response loss/retry produces one Attendance fact and one reconcilable receipt.
- [ ] Leave and correction drafts survive relaunch, submit once, and appear in history.
- [ ] Schedule, sanitized notifications, and published payslip are scoped to the signed-in user.
- [ ] Logout clears account-scoped cache and makes a revoked session fail closed.

## Attendance delivery regression gate (2026-09-23)

All items below remain pending device/server evidence. Use an approved disposable
tenant/database for load and failure-injection tests, never operational employee data.

- [ ] Repeat the affected 10-user UAT using the exact patched APK and backend versions;
  online submission returns a matching server receipt without requiring web check-in.
- [ ] Interrupt a response after server commit, then manually sync; the original event
  ID/payload is replayed and exactly one canonical Attendance fact exists.
- [ ] Run foreground submit, manual sync, and worker recovery together; no duplicate
  Attendance fact, lost intent, or stale lease completion occurs.
- [ ] Restart/kill the app and switch networks with pending evidence; preserve data and
  show the server's accepted/expired result rather than a false success.
- [ ] A pending event from an earlier day does not block today's new event. Terminal
  errors are excluded from the waiting count, including transactions beyond recent history.
- [ ] Expired capture, expired session, server busy, rate limiting, and web-created
  check-in produce actionable messages and retain correlation references where supplied.
- [ ] Exercise Mobile API bursts at 10, 50, 100, and 500 synthetic users against the
  representative test environment. Record throughput, p50/p95/p99 receipt latency,
  status/error codes, oldest pending age, and final reconciliation. Require zero lost
  or duplicate facts, and evaluate latency against an explicitly agreed service target.

## Supervisor acceptance

- [ ] Inbox contains only the exact assigned current approval step.
- [ ] Detail/history matches the canonical request and omits unrelated employee data.
- [ ] Approve/reject requires online state and preserves the same request key.
- [ ] Stale revision, reassignment, duplicate decision, and lost response fail safely.
- [ ] Employee role cannot open Supervisor data after account/role switching.

## Lifecycle, observability, and rollback

- [ ] Rotation, background/foreground, process death, reboot, and network change preserve state.
- [ ] No token, password, raw selfie, payslip content, or unrestricted PII appears in logs.
- [ ] Client/server correlation proves no lost or duplicate Attendance fact.
- [ ] Login, refresh, outbox, receipt, rejection, crash, and ANR metrics are observable.
- [ ] Minimum/recommended-version behavior is exercised without deleting pending data.
- [ ] Kill switch and prior-build containment drill complete without deleting domain facts.
- [ ] Product, HR/Operations, Security/Privacy, Backend/DB, Support, and Release owners sign off.

## Current decision

`NO-GO FOR CLOSED DISTRIBUTION`. Local debug installation evidence exists, but the signed
A12 entry gate, approved pilot scope, required device matrix, workflow reconciliation,
monitoring, rollback drill, and named sign-offs are not complete.
