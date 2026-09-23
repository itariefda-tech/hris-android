# A13 issue and gate log

| ID | Severity | Finding | Owner | Required closure |
|---|---|---|---|---|
| A13-G01 | Blocker | No owner-signed AAB or approved HTTPS release endpoint | Release owner | Signed candidate passes readiness and signature checks |
| A13-G02 | Blocker | Pilot tenant, users, Site, shift, consent, and observation window are unnamed | Product / HR Operations | Record approved bounded pilot cohort outside source |
| A13-G03 | High | Only one API 33 Redmi has install/cold-launch evidence | Mobile / Operations | Complete API 26, field, current API, and low-memory matrix |
| A13-G04 | High | A4–A9 real workflow reconciliation is not yet recorded | Backend / domain owners | Complete acceptance matrix with server receipts and duplicate checks |
| A13-G05 | High | Crash/ANR and server correlation monitoring owner is not recorded | Support / Release | Approve dashboards, thresholds, and response owner |
| A13-G06 | High | Kill-switch/prior-build rollback drill is not recorded | Release / Backend | Execute bounded drill and preserve audit evidence |
| A13-D01 | Blocker | Reported 10-user UAT: Android check-in remains queued after repeated manual sync while web check-in succeeds. Source inspection found scheduled-only submit/manual retry, retry-tick mismatch, and misleading terminal counts. Local delivery fix is under verification; deployed error/correlation evidence is not available. | Mobile / Backend / QA | Verify the patched APK with the affected UAT cohort, reconcile each event with server receipts, and pass the Mobile API concurrency gate before expansion. |

The G-series entries are release gates, not proof of application defects. D-series
entries record reported defects and their evidence limits. Do not lower their severity
to force a rollout decision.
