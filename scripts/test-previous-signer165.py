"""Host checks for the protected Android release, without signing credentials."""
from datetime import datetime, timedelta, timezone
from unittest import TestCase, main
import previous_signer165 as proof


class PreviousSigner(TestCase):
    def setUp(self):
        self.now = datetime.now(timezone.utc)
        self.run = dict(id=proof.RUN, repository=dict(full_name=proof.REPO),
                        path='.github/workflows/android-personal.yml', event='push',
                        head_branch=proof.BRANCH, head_sha=proof.COMMIT, run_attempt=1,
                        status='completed', conclusion='success')
        self.job = dict(id=proof.JOB, run_id=proof.RUN, name='personal',
                        head_sha=proof.COMMIT, run_attempt=1, status='completed',
                        conclusion='success', completed_at=(self.now-timedelta(days=2)).isoformat(),
                        steps=[dict(name=n, conclusion='success')
                               for n in (proof.CHECK, proof.SIGN, proof.PROTECT)])
        self.item = dict(name=proof.NAME, id=proof.ARTIFACT, expired=False)

    def verify(self, items, cert=proof.CERT_SHA256):
        return proof.verify(self.run, self.job, dict(total_count=len(items), artifacts=items), cert, self.now)

    def test_available_requires_binary_even_after_one_day(self):
        self.assertEqual(self.verify([self.item]), 'archive')

    def test_expiration(self):
        self.assertEqual(self.verify([]), 'pinned')
        self.assertEqual(self.verify([dict(self.item, expired=True)]), 'pinned')
        self.job['completed_at'] = (self.now-timedelta(hours=23)).isoformat()
        with self.assertRaises(ValueError):
            self.verify([])

    def test_certificate_always_required(self):
        for items in ([], [self.item]):
            for cert in ('', '0'*64):
                with self.assertRaises(ValueError):
                    self.verify(items, cert)

    def test_wrong_archive(self):
        for items in ([dict(self.item, id=12)], [dict(self.item, name='other')],
                      [self.item, self.item], [dict(self.item, expired=None)]):
            with self.assertRaises(ValueError):
                self.verify(items)

    def test_incomplete_history(self):
        for record, key, invalid in [(self.run, 'head_sha', '0'*40), (self.run, 'event', 'pull_request'),
                                     (self.job, 'conclusion', 'failure'), (self.job, 'run_attempt', 2),
                                     (self.job, 'steps', []), (self.job, 'run_id', 0)]:
            original=record[key]
            record[key]=invalid
            with self.assertRaises(ValueError):
                self.verify([])
            record[key]=original
        with self.assertRaises(ValueError):
            proof.verify(self.run, self.job, dict(total_count=1, artifacts=[]), proof.CERT_SHA256, self.now)


if __name__ == '__main__':
    main()
