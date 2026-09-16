# A13 pilot containment and rollback runbook

## Trigger

Contain the pilot for unauthorized scope, wrong tenant/Site, lost or duplicate Attendance,
refresh loops, unreconciled outbox items, sensitive-data exposure, crash/ANR threshold
breach, or an owner-declared stop.

## Ordered response

1. Stop expanding the closed-test cohort and record the affected app/backend versions.
2. Disable the Mobile API only through the approved environment change owner when broad
   containment is necessary. Do not mutate source or production configuration ad hoc.
3. Preserve accepted Attendance, approval, Leave, correction, and payroll facts.
4. Record pending event IDs, receipt IDs, account/session references, timestamps, and
   server correlation IDs without copying payloads or personal data into this repository.
5. Reconcile pending/accepted/rejected events through the canonical server status path.
6. Revoke affected mobile sessions when credentials or device ownership are at risk.
7. Keep the prior supported signed build available; do not attempt an unsafe downgrade
   over encrypted state without a rehearsed migration/recovery path.
8. Resume only after root cause, bounded fix, repeated phase gate, and owner approval.

## Prohibited recovery shortcuts

- Do not delete Attendance or approval facts to make a retry appear clean.
- Do not clear app data before recording pending event/receipt evidence.
- Do not reset the database, reuse another tenant, bypass capability checks, or weaken
  version/security enforcement.

