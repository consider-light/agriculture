# Validation notes

The local running version was verified on 2026-11-30:
- 24 white-box and transaction integration tests passed.
- 15 HTTP black-box tests passed, including a real container restart.
- 15 browser business tests passed.
- 13 scrolling checks passed on each of the main and saved test instances.
- Stock, signed movement totals and batch balances agree.
- Room and depot capacities were checked.
- Nine business data categories were unchanged after restarting the saved instance.

The expanded main demo had 63 rooms, 4 grain types, 1,096 batches, 1,771 movements, 1,047 outbound requests and 120 transfers.
After query optimization, three measurements for the same response were 415, 297 and 175 ms; a subsequent full-data query measured 107 ms.

Raw logs, databases, sessions and local delivery archives remain local.
This publication consolidates the verified implementation and makes the test tooling portable.
It does not claim unfinished publication-directory reruns as completed tests.
See tests/README.md and docker-compose.test.yml for reproduction on ports 18090/18082.

## 2026-12-01 dashboard update

The running version passed 130 layout/business checks before the final readability adjustment and 45 targeted readability checks afterwards. The latter measure Canvas tick-label spacing and visible text bounds for each dispatch plan. Source snapshots and editable business records are not uploaded. Current release verification summaries are under docs/validation/2026-12-01/.

Publication checkout verification: 129 layout/business checks and 45 readability checks passed against the running site; no JavaScript errors. 178 backend/frontend files are byte-identical to the deployed source. Historical comparison is explicitly skipped without a local pre-change baseline. Existing ERP write tests were not rerun during this publication.
