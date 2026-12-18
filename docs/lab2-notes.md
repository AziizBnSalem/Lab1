# Lab 2 notes

## Opening answers
1. Scopes: REST resources and services are `@ApplicationScoped` because the API is shared safely by requests, while the repository implementations are also application scoped so the in-memory data is shared.
2. Concurrency / ConcurrentHashMap: `@ApplicationScoped` data is shared across concurrent requests. `ConcurrentHashMap` provides thread-safe key/value operations and the shared store does not lose updates through an unsafe plain `HashMap`; the current Lab 2 implementation still needs transactional locking for the full read-check-write business race.
3. Same behavior in Lab 4: The .NET API should preserve the HTTP paths, status codes, JSON field names, validation behavior, and problem+json error bodies even though the runtime and dependency-injection mechanism differ.

## Learn by breaking
### 1. Second BookRepository implementation
Error:
```text
WELD-001409: Ambiguous dependencies for type BookRepository with qualifiers @Default
at injection point [BackedAnnotatedParameter] Parameter 1 of [BackedAnnotatedConstructor] @Inject public edu.campus.library.service.BookService(BookRepository)
Possible dependencies:
- Managed Bean [class edu.campus.library.repository.InMemoryBookRepository] with qualifiers [@Any @Default]
- Managed Bean [class edu.campus.library.repository.SecondBookRepository] with qualifiers [@Any @Default]
The same ambiguity was reported at the @Inject constructor in LoanService(BookRepository, MemberRepository, LoanRepository, Clock).
```
Lesson: CDI resolves an injection by bean type and qualifiers while the server starts, before it handles a request. Both repository beans have type `BookRepository` and the default qualifier, so CDI cannot choose. It reported the ambiguity at the injection points in `BookService` and `LoanService`; two beans alone would not create this ambiguity if no injection point requested `BookRepository`. The 404 happened because deployment failed, not because the endpoint was missing. A qualifier, `@Alternative`, or removing one implementation would resolve the ambiguity.
### 2. No scope annotation on InMemoryBookRepository
Error:
```text
WELD-001408: Unsatisfied dependencies for type BookRepository with qualifiers @Default
at injection point [BackedAnnotatedParameter] Parameter 1 of [BackedAnnotatedConstructor] @Inject public edu.campus.library.service.BookService(BookRepository)
The same unsatisfied dependency was reported at the @Inject constructor in LoanService(BookRepository, MemberRepository, LoanRepository, Clock).
```
What happened with 2 POSTs and a GET: WildFly failed to deploy; both POSTs and the GET returned `404 Not Found`. No repository operation ran, so these requests did not demonstrate data loss or persistence between requests.
Lesson: With the annotation removed, Weld found no injectable `BookRepository` bean and rejected the injection points in `BookService` and `LoanService` during startup. The 404s were a consequence of failed deployment, not an endpoint or repository response.
Technical clarification: In this WildFly annotated bean archive, a class without a bean-defining annotation is not discovered as a bean. CDI therefore had no `BookRepository` candidate and failed startup with `WELD-001408`; the requests never reached the repository, so this run could not test data survival.
### 3. Private @Inject constructor
Error:
```text
WELD-001436: Type edu.campus.library.service.BookService is not proxyable because it has a private constructor
[EnhancedAnnotatedConstructorImpl] @Inject private edu.campus.library.service.BookService(BookRepository) - class edu.campus.library.service.BookService
```
The deployment failed and `GET /api/books` returned 404. Lesson: CDI needs to create a proxy subclass for an application-scoped bean, so the private injected constructor prevents proxy construction. The protected no-argument constructor plus public injected constructor preserves both proxy creation and dependency injection.

## Debugging checkpoint
Before the business method ran, WildFly accepted the HTTP request, RESTEasy routed it to `LoanResource.borrow`, and the CDI proxy ran `LoggedInterceptor.log` before calling `LoanService.borrow`.

## Solo checkpoint A
```text
BookResource (@ApplicationScoped)
  -- @Inject field BookService service -->
BookService (@ApplicationScoped, @Logged)
  -- @Inject constructor parameter BookRepository -->
BookRepository (interface)
  <-- implemented by / resolved to --
InMemoryBookRepository (@ApplicationScoped)
```
This is the same dependency direction as the lab diagram: the resource injects the service, and the service injects the repository interface; CDI supplies the in-memory implementation. The protected no-argument constructor lets CDI create a proxy subclass for the `@ApplicationScoped` service. The public `@Inject` constructor is the constructor CDI uses to provide the repository dependency.

## Solo checkpoint B
`@NotBlank` is on the `NewBook.title` record component, and `@Valid` is on the `BookResource.create` request parameter; together, validation rejects the empty title and `ValidationMapper` turns the violation into a 400 `application/problem+json` response. The black-box test should pass on another conforming Jakarta runtime because it checks the HTTP contract, such as status codes and `Location`, rather than WildFly internals.

## Where the race is in borrow()
The race is between `find(bookId)` and the availability check and the later `save` of the same `Book`: two requests can both observe `available == true` before either write makes it false. In the in-memory Lab 2 implementation, concurrent writes can therefore double-borrow the last copy.

## What CDI saved me from writing
CDI removed the manual object-construction and lookup code: it creates the resources, services, repository implementations, clock, and interceptor instances and resolves constructor dependencies without `new` calls in the API or business layers. It also keeps shared application-scoped repositories and transparently wraps normal-scoped classes where proxy/interceptor behavior is required.

Application scope gives the repository one shared instance without custom singleton code, and `@Logged` lets the interceptor handle method logging without repeating logging statements in each service method. The `ClockProducer` supplies the clock through injection, so the services do not construct or look up a clock themselves.

## Reflection answers
1. **What I originally predicted is not recoverable from the existing notes.** Please write here before class: `Before the lab, I predicted...`. The only recorded reflection now is an AI draft, so it does not prove what you personally predicted.
2. `BookService` uses constructor injection to receive `BookRepository`. `LoanService` also uses constructor injection for repositories and `Clock`. This makes dependencies visible and lets CDI create and supply the objects. The protected no-argument constructors allow CDI to create proxy subclasses for `@ApplicationScoped` beans; the public `@Inject` constructors receive the dependencies.
3. Validation annotations describe request shape, for example title/author/isbn format. Rules that require reading application state, such as availability, active-loan limits, or return ownership, belong in service methods.
4. A request-scoped repository would keep data only for one request. With no CDI scope on `InMemoryBookRepository`, deployment failed instead; the POST and GET requests were 404s because no repository bean or application ran.
5. In `borrow`, two requests can both read `available=true` before either saves `available=false`. That is the race: the availability check and later update are not one atomic operation in the in-memory implementation.
6. Jakarta CDI and REST containers build and connect objects, route HTTP requests, and run interceptors. A normal Java `main` program would have to write that object construction and request dispatch code explicitly.

## HTTP 400 problem+json

The request-level HTTP 400 contract is produced by two related pieces:

1. `@Valid` is on `BookResource.create(@Valid NewBook request, ...)` in `jakarta/library/src/main/java/edu/campus/library/api/BookResource.java`. It tells Jakarta Bean Validation and the REST runtime to validate the request body.
2. `@Provider` is on `ValidationMapper` in `jakarta/library/src/main/java/edu/campus/library/api/error/ValidationMapper.java`. Its `ExceptionMapper<ConstraintViolationException>` method `toResponse(...)` converts validation violations into status 400 and media type `application/problem+json`.

`NewBook.title` has `@NotBlank` in `jakarta/library/src/main/java/edu/campus/library/domain/NewBook.java`. If its value is blank, validation raises `ConstraintViolationException`; RESTEasy calls `ValidationMapper.toResponse(...)`, and the response body contains `type`, `title`, `status`, and `errors`.

The REST contract is covered by `ContractTest.blankTitleIs400()` in `ContractTest.java`: it asserts HTTP 400. The test should pass on another Jakarta REST runtime because it tests the standardized HTTP/Bean-Validation behavior rather than a WildFly-specific response. Runtime-specific integration can differ around deployment, but the status and problem+json mapping are based on Jakarta REST and Jakarta Validation APIs.

```text
POST /api/books
  |
  v
@Valid NewBook --> validation fails
  |
  v
ConstraintViolationException
  |
  v
@Provider ValidationMapper
  |
  v
400 application/problem+json
```

## My attempt

### Solo checkpoint A — My answer

<!-- Write my answer here without looking at the reference section. -->

### Solo checkpoint B — My answer

<!-- Write my answer here without looking at the reference section. -->
