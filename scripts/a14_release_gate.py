"""Offline A14 evidence gate. Never contacts a server or performs a rollout."""
import argparse
import hashlib
import json
from pathlib import Path
import re


GATES = ("a13_uat", "release_authorization", "policy_review", "backup_restore",
         "rollback_drill", "backend_health", "contract_regression", "support_ready")
COUNTS = ("samples", "errors", "crashes", "anrs", "duplicates", "lost_events",
          "scope_violations", "pending_over_sla", "critical_issues")


def digest(path):
    with Path(path).open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def evaluate(record, artifact, contract):
    """Return blockers; missing evidence fails closed, including unobserved stages."""
    blockers = []
    def require(condition, reason):
        if not condition:
            blockers.append(reason)
    require(record.get("schema_version") == 1, "schema_version")
    for name in ("release_id", "version_name", "api_version", "release_owner", "support_owner"):
        require(isinstance(record.get(name), str) and bool(record[name].strip()), name)
    require(type(record.get("version_code")) is int and record["version_code"] > 0, "version_code")
    for name in ("android_commit", "backend_commit"):
        require(bool(re.fullmatch(r"[0-9a-f]{40}", str(record.get(name, "")))), name)
    require(record.get("artifact_sha256") == digest(artifact), "artifact_sha256 mismatch")
    require(record.get("contract_sha256") == digest(contract), "contract_sha256 mismatch")
    evidence = record.get("evidence", {})
    for name in (*GATES, "signature_verification"):
        item = evidence.get(name, {})
        require(item.get("status") == "PASS" and bool(item.get("reference")) and
                bool(item.get("owner")), "evidence: " + name)
    policy = record.get("policy", {})
    require(bool(policy.get("approved_by")) and bool(policy.get("reference")), "approved rollout policy")
    limits = policy.get("maximum_counts", {})
    for name in COUNTS[1:]:
        require(type(limits.get(name)) is int and limits[name] >= 0, "limit: " + name)
    for name in ("duplicates", "lost_events", "scope_violations", "critical_issues"):
        require(limits.get(name) == 0, "zero tolerance: " + name)
    minimum = policy.get("minimum_samples")
    duration = policy.get("minimum_observation_minutes")
    require(type(minimum) is int and minimum > 0, "minimum_samples")
    require(type(duration) is int and duration > 0, "minimum_observation_minutes")
    stages = record.get("stages", [])
    require(len(stages) >= 2, "at least two rollout stages")
    previous = 0
    for index, stage in enumerate(stages):
        prefix = f"stage {index + 1}: "
        percent = stage.get("percent")
        valid = type(percent) in (int, float) and previous < percent <= 100
        require(valid, prefix + "increasing percentage")
        if valid:
            previous = percent
        require(bool(stage.get("cohort_reference")), prefix + "cohort reference")
        require(stage.get("decision") == "ACCEPT" and bool(stage.get("accepted_by")) and
                bool(stage.get("evidence_reference")), prefix + "owner acceptance")
        observed = stage.get("observation_minutes")
        require(type(observed) is int and type(duration) is int and observed >= duration,
                prefix + "observation window")
        metrics = stage.get("counts", {})
        for name in COUNTS:
            value = metrics.get(name)
            valid_count = type(value) is int and value >= 0
            require(valid_count, prefix + name)
            if valid_count:
                if name == "samples":
                    require(type(minimum) is int and value >= minimum, prefix + "sample floor")
                else:
                    require(type(limits.get(name)) is int and value <= limits[name], prefix + name + " threshold")
    require(previous == 100, "final stage must reach 100 percent")
    review = record.get("post_release_review", {})
    require(review.get("status") == "PASS" and bool(review.get("reference")) and
            bool(review.get("owner")), "post-release review")
    return blockers


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("record", type=Path)
    parser.add_argument("--artifact", type=Path, required=True)
    parser.add_argument("--contract", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    try:
        raw = args.record.read_bytes()
        record = json.loads(raw)
        blockers = evaluate(record, args.artifact, args.contract)
        result = {"schema_version": 1, "decision": "HOLD" if blockers else "EVIDENCE_COMPLETE",
                  "record_sha256": hashlib.sha256(raw).hexdigest(),
                  "artifact_sha256": digest(args.artifact), "contract_sha256": digest(args.contract),
                  "blockers": blockers,
                  "boundary": "Offline evidence evaluation only; no deployment or authorization implied."}
        # Exclusive creation preserves each evidence snapshot; choose a new path for reruns.
        with args.output.open("x", encoding="utf-8") as stream:
            json.dump(result, stream, indent=2)
            stream.write("\n")
        print(result["decision"])
        return 2 if blockers else 0
    except (OSError, ValueError, TypeError, AttributeError, KeyError) as error:
        print("HOLD: invalid input or unavailable output (" + type(error).__name__ + ")")
        return 2


if __name__ == "__main__":
    raise SystemExit(main())
