import copy
import tempfile
import unittest
import json
import subprocess
import sys
from pathlib import Path
from a14_release_gate import COUNTS, GATES, digest, evaluate


class ReleaseGateTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.artifact = Path(self.temp.name) / 'synthetic.aab'
        self.artifact.write_bytes(b'synthetic artifact, not signed')
        self.contract = Path(self.temp.name) / 'contract.yaml'
        self.contract.write_text('openapi: 3.0.3')
        passed = {'status': 'PASS', 'reference': 'synthetic-evidence', 'owner': 'test-owner'}
        stage = {'percent': 10, 'cohort_reference': 'synthetic-cohort', 'decision': 'ACCEPT',
                 'accepted_by': 'test-owner', 'evidence_reference': 'synthetic-metrics',
                 'observation_minutes': 60, 'counts': {name: 0 for name in COUNTS}}
        stage['counts']['samples'] = 10
        final = copy.deepcopy(stage)
        final['percent'] = 100
        self.record = {'schema_version': 1, 'release_id': 'synthetic', 'version_name': 'test',
                       'version_code': 8, 'api_version': 'v1', 'release_owner': 'test-owner',
                       'support_owner': 'test-owner', 'android_commit': 'a' * 40,
                       'backend_commit': 'b' * 40, 'artifact_sha256': digest(self.artifact),
                       'contract_sha256': digest(self.contract),
                       'evidence': {name: copy.deepcopy(passed) for name in (*GATES, 'signature_verification')},
                       'policy': {'approved_by': 'test-owner', 'reference': 'synthetic-policy',
                                  'minimum_samples': 10, 'minimum_observation_minutes': 60,
                                  'maximum_counts': {name: 0 for name in COUNTS[1:]}},
                       'stages': [stage, final], 'post_release_review': passed}

    def check(self):
        return evaluate(self.record, self.artifact, self.contract)

    def test_complete_synthetic_evidence(self):
        self.assertEqual([], self.check())

    def test_pending_uat_blocks(self):
        self.record['evidence']['a13_uat']['status'] = 'PENDING'
        self.assertIn('evidence: a13_uat', self.check())

    def test_artifact_tampering_blocks(self):
        self.artifact.write_bytes(b'changed')
        self.assertIn('artifact_sha256 mismatch', self.check())

    def test_contract_drift_blocks(self):
        self.contract.write_text('changed')
        self.assertIn('contract_sha256 mismatch', self.check())

    def test_immediate_full_rollout_blocks(self):
        self.record['stages'] = [self.record['stages'][1]]
        self.assertIn('at least two rollout stages', self.check())

    def test_each_critical_counter_blocks(self):
        for name in ('duplicates', 'lost_events', 'scope_violations', 'critical_issues'):
            with self.subTest(name=name):
                self.record['stages'][0]['counts'][name] = 1
                self.assertIn('stage 1: ' + name + ' threshold', self.check())
                self.record['stages'][0]['counts'][name] = 0

    def test_missing_metrics_blocks(self):
        del self.record['stages'][0]['counts']['anrs']
        self.assertIn('stage 1: anrs', self.check())

    def test_short_observation_blocks(self):
        self.record['stages'][0]['observation_minutes'] = 1
        self.assertIn('stage 1: observation window', self.check())

    def test_nonincreasing_stages_block(self):
        self.record['stages'][1]['percent'] = 10
        self.assertIn('stage 2: increasing percentage', self.check())

    def test_boolean_counts_block(self):
        self.record['stages'][0]['counts']['samples'] = True
        self.assertIn('stage 1: samples', self.check())

    def test_unsigned_evidence_blocks(self):
        del self.record['evidence']['signature_verification']
        self.assertIn('evidence: signature_verification', self.check())

    def test_missing_review_blocks(self):
        self.record['post_release_review'] = {}
        self.assertIn('post-release review', self.check())

    def run_cli(self, raw=None):
        source = Path(self.temp.name) / 'record.json'
        source.write_text(json.dumps(self.record) if raw is None else raw)
        return subprocess.run([sys.executable, str(Path(__file__).with_name('a14_release_gate.py')),
                               str(source), '--artifact', str(self.artifact),
                               '--contract', str(self.contract), '--output',
                               str(Path(self.temp.name) / 'result.json')], capture_output=True, text=True)

    def test_cli_never_overwrites_snapshot(self):
        self.assertEqual(0, self.run_cli().returncode)
        output = Path(self.temp.name) / 'result.json'
        original = output.read_bytes()
        self.assertEqual(2, self.run_cli().returncode)
        self.assertEqual(original, output.read_bytes())

    def test_cli_pending_writes_hold(self):
        self.record['evidence']['a13_uat']['status'] = 'PENDING'
        self.assertEqual(2, self.run_cli().returncode)
        report = json.loads((Path(self.temp.name) / 'result.json').read_text())
        self.assertEqual('HOLD', report['decision'])
        self.assertIn('evidence: a13_uat', report['blockers'])

    def test_cli_malformed_input_fails_closed(self):
        for raw in ('{', '[]', 'null', '{"stages": null}'):
            with self.subTest(raw=raw):
                self.assertEqual(2, self.run_cli(raw).returncode)


if __name__ == '__main__':
    unittest.main()
