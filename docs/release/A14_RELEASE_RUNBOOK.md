# A14 staged production release controls

Status: IMPLEMENTED LOCALLY / UAT AND PRODUCTION EXECUTION PENDING.

A14 tooling evaluates an owner-supplied evidence record offline. It does not contact
Play, change flags/version floors, read operational databases, or approve deployment.
The percentage sequence in the example is a proposal, not approved business policy.

## Prepare a release record

Copy `a14-release-record.example.json` into protected release storage outside Git.
Record exact Android/backend commit IDs, app/API versions, signed AAB SHA-256 and the
backend-owned `contracts/mobile/openapi-v1.yaml` SHA-256. Use immutable evidence
references and owner identifiers; never put employee data, tokens, private URLs or
signing material in the source repository.

1. Run `./gradlew.bat verifyReleaseReadiness bundleRelease lintRelease` with authorized
   signing inputs and the approved HTTPS endpoint provided outside source.
2. Run `./scripts/check-release-artifact.ps1`. Record the result plus the independently
   checked upload certificate fingerprint/package/version from the release owner.
   The offline gate checks the record and artifact hash; it does not independently
   authenticate a sign-off or establish signer identity.
3. Attach A13 UAT, authorization/change window, current policy review, backup/restore,
   rollback rehearsal, backend health, contract regression and support evidence.
4. The owner approves cohort references, increasing percentages, minimum sample count,
   observation duration, and maximum error/crash/ANR/pending-over-SLA counts before
   rollout. Counts must cover the same bounded stage observation window. Define the
   pending SLA and metric queries in the policy reference. Missing telemetry is HOLD.
   Duplicate/lost facts, scope violations and critical issues have zero tolerance.
5. Execute each stage only through the authorized release operator. Before expansion,
   evaluate observed metrics against the policy, record device smoke and reconciled
   receipts, then record ACCEPT plus the owner and evidence reference for that stage.
   Do not expand when a stage has no evidence or breaches a threshold.
6. After the final stage, attach post-release review and supported-version decision.

## Evaluate and preserve the evidence snapshot

Python 3.11+ (standard library only):

```powershell
python scripts/a14_release_gate.py <protected-record.json> --artifact <signed.aab> --contract <backend-openapi-v1.yaml> --output <new-evaluation.json>
python -m unittest discover -s scripts -p test_a14_release_gate.py -v
```

Exit 0 means EVIDENCE_COMPLETE. Exit 2 means HOLD or malformed input. A syntactically
valid pending record produces a HOLD report listing blockers. Output creation is
exclusive: an existing snapshot is never overwritten. Hashes bind the snapshot to
the exact input bytes/artifact/contract; preserve input and output together in the
owner's immutable evidence store. The local filesystem is not tamper-proof storage.
The command evaluates full phase exit; a pending future stage keeps overall HOLD
while operators record completed stages. It is not an automated stage deployer.

## Monitoring and incident action

The observation evidence must cover login/refresh errors, crashes/ANRs, pending age,
terminal receipts/rejections, duplicate/lost Attendance and tenant/approval scope.
Correlate using bounded server receipt/request references, not raw payloads or PII.
Maintain existing server authorization and receipt reconciliation throughout rollout.

On threshold breach, stop expansion, record incident and affected version/stage, assign
the support owner, and follow [A13 rollback](../pilot/A13_ROLLBACK_RUNBOOK.md). Keep
accepted domain facts intact. A broad API disable also blocks reconciliation: use it
only for an approved emergency with an explicit recovery window. Do not raise the
minimum version or downgrade encrypted client state without a proven recovery path.
Resume requires remediation evidence and a new owner decision. Support communication
and production changes remain release-owner actions within the approved change plan.

## Verification boundary

Synthetic gate tests cover complete/pending evidence, hash drift, staged percentages,
critical counters, missing telemetry, observation windows and malformed count types.
Android build/lint/JVM and Redmi install/launch evidence are recorded in the backend
Android roadmap. UAT and actual signed production distribution remain pending.
