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
