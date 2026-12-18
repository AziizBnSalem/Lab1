# Campus Library Labs

A progressive, multi-stack project for learning REST APIs and application-server concepts. The Jakarta EE application grows from a small greeting endpoint into a PostgreSQL-backed library API; the ASP.NET Core project currently contains the matching greeting endpoint and is the starting point for the later .NET parity lab.

## What the project covers

| Lab | Focus | Status |
|---|---|---|
| 1 | Build and run the same `GET /api/hello` endpoint on two platforms | Jakarta REST on WildFly and ASP.NET Core minimal API |
| 2 | Jakarta REST, CDI, validation, in-memory repositories, and service-layer rules | Earlier learning stage; the current Java source has advanced to JPA persistence |
| 3 | JPA persistence, PostgreSQL, JTA transactions, optimistic locking, JMS events, and asynchronous email work | Full Jakarta library API, built and run on WildFly 42 |
| 4 | Preserve the library HTTP contract on .NET | Planned; the current .NET project still exposes only `/api/hello` |

The Java API uses `application/problem+json` error responses. Book validation failures return 400, missing resources return 404, and loan conflicts—including concurrent attempts to borrow the same book—return 409. `Book` uses JPA `@Version` for optimistic locking. In Lab 3, a successful borrow publishes a transactional JMS event; the message-driven listener logs it and submits simulated email work to a virtual-thread managed executor.

## Applications and endpoints

Both applications expose:

```text
GET /api/hello?name=Ada  -> {"message":"Hello, Ada"}
GET /api/hello           -> {"message":"Hello, world"}
```

The Jakarta library API additionally exposes:

| Method and path | Purpose |
|---|---|
| `GET /api/books` | List books |
| `POST /api/books` | Create a book |
| `GET /api/books/{id}` | Get a book |
| `PUT /api/books/{id}` | Update a book |
| `DELETE /api/books/{id}` | Delete a book |
| `GET /api/members` | List members |
| `POST /api/members` | Create a member |
| `POST /api/loans` | Borrow a book |
| `POST /api/loans/{id}/return` | Return a loan |

## Security

The Jakarta app uses HTTP Basic authentication with two local demo identities: `librarian` has the `STAFF` role, and `student` has the `MEMBER` role. Book writes require `STAFF`; borrowing requires either role; GET requests remain public. A member can return only their own loan, while staff can return any loan. The demo `student` identity maps to the member email `student@campus.edu`.

Passwords are never stored in tracked files. Before the first Compose run, copy `local-secrets.properties.example` to the ignored `local-secrets.properties` and replace both placeholder values with private passwords:

```powershell
Copy-Item local-secrets.properties.example local-secrets.properties
```

For IntelliJ, set `-Dlibrarian.pass=<local-value> -Dstudent.pass=<local-value>` in the WildFly and JUnit run configurations. In the HTTP Client, use its Basic authorization generator with the corresponding local password; do not put credentials in `requests.http`.

## Run the full stack

Requirements: Docker Desktop with Compose. The compose stack includes PostgreSQL 17, the Jakarta application on port 8080, and the .NET application on port 8081.

Create `local-secrets.properties` as described above before starting the Jakarta container.

```powershell
docker compose up --build
```

Try the endpoints:

```powershell
curl.exe "http://localhost:8080/api/hello?name=Ada"
curl.exe "http://localhost:8081/api/hello?name=Ada"
curl.exe "http://localhost:8080/api/books"
```

Stop the stack with `Ctrl+C`. `docker compose restart postgres` restarts the existing database container without removing its data; avoid `docker compose down` when you need to preserve the local database.

The Jakarta image uses WildFly 42.0.0 with `standalone-full.xml`. This version is intentional: WildFly 41's managed executor ran platform threads for `virtual = true`, while WildFly 42 supports virtual threads in Jakarta Concurrency resources. The local IntelliJ installation remains WildFly 41; use WildFly 42 for the virtual-thread demo, or clearly distinguish IDE output from the Docker evidence. The checked-in notes record which environment produced each excerpt.

## Run locally

**Jakarta EE:** use JDK 21 and WildFly 42.0.0 with the `standalone-full.xml` configuration. Open `jakarta/library` in IntelliJ IDEA Ultimate and deploy the WAR. PostgreSQL must be reachable at `localhost:5432` with the `library` database and development credentials configured in `docker-compose.yml`. Set `-Dlibrarian.pass` and `-Dstudent.pass` from the ignored local secrets file in the WildFly run configuration.

**.NET:** install the .NET 10 SDK and run:

```powershell
dotnet run --project dotnet/Library.csproj --launch-profile http
```

The HTTP profile listens on `http://localhost:8081`.

## Test

Start the Jakarta service first (for example with Docker Compose), then run the contract tests from the repository root with the same local passwords:

```powershell
$secrets = Get-Content local-secrets.properties | ConvertFrom-StringData
mvn -f jakarta/library/pom.xml "-Dlibrarian.pass=$($secrets.LIBRARIAN_PASS)" "-Dstudent.pass=$($secrets.STUDENT_PASS)" test
```

The tests target `http://localhost:8080` by default. Override the base URL with `-Dapi.base=http://host:port` when needed.

## Repository layout

```text
docs/
  api-contract.pdf
  lab2-notes.md
  lab2-maven-test.txt
  lab3-notes.md
local-secrets.properties.example
jakarta/
  requests.http
  library/                 # Maven WAR, Jakarta sources, tests, and Dockerfile
dotnet/                    # ASP.NET Core minimal API
docker-compose.yml
global.json                # .NET 10 SDK selection
```

## Lab documentation

| Lab or reference | Document |
|---|---|
| Lab 1 | This README |
| Lab 2 | [Lab notes](docs/lab2-notes.md) · [Maven test output](docs/lab2-maven-test.txt) |
| Lab 3 | [Persistence, transaction, messaging, and runtime evidence](docs/lab3-notes.md) |
| API contract | [API contract PDF](docs/api-contract.pdf) |
