# Lab 3 notes

## Part A

### implementation choices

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

### Steps 5–8: full profile, JMS, and virtual executor

- Step 5: Dockerfile starts WildFly with `-c standalone-full.xml`. The first full-profile image boot exposed a mismatch: `configure-datasource.cli` had installed `LibraryDS` into `standalone.xml`, so deployment reported missing `java:jboss/datasources/LibraryDS` and `/api/books` returned 404. Changed the CLI embedded-server target to `standalone-full.xml`, rebuilt, and redeployed. Final image uses WildFly 42.0.0; `docker compose build --no-cache library-jakarta` completed, then `docker compose up -d --build library-jakarta` started the service. Verified `Server configuration file in use: standalone-full.xml`, `AMQ221001: Apache Artemis Message Broker version 2.57.0`, `Bound data source [java:jboss/datasources/LibraryDS]`, and `Deployed "ROOT.war"`; `/api/books` returned HTTP 200.
- Step 6: WildFly bound `java:/jms/queue/LibraryLoanEvents` and logged `Started message driven bean 'LoanEventListener' with 'activemq-ra' resource adapter`.
- Step 7(a): on WildFly 42.0.0, successful POST returned HTTP 201. Run log: `11:03:14,311 INFO [edu.campus.library.messaging.LoanEventListener] ... LoanEventListener received: loanCreated id=257 bookId=80 memberId=283`.
- Step 8 initial attempt on WildFly 41.0.1: despite `@ManagedExecutorDefinition(virtual = true)`, the managed executor logged `isVirtual() = false`. WildFly 41's Concurrency provider created a platform thread. Updated the image to WildFly 42.0.0, whose release adds virtual-thread support for Jakarta Concurrency resources.
- Runtime/version disclosure: excerpt (c), `isVirtual() = true`, was captured from `docker compose logs` for the WildFly 42.0.0 container, not IntelliJ's Run window. The local IntelliJ installation remains WildFly 41.0.0 under `Downloads\wildfly-41.0.0.Final`; I have not verified an `isVirtual() = true` line in that IDE Run window. WildFly 41's managed executor produced a platform thread in the container test, so the Docker result must not be presented as an IDE Run-window result. The Docker image tag was intentionally advanced to 42.0.0 for the virtual-thread proof.
- Step 7(b) test: on WildFly 42.0.0 with `library.test-fault-mode=runtime-after-event`, `runtimeFailureAfterEventRollsBack` passed (1 test, 0 failures/errors). It confirmed HTTP 500 and that the book remained available; the Run log showed `guarded rollback after event demo` and no `LoanEventListener received` line for the rolled-back loan.
- Step 8 verified on WildFly 42.0.0: Run log showed `11:03:14,845 INFO [edu.campus.library.service.VirtualEmailService] ... Simulated e-mail sent for loanCreated id=257 bookId=80 memberId=283; isVirtual() = true`.
- Verification on the final image: full contract suite reported 15 tests, 0 failures, 0 errors, 3 guarded fault-mode tests skipped; the exact ten-way concurrency test passed 10 consecutive runs (all 1 test, 0 failures/errors/skips; elapsed seconds: 1.319, 1.463, 1.255, 1.325, 1.443, 1.338, 1.176, 1.078, 1.097, 1.192).
- Solo checkpoint B and learn-by-breaking observations remain incomplete.

## Part C: security

- The Basic authentication mechanism and in-memory identity store are AI-assisted. `librarian` has role `STAFF`; `student` has role `MEMBER`. The store reads `librarian.pass` / `student.pass` system properties, with `LIBRARIAN_PASS` / `STUDENT_PASS` environment variables as the Compose alternative. No actual passwords are stored in tracked files; `local-secrets.properties` is ignored and `local-secrets.properties.example` contains placeholders.
- The `student` login's canonical principal is `student@campus.edu`, matching the member email used for the ownership check. On loan return, `STAFF` may return any loan; other callers must match the loan member's email.
- `WEB-INF/web.xml` leaves GET public, restricts book POST/PUT/DELETE to `STAFF`, and allows `MEMBER` or `STAFF` to POST `/api/loans`.
- The first authenticated request failed with HTTP 500 and `ELY01177: Authorization failed`. WildFly's default integrated JASPIC/Elytron authentication conflicted with the app's Jakarta Security identity store. Set `integrated-jaspi=false` for the Undertow `other` application security domain in `wildfly/configure-datasource.cli`; after rebuilding, authenticated librarian POST returned 201, anonymous POST returned 401, and anonymous GET returned 200.
- Security and contract tests on WildFly 42: `mvn -f jakarta\library\pom.xml -Dlibrarian.pass=<local> -Dstudent.pass=<local> test` reported 21 tests, 0 failures, 0 errors, 3 guarded fault-mode tests skipped. This includes the four requested security cases, an anonymous GET check, and student own-loan / other-member return checks.
- Re-ran `ContractTest#runtimeFailureAfterEventRollsBack` against a temporary WildFly 42 container with the guarded runtime fault enabled: 1 test passed. The log showed `IllegalStateException: guarded rollback after event demo`; no `LoanEventListener` receipt appeared in the captured test-window logs. The normal Compose service was restored afterward and anonymous GET returned 200.
- `jakarta/requests.http` now has secret-free anonymous, student, and librarian book-write examples, plus a student borrow example. Configure Basic auth in the IntelliJ HTTP Client for the student and librarian requests.
- Solo checkpoint C remains for independent completion.

---

## Opening answers (reference answers; replace with your own predictions if you wrote them before starting)

**1. Which layer should know about SQL? Which should not?**
The persistence layer (entities and repositories) knows about SQL. The API (resources) and business (service) layers should not.

**2. How can you prove, with a test, that a rollback really happened?**
Force a failure after the book was marked unavailable and before the loan is saved, then read the book again. If it is still available and no loan row exists, the change was rolled back.

**3. Ten requests ask for the last copy at the same moment. How many loans should exist afterwards, and what should the other nine receive?**
Exactly one loan: one request gets 201 and the other nine get 409.

## Deliverable answers

*(Drafted from the evidence above; check each against your own run and rewrite in your own words.)*

**1. Which Jakarta Data features did you use? Did you fall back? Why?**
I did not use Jakarta Data repositories. I fell back to Jakarta Persistence with `EntityManager` repositories, because my WildFly had no verified Jakarta Data provider and initially only the default H2 datasource. I used `@Entity` classes, `@Version` on `Book`, a JTA datasource (`java:jboss/datasources/LibraryDS`, set up by a WildFly CLI script) and `persistence.xml`.

**2. What did the checked-exception experiment show?**
By default a checked exception does not roll back the transaction: the request returned 500, but `available=false` was committed. With `@Transactional(rollbackOn = IOException.class)`, the same failure rolled back and the book stayed available.

**3. What did you have to change to get JMS working (profile, config)?**
JMS belongs to the Platform profile, so I switched the server configuration to `standalone-full.xml` (Dockerfile `CMD` with `-c standalone-full.xml`). The datasource CLI script also had to target `standalone-full.xml`, otherwise `LibraryDS` was missing and `/api/books` returned 404. I then added the producer and the message-driven bean on the `LibraryLoanEvents` queue. For the virtual-thread proof I moved the Docker image to WildFly 42.0.0, because 41 created a platform thread.

**4. Compare with your opening answers: what happened with the 10 parallel requests, and why did only one succeed?**
*(Write which prediction you made and whether it was right.)* The result was exactly one 201 and nine 409, as expected. Every request read the same `version` of the book, and only the first `UPDATE ... WHERE version = n` matched a row and increased the version; the others updated zero rows (`Unexpected row count`), which raised `OptimisticLockException`, rolled the transaction back and became 409. My first full-load run gave nine 500s because WildFly wrapped the exception in a JTA `RollbackException`, so I added a mapper that unwraps it. The final test passed ten consecutive runs.

**5. The three log excerpts from Checkpoint B**
- **(a) Message on success:** `11:03:14,311 INFO [edu.campus.library.messaging.LoanEventListener] ... LoanEventListener received: loanCreated id=257 bookId=80 memberId=283` — the message appears after a successful loan because it is delivered only when the transaction commits.
- **(b) None on rollback:** with `library.test-fault-mode=runtime-after-event`, the log showed `guarded rollback after event demo` and no `LoanEventListener received` line — the transaction never committed, so no message was delivered.
- **(c) Virtual thread:** `11:03:14,845 INFO [edu.campus.library.service.VirtualEmailService] ... Simulated e-mail sent for loanCreated id=257 bookId=80 memberId=283; isVirtual() = true` — the simulated e-mail ran on a virtual thread off the request thread (captured from the WildFly 42.0.0 Docker logs, not the IDE Run window).

## Learn by breaking (to complete)

- Remove `@Version` from `Book` → *(observe: two 201s; name the guarantee that died)*
- Call `giveBack` from inside `borrow` → *(observe: transaction setting bypassed, no proxy)*
- Wrap `borrow` in `try/catch` and only log → *(observe: half-done state committed)*