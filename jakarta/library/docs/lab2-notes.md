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
### 3. Private @Inject constructor
Error:
```text
WELD-001436: Type edu.campus.library.service.BookService is not proxyable because it has a private constructor
[EnhancedAnnotatedConstructorImpl] @Inject private edu.campus.library.service.BookService(BookRepository) - class edu.campus.library.service.BookService
```
The deployment failed and `GET /api/books` returned 404. Lesson: CDI needs to create a proxy subclass for an application-scoped bean, so the private injected constructor prevents proxy construction. The protected no-argument constructor plus public injected constructor preserves both proxy creation and dependency injection.

## Debugging checkpoint
Before the business method ran, WildFly accepted the HTTP request, RESTEasy routed it to `LoanResource.borrow`, and the CDI proxy ran `LoggedInterceptor.log` before calling `LoanService.borrow`.

## Solo checkpoint A — AI-assisted reference draft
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

## Solo checkpoint B — AI-assisted reference draft
`@NotBlank` is on the `NewBook.title` record component, and `@Valid` is on the `BookResource.create` request parameter; together, validation rejects the empty title and `ValidationMapper` turns the violation into a 400 `application/problem+json` response. The black-box test should pass on another conforming Jakarta runtime because it checks the HTTP contract, such as status codes and `Location`, rather than WildFly internals.

## Where the race is in borrow()
The race is between `find(bookId)` and the availability check and the later `save` of the same `Book`: two requests can both observe `available == true` before either write makes it false. In the in-memory Lab 2 implementation, concurrent writes can therefore double-borrow the last copy.

## What CDI saved me from writing
CDI removed the manual object-construction and lookup code: it creates the resources, services, repository implementations, clock, and interceptor instances and resolves constructor dependencies without `new` calls in the API or business layers. It also keeps shared application-scoped repositories and transparently wraps normal-scoped classes where proxy/interceptor behavior is required.

The container also standardizes the request lifecycle around annotations: JAX-RS dispatch, Bean Validation, interceptors, exception mapping, and transactional boundaries are activated automatically instead of being reimplemented inside each resource. This let the project stay focused on the REST contract and domain rules while the runtime provided wiring and framework call chains.

## Reflection answers
1. Constructor injection was used in the services because it makes repository and clock dependencies explicit and allows the container to supply a correct application-scoped dependency graph without mutable field injection. It also makes the wiring visible and easy to test.
2. Validation rules such as `@NotBlank`, `@Size`, `@Pattern`, and `@Email` are declared on the request records. Business rules such as one active loan per copy, three active loans per member, not-found behavior, and return authorization belong in service code.
3. `@ApplicationScoped` keeps one shared service/repository state within the application. If the in-memory repositories were `@RequestScoped`, each request could receive a separate store and changes would not remain visible to later requests, so POST and later GET would lose state.
4. The concurrency race occurs between the availability/member-limit checks and the corresponding writes. A plain application may let multiple threads pass the checks before either state change is persisted. CDI scope choice illustrates the shared-state pressure, while transactions/locking in Lab 3 address it correctly.
5. Before `LoanService.borrow` ran, JAX-RS/RESTEasy received the route and JSON, CDI/Bean Validation prepared the `@Valid` input and resource/service beans, and the CDI proxy/interceptor chain invoked the service method. A main-style program would require explicit request dispatch, deserialization, validation, dependency construction, and method invocation.
6. The `.NET` implementation should reproduce the same API behavior: identical routes, JSON contracts, status codes, validation messages, problem+json envelopes, and business rules. It may use ASP.NET Core middleware and dependency injection instead of Jakarta CDI, but external behavior must remain interchangeable.
