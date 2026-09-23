"""Run the actual Room DAO statements against a disposable in-memory SQLite DB.

This checks SQL concurrency guards, not Android/Room/Keystore integration.
Run: python3 -m unittest discover -s scripts -p test_outbox_sql.py
"""
import re
import sqlite3
import unittest
from pathlib import Path


SOURCE = (Path(__file__).resolve().parents[1] /
          "app/src/main/java/id/my/feira/app/hris/mobile/sync/OutboxDatabase.kt").read_text()
QUERIES = dict((name, sql) for sql, name in re.findall(
    r'@Query\("([^"\n]+)"\)\s+fun (\w+)\(', SOURCE))


class OutboxSqlTest(unittest.TestCase):
    def setUp(self):
        self.db = sqlite3.connect(":memory:")
        self.db.row_factory = sqlite3.Row
        self.db.execute("""CREATE TABLE mobile_outbox_events (
            clientEventId TEXT PRIMARY KEY, accountScope TEXT NOT NULL,
            operationType TEXT NOT NULL, requestJson TEXT NOT NULL,
            state TEXT NOT NULL, attemptCount INTEGER NOT NULL,
            nextAttemptAtEpochMs INTEGER NOT NULL, leaseUntilEpochMs INTEGER,
            createdAtEpochMs INTEGER NOT NULL, updatedAtEpochMs INTEGER NOT NULL)""")

    def tearDown(self):
        self.db.close()

    def query(self, name, **args):
        return self.db.execute(QUERIES[name], args)

    def insert(self, event="event", account="usr_test", state="PENDING_SYNC", due=100):
        self.db.execute("INSERT INTO mobile_outbox_events VALUES (?,?,?,?,?,?,?,?,?,?)",
                        (event, account, "attendance.checkin", "{}", state, 0, due, None, 100, 100))

    def claim(self, account="usr_test", event="event", state="PENDING_SYNC", updated=100, now=100, lease=300100):
        return self.query("claim", account=account, eventId=event, expectedState=state,
                          expectedUpdatedAt=updated, now=now, lease=lease).rowcount

    def test_only_one_owner_and_no_cross_account_claim(self):
        self.insert()
        self.assertEqual(0, self.claim(account="usr_other"))
        self.assertEqual(1, self.claim())
        self.assertEqual(0, self.claim())

    def test_expired_owner_cannot_finish_or_retry_new_owner(self):
        self.insert()
        self.claim()
        self.assertEqual(1, self.query("recoverExpiredLeases", accountScope="usr_test", nowEpochMs=300101).rowcount)
        self.assertEqual(1, self.claim(state="RETRYING", updated=300101, now=300102, lease=600102))
        self.assertEqual(0, self.query("completeTerminal", clientEventId="event", accountScope="usr_test",
                                      terminalState="SYNCED", nowEpochMs=300103, lease=300100).rowcount)
        self.assertEqual(0, self.query("scheduleRetry", clientEventId="event", accountScope="usr_test",
                                      nextAttemptAtEpochMs=330103, nowEpochMs=300103, lease=300100).rowcount)
        self.assertEqual(1, self.query("completeTerminal", clientEventId="event", accountScope="usr_test",
                                      terminalState="SYNCED", nowEpochMs=300103, lease=600102).rowcount)
        self.assertEqual(0, self.claim(state="SYNCED", updated=300103))

    def test_deferred_rows_do_not_hide_due_rows_from_manual_batch(self):
        for n in range(25):
            self.insert(event=f"deferred-{n}", state="RETRYING", due=900)
        self.insert(event="due")
        rows = self.query("candidates", account="usr_test", now=100, manual=True).fetchall()
        self.assertEqual("due", rows[0]["clientEventId"])
        rows = self.query("candidates", account="usr_test", now=100, manual=False).fetchall()
        self.assertEqual(["due"], [r["clientEventId"] for r in rows])

    def test_terminal_and_other_accounts_are_never_retry_candidates(self):
        for state in ("SYNCED", "REJECTED", "EXPIRED", "CONFLICT"):
            self.insert(event=state, state=state)
        self.insert(event="private", account="usr_other")
        self.assertEqual([], self.query("candidates", account="usr_test", now=100, manual=True).fetchall())
        self.assertEqual(0, self.query("pendingCount", accountScope="usr_test").fetchone()[0])

    def test_duplicate_lookup_is_not_limited_to_recent_history(self):
        self.insert(event="pending")
        for n in range(40):
            self.insert(event=f"history-{n}", state="SYNCED")
        rows = self.query("pendingOperation", account="usr_test", operation="attendance.checkin").fetchall()
        self.assertEqual(["pending"], [r["clientEventId"] for r in rows])
        visible = self.query("recent", accountScope="usr_test").fetchall()
        self.assertEqual("pending", visible[0]["clientEventId"])


if __name__ == "__main__":
    unittest.main()
