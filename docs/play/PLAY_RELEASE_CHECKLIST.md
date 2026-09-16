# Google Play release checklist

Status: `LOCAL_RELEASE_PREPARED / DISTRIBUTION_HOLD`

## Frozen candidate

- Application ID: `id.my.feira.app.hris.mobile`
- Version: `1.0.0-rc1` (`versionCode 8`)
- Minimum SDK: 26
- Target/compile SDK: 36
- Format: Android App Bundle (AAB)
- Track order after owner approval: internal testing, closed testing, then staged production

## Build boundary

Release URL and signing values are injected from protected Gradle properties or
environment variables. They must never be committed. A distributable build must pass:

```powershell
./gradlew.bat verifyReleaseReadiness clean lintRelease bundleRelease
./scripts/check-release-artifact.ps1
```

Required protected values:

- `HRIS_RELEASE_BASE_URL`
- `HRIS_SIGNING_STORE_FILE`
- `HRIS_SIGNING_STORE_PASSWORD`
- `HRIS_SIGNING_KEY_ALIAS`
- `HRIS_SIGNING_KEY_PASSWORD`

Equivalent lower-camel Gradle properties are supported for a protected local/CI
configuration. Do not put them in a tracked file.

## Owner actions before upload

- [ ] Verify the individual developer identity, legal contact, and package ownership.
- [ ] Enroll the package in Play App Signing and record key recovery owners.
- [ ] Approve the public privacy-policy URL and support contact.
- [ ] Validate `DATA_SAFETY_DRAFT.md` against the selected environment and retention policy.
- [ ] Complete content rating, app access instructions, ads declaration, and target audience.
- [ ] Approve Indonesian listing copy and privacy-safe screenshots.
- [ ] Configure crash/ANR monitoring and the observation owner.
- [ ] Confirm backend `MOBILE_MIN_SUPPORTED_VERSION` and `MOBILE_RECOMMENDED_VERSION`.
- [ ] Upload only the checksum-verified signed AAB to internal testing.
- [ ] Run install/upgrade, login, Attendance, offline receipt, Leave/correction, Supervisor,
      payslip, logout/revocation, and permission-disclosure smoke checks.

## Stop conditions

Do not upload when the readiness task fails, the AAB is unsigned, the API URL is not
the approved HTTPS endpoint, the Data Safety answers are unapproved, or any screenshot
contains employee/customer data.

