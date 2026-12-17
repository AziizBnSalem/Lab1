# Lab 1: "Hello API" twice

The same `GET /api/hello` endpoint built on two platforms:

| Stack | Folder | Port | Runs on |
|---|---|---|---|
| Jakarta EE (JAX-RS) | `jakarta/library` | 8080 | WildFly 41, JDK 21 |
| ASP.NET Core minimal API | `dotnet` | 8081 | .NET 10 (Kestrel) |

## Endpoint

```
GET /api/hello?name=Ada   ->  {"message":"Hello, Ada"}
GET /api/hello            ->  {"message":"Hello, world"}
```

## Project structure

```
LibraryLab1/
├── docker-compose.yml
├── global.json              # pins the .NET 10 SDK
├── REFLECTION.md
├── jakarta/
│   ├── requests.http
│   └── library/
└── dotnet/                  # Program.cs, Library.csproj, Hello.http, Dockerfile
```

`jakarta/library` is the Maven project for Labs 1-3, including its source, tests, and deliverables.

## Run with Docker Compose

Requires Docker Desktop.

```powershell
docker compose up --build
```

In a second terminal:

```powershell
curl.exe "http://localhost:8080/api/hello"
curl.exe "http://localhost:8081/api/hello"
```

Stop with `Ctrl+C`.

## Run from the IDEs

**Jakarta (IntelliJ IDEA Ultimate)**
1. Open `jakarta/library`.
2. Use the `WildFly-library` run configuration (deploys `library:war exploded`).
3. Open `jakarta/requests.http` and send the requests.

**.NET (Visual Studio)**
1. Open `dotnet/Library.csproj` (or the solution).
2. Select the `http` profile and press `Ctrl+F5`.
3. Open `dotnet/Hello.http` and send the request.

## Requirements

- JDK 21, WildFly 41.0.0.Final
- .NET 10 SDK
- Docker Desktop
- Git

## Commit style

Conventional commits, for example `feat(jakarta): hello endpoint`, `build(jakarta): add Dockerfile`, `feat(dotnet): add hello endpoint and compose`.
