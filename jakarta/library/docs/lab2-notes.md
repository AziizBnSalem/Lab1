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
Possible dependencies:
- Managed Bean [class edu.campus.library.repository.InMemoryBookRepository] with qualifiers [@Any @Default]
- Managed Bean [class edu.campus.library.repository.SecondBookRepository] with qualifiers [@Any @Default]
```
Lesson: CDI cannot choose between two unqualified beans that implement the same interface. The ambiguity is found while validating constructor injection in `BookService` and `LoanService`.
### 2. No scope annotation on InMemoryBookRepository
What happened with 2 POSTs and a GET: WildFly failed to deploy. The two POSTs and GET therefore returned 404 because the application was not deployed.
Lesson: Removing the scope does not make it an injectable normal-scoped CDI bean. Weld reports `WELD-001408: Unsatisfied dependencies for type BookRepository` at the `BookService` and `LoanService` injection points.
### 3. Private @Inject constructor
Error:
```text
WELD-001436: Type edu.campus.library.service.BookService is not proxyable because it has a private constructor
@Inject private edu.campus.library.service.BookService(BookRepository)
```
Lesson: CDI needs to create a proxy subclass for an application-scoped bean, so the injected constructor must not prevent normal proxy construction. The protected no-argument constructor plus public injected constructor preserves both proxy creation and dependency injection.

## Debugging checkpoint
What ran before my code: RESTEasy/JAX-RS received and deserialized the HTTP request, the CDI/REST resource dispatch invoked the request, Bean Validation ran on `@Valid` input, and the CDI proxy/interceptor entered `@Logged` before the first line of `LoanService.borrow` executed.

## Solo checkpoint A
The CDI wiring is `BookService -> BookRepository -> InMemoryBookRepository`. The container sees the `@ApplicationScoped` service and repository, selects the repository implementation for the constructor injection point, and supplies it through `@Inject`. The protected no-argument constructor lets CDI create the service proxy; the public `@Inject` constructor supplies the real dependencies.

## Solo checkpoint B
An empty title becomes 400 because `NewBook.title` carries `@NotBlank` and `ValidationMapper` converts `ConstraintViolationException` into `application/problem+json`. The black-box test passes for any conforming Jakarta runtime because it checks HTTP status and Location headers rather than implementation details or WildFly internals.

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
