# Data Safety working draft

Status: `OWNER_VALIDATION_REQUIRED`

This file is an engineering inventory, not a final legal declaration. The Play/legal
owner must compare it with the deployed backend, contracts, retention, support vendors,
and privacy policy before submitting the form.

## Observed application behavior

- Accounts are provisioned by an employer/administrator. The app has sign-in but no
  self-service account creation.
- First-party HRIS APIs process account identity, employee assignment, schedule,
  Attendance actions, approximate/precise foreground location, optional selfie/photo,
  QR payload, Leave/correction content and attachments, notifications, approval actions,
  and published payslip data.
- Device/session identifiers and request receipts support authentication, retry,
  reconciliation, security, and audit.
- Sensitive local credentials, outbox payloads, drafts, and cache are encrypted with an
  Android Keystore key. Release networking requires HTTPS.
- Camera and location are requested only while the user performs the relevant foreground
  action. The manifest does not request background location.
- The current dependency inventory contains no advertising, analytics, or third-party
  crash-reporting SDK. Recheck the final dependency graph before every submission.

## Answers that require an owner decision

- Exact Play data-type mapping, required/optional flags, retention periods, and whether
  any infrastructure/support provider counts as sharing.
- Public privacy-policy and data/account deletion request URLs.
- Employer/legal retention rules for Attendance, Leave, approval, and payroll records.
- Whether users may request account deletion directly or must use their employer's HR
  process, and how access revocation differs from statutory record retention.
- Production encryption, backup, incident-response, and deletion evidence.

Do not claim that data is never collected, never shared, or deletable on demand until
the owner validates those statements for the actual release environment.

