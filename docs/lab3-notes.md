# Lab 3 notes

## Part A

### AI assistance and implementation choices

- The `Book`, `Member`, and `Loan` entities, JPA repositories, and persistence configuration were AI-assisted. Review and understand them before presenting or submitting this work.
- Persistence uses Jakarta Persistence `EntityManager` repositories, not Jakarta Data repository interfaces. The installed WildFly server initially exposed only its default H2 datasource, with no PostgreSQL datasource. Jakarta Data would replace the hand-written repository implementations with repository interfaces and provider-generated implementations/query handling; I used JPA's standard `EntityManager` path for this setup.
- `Book.version` is an optimistic-locking version. JPA increments it on updates and detects when another transaction changed the row since it was read; Part B can use that conflict to test concurrent updates.
- The datasource is selected by `<jta-data-source>java:jboss/datasources/LibraryDS</jta-data-source>` in `src/main/resources/META-INF/persistence.xml`.
- The WildFly datasource uses `validate-on-match=true` and `check-valid-connection-sql="SELECT 1"`. Restarting PostgreSQL closes existing connections, but WildFly may still hold those connections in its pool; the first GET reused a closed connection. Validation rejects it at checkout so a fresh connection is opened instead.
- Schema generation uses Hibernate `update` to preserve rows across redeploys. In my own words: `drop-and-create` would erase the existing tables and their data whenever the persistence unit starts, so using it in production could destroy live library records.

### Checkpoint A evidence

- (a) `mvn -f jakarta\library\pom.xml test`: 11 tests, 0 failures, 0 errors.
- (b) Two POSTs returned 201; PostgreSQL showed `book` rows `(11, "Checkpoint A 1")` and `(12, "Checkpoint A 2")` (and the contract-test rows).
- (c) Ran `docker compose restart postgres`, waited for `healthy`, then `GET /api/books` returned 11 rows including IDs 11 and 12 after configuring connection validation and reloading WildFly.

Solo checkpoint A is intentionally not answered here; complete it independently from memory.

## Part B (steps 1–4)

- Step 1: `borrow` and `giveBack` use `jakarta.transaction.Transactional`; `borrow` now declares `rollbackOn = IOException.class` for the checked-exception demonstration.
- Step 2: added a `library.test-fault-mode=runtime` failpoint after marking the book unavailable. The rollback demos ran in temporary WildFly processes with `JAVA_OPTS=-Dlibrary.test-fault-mode=runtime|checked`; with the property unset, normal borrowing is unchanged. `runtimeFailureDuringBorrowRollsBack`: `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0`; HTTP 500 and a subsequent GET confirmed `available=true`.
- Step 3: before the fix, `checkedFailureDuringBorrowCommitsByDefault` returned 500 but committed `available=false`. After adding `@Transactional(rollbackOn = IOException.class)`, `checkedFailureDuringBorrowRollsBackWhenConfigured` returned 500 and GET confirmed `available=true`. Both targeted tests reported `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0`.
- Step 4: added the unmodified ten-member/one-book parallel test. The first quick run passed, but a full-load run produced 1 HTTP 201 and nine HTTP 500s. WildFly logged `RollbackException: ARJUNA016053: Could not commit transaction`, caused by `OptimisticLockException: Unexpected row count (expected row count 1 but was 0)`. `OptimisticLockMapper` handles direct/wrapped runtime causes; `RollbackExceptionMapper` unwraps JTA commit failures to HTTP 409. Retest: 1 winner, 9 conflicts. Then ran the exact test ten consecutive times: every run reported `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0` (elapsed seconds: 2.242, 1.488, 1.280, 1.374, 1.211, 1.053, 1.113, 2.545, 1.300, 1.224). The full contract suite then passed: 14 tests, 0 failures, 0 errors, 2 fault-mode tests skipped.

### Part B log excerpts

- Runtime rollback: `10:21:22 INFO ... calling LoanService.borrow`; `10:21:22 SEVERE ... IllegalStateException: guarded runtime rollback demo`; GET confirmed `available=true`.
- Checked exception before `rollbackOn`: `10:17:15 ERROR ... java.io.IOException: guarded checked-exception demo`; GET confirmed the change committed (`available=false`).
- Checked exception after `rollbackOn`: `10:18:29 ERROR ... java.io.IOException: guarded checked-exception demo`; GET confirmed rollback (`available=true`).
- Concurrency failure before the mapper: `10:19:13 ERROR ... RollbackException: ARJUNA016053: Could not commit transaction. Caused by: jakarta.persistence.OptimisticLockException: Unexpected row count (expected row count 1 but was 0)`.
- Concurrency after the mapper: `10:20:41 WARN ... ARJUNA012125 ... OptimisticLockException: Unexpected row count (expected row count 1 but was 0)`; all losing requests returned 409.

Steps 5–8 remain to be done.
