# Lab 3 — Questions and Answers

## Opening questions

### 1. Which layer should know about SQL? Which should not?

The persistence layer (repositories and database access) should know about SQL. REST resources and business services should not access the database directly; they should use repository methods.

### 2. How can you prove that a rollback really happened?

Force an error after updating the book, then read the book again. If the book is still available and no loan was created, the transaction was rolled back.

### 3. Ten requests try to borrow the last copy at the same time. What should happen?

Only one loan should be created. One request returns **HTTP 201 Created**, and the other nine return **HTTP 409 Conflict**.

---

## Part A — Persistence

### 1. Which persistence approach was used?

The project uses Jakarta Persistence (JPA) with `EntityManager` repositories, rather than Jakarta Data repository interfaces. The WildFly setup did not have a verified Jakarta Data provider, so JPA was used.

### 2. What is `@Version` used for?

`@Version` enables optimistic locking. JPA checks whether a record has changed since it was read. If another transaction has updated it, the stale update is rejected.

### 3. Which datasource is used?

The persistence unit uses:

```xml
<jta-data-source>java:jboss/datasources/LibraryDS</jta-data-source>
```

### 4. Why use Hibernate `update` instead of `drop-and-create`?

`update` preserves existing database data while updating the schema. `drop-and-create` can delete existing tables and data when the persistence unit starts.

### 5. What is the purpose of datasource connection validation?

It prevents WildFly from reusing stale pooled connections after PostgreSQL restarts. The connection is checked before use, and an invalid connection can be replaced.

---

## Part B — Transactions, concurrency and messaging

### 1. What is the difference between runtime and checked exceptions in transactions?

Runtime exceptions normally cause a transaction to roll back. Checked exceptions do not cause rollback by default.

### 2. How can a checked exception trigger rollback?

Use:

```java
@Transactional(rollbackOn = IOException.class)
```

This tells Jakarta Transactions to roll back when the specified checked exception is thrown.

### 3. What happens if an exception is caught and not rethrown?

If the method finishes normally, the transaction manager may commit the transaction because the exception did not reach the transaction boundary.

### 4. Why did only one of the ten parallel loan requests succeed?

The `@Version` field enables optimistic locking. One transaction updates the book successfully. The other transactions detect that the book has changed and fail with a conflict. The final result is one **201** and nine **409** responses.

### 5. Why were the concurrency errors initially returned as HTTP 500?

WildFly wrapped the optimistic-locking exception in a JTA `RollbackException`. An exception mapper was needed to recognize the wrapped conflict and return **HTTP 409 Conflict**.

### 6. What is JMS used for in this project?

JMS sends a `loanCreated` event when a loan is created. The `LoanEventListener` message-driven bean receives the event from:

```text
java:/jms/queue/LibraryLoanEvents
```

### 7. Why use `standalone-full.xml`?

The full Jakarta EE Platform profile provides the messaging services required for JMS. The datasource configuration must target the same server configuration.

### 8. What happens to a JMS message if the loan transaction rolls back?

The message is not delivered because the message operation participates in the transaction. A rolled-back transaction does not publish the loan-created event.

### 9. What is a virtual thread?

A virtual thread is a lightweight thread managed by the Java runtime. It is useful for applications that handle many tasks involving waiting, such as simulated email or network operations.

### 10. What was observed with the virtual executor?

WildFly 41 created a platform thread in the tested setup. WildFly 42 produced `isVirtual() = true` in the Docker environment. This result came from the WildFly 42 container, not the IntelliJ WildFly 41 Run window.

---

## Part C — Security

### 1. What authentication mechanism is used?

The application uses HTTP Basic authentication with a Jakarta Security `IdentityStore`.

### 2. What are the user roles?

- `STAFF`: librarian.
- `MEMBER`: student.

### 3. What is the difference between HTTP 401 and HTTP 403?

- **401 Unauthorized:** credentials are missing or invalid.
- **403 Forbidden:** the user is authenticated but does not have permission to perform the operation.

### 4. Which operations are public or protected?

- `GET` requests for books are public.
- Creating, updating, and deleting books require the `STAFF` role.
- Creating a loan requires `MEMBER` or `STAFF`.

### 5. How is loan ownership checked?

A staff member can return any loan. A member can return only a loan associated with their own email address. This ownership rule is checked in the application code using the authenticated principal.

---

## Deliverable questions

### 1. Which Jakarta Data features were used? Was there a fallback?

No Jakarta Data repository interfaces were used. The project uses Jakarta Persistence with `EntityManager` repositories because a Jakarta Data provider was not verified in the WildFly setup.

### 2. What did the checked-exception experiment show?

A checked exception does not roll back a transaction by default. Adding `@Transactional(rollbackOn = IOException.class)` makes the transaction roll back when that exception is thrown.

### 3. What changes were needed to get JMS working?

The server was configured with `standalone-full.xml`, and the datasource configuration was applied to that same profile. The Artemis messaging broker and `LoanEventListener` then handled messages from the `LibraryLoanEvents` queue.

### 4. What happened with the ten parallel requests, and why?

One request returned **HTTP 201** and the other nine returned **HTTP 409**. Optimistic locking prevents multiple transactions from borrowing the same last copy.

### 5. What do the three log observations demonstrate?

- **Successful loan:** `LoanEventListener received: loanCreated ...` shows that the JMS event was delivered after a successful transaction.
- **Rolled-back loan:** no listener receipt appears, showing that the event was not delivered after rollback.
- **Virtual executor:** `isVirtual() = true` shows that the task ran on a virtual thread in the WildFly 42 Docker environment.
