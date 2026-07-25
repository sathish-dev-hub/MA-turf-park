# Spring & Spring Boot — 100 Interview Questions & Answers

A focused interview-preparation guide for a Spring Boot 3.3.4 / Java 21 stack (web, data-jpa, validation, security, actuator) with stateless JWT authentication via jjwt 0.12.6.

### 1. What is the Spring Framework and what problem does it solve?

Spring is a modular application framework whose core is an Inversion of Control (IoC) container that manages object creation, wiring, and lifecycle. It removes the need to manually instantiate and glue dependencies together, which reduces coupling and boilerplate. On top of the core it layers modules like Spring MVC, Spring Data, Spring Security, and transaction management. This lets you build loosely coupled, testable, enterprise-grade applications while the framework handles cross-cutting infrastructure.

### 2. What is Inversion of Control (IoC)?

IoC is a design principle where the control over object creation and dependency wiring is inverted from your code to a container. Instead of an object constructing its own collaborators, the container creates them and supplies them. This decouples classes from the concrete construction details of their dependencies, making the system more flexible and testable. In Spring, the `ApplicationContext` is the concrete implementation of this IoC container.

### 3. What is Dependency Injection (DI) and how does it relate to IoC?

Dependency Injection is the primary technique Spring uses to implement IoC: the container "injects" a bean's collaborators rather than the bean looking them up itself. DI can happen via constructor, setter, or field injection. It makes dependencies explicit, supports easy substitution (e.g. mocks in tests), and centralizes configuration. IoC is the broad principle; DI is the concrete mechanism that realizes it.

### 4. What are the types of Dependency Injection in Spring?

Spring supports constructor injection, setter injection, and field injection. Constructor injection passes dependencies through the constructor and is preferred for mandatory dependencies. Setter injection uses setter methods and suits optional or reconfigurable dependencies. Field injection uses `@Autowired` directly on a field and is discouraged because it hides dependencies and complicates testing.

### 5. Why is constructor injection preferred over field injection?

Constructor injection makes dependencies explicit and allows fields to be declared `final`, guaranteeing immutability and a fully initialized object. It enables straightforward unit testing because you can instantiate the class with plain `new` and pass mocks—no reflection or container needed. It also surfaces excessive dependencies (a large constructor is a design smell). Field injection, by contrast, hides dependencies, prevents `final`, and forces reflection-based test setup.

```java
@Service
public class OrderService {
    private final OrderRepository repository;
    public OrderService(OrderRepository repository) { // injected by Spring
        this.repository = repository;
    }
}
```

### 6. How does Lombok's `@RequiredArgsConstructor` help with constructor injection?

`@RequiredArgsConstructor` generates a constructor for all `final` fields (and `@NonNull` fields) at compile time, so you get constructor injection without writing the boilerplate constructor. Since Spring 4.3, a class with a single constructor doesn't even need `@Autowired`, so the generated constructor is used automatically. This keeps classes concise while preserving the benefits of immutable, `final` dependencies.

```java
@Service
@RequiredArgsConstructor
public class OrderService {
    private final OrderRepository repository;
    private final PaymentClient paymentClient;
}
```

### 7. What is a Spring bean?

A bean is an object that is instantiated, assembled, and managed by the Spring IoC container. Beans are defined either through stereotype annotations (`@Component`, `@Service`, etc.), `@Bean` methods in `@Configuration` classes, or XML. The container controls their lifecycle and scope. Essentially, any object you want Spring to wire and manage is a bean.

### 8. What is the `ApplicationContext` and how does it differ from `BeanFactory`?

Both are IoC containers, but `BeanFactory` is the basic container providing lazy bean instantiation, while `ApplicationContext` is a superset built for enterprise use. `ApplicationContext` adds event publication, internationalization, easy AOP integration, environment/profile support, and eager singleton instantiation by default. In practice almost all Spring applications use `ApplicationContext`. `BeanFactory` is rarely used directly today.

### 9. What are the different bean scopes in Spring?

The core scopes are `singleton` (one shared instance per container, the default), `prototype` (a new instance per request for the bean), and the web scopes `request`, `session`, and `application`, plus `websocket`. Singleton beans are created once and cached; prototype beans are created on each injection or `getBean` call. Web scopes tie the bean lifecycle to an HTTP request, session, or servlet context. Scope determines how many instances exist and how long they live.

### 10. Explain the difference between singleton and prototype scope.

A singleton bean is created once per container and the same instance is shared everywhere it's injected; Spring manages its full lifecycle including destruction. A prototype bean is created anew each time it's requested, and Spring does not manage its destruction—you're responsible for cleanup. Singleton suits stateless services; prototype suits stateful, short-lived objects. Injecting a prototype into a singleton requires care (e.g. `ObjectProvider` or method injection) to avoid the prototype being created only once.

| Aspect | Singleton | Prototype |
|--------|-----------|-----------|
| Instances | One per container | New per request |
| Default | Yes | No |
| Lifecycle destroy callback | Managed by Spring | Not managed |
| Typical use | Stateless services | Stateful objects |

### 11. What is the lifecycle of a Spring bean?

The container instantiates the bean, performs dependency injection, then runs aware-interface callbacks and `BeanPostProcessor` "before init" hooks. Next it invokes initialization callbacks (`@PostConstruct`, `InitializingBean.afterPropertiesSet`, or a custom init method), followed by "after init" post-processors. The bean is then ready for use. On container shutdown, destruction callbacks (`@PreDestroy`, `DisposableBean.destroy`, or a custom destroy method) run for singleton beans.

### 12. How do you hook into bean initialization and destruction?

You can use the JSR-250 annotations `@PostConstruct` and `@PreDestroy` on methods, implement `InitializingBean`/`DisposableBean`, or specify `initMethod`/`destroyMethod` attributes on the `@Bean` annotation. Annotation-based callbacks are the most common and least intrusive. `@PostConstruct` runs after dependencies are injected; `@PreDestroy` runs before the bean is removed.

```java
@Component
public class CacheWarmer {
    @PostConstruct void warm() { /* preload caches */ }
    @PreDestroy void flush() { /* release resources */ }
}
```

### 13. What is the difference between `@Component`, `@Service`, and `@Repository`?

All three are stereotype annotations that mark a class as a Spring-managed bean detected by component scanning; functionally they behave similarly. `@Component` is the generic stereotype. `@Service` marks business/service-layer classes and expresses intent. `@Repository` marks the persistence layer and additionally enables automatic translation of persistence exceptions into Spring's `DataAccessException` hierarchy.

| Annotation | Layer | Extra behavior |
|-----------|-------|----------------|
| `@Component` | Generic | None special |
| `@Service` | Business/service | Semantic only |
| `@Repository` | Persistence | Exception translation |

### 14. What is `@Configuration` and how does it differ from `@Component`?

`@Configuration` marks a class as a source of bean definitions via `@Bean` methods. Unlike a plain `@Component`, a `@Configuration` class is enhanced by a CGLIB proxy so that inter-bean method calls return the singleton instance rather than a new object (this is "full" mode). `@Component` with `@Bean` methods runs in "lite" mode without this proxying, so calling one `@Bean` method from another creates a new instance. Use `@Configuration` when bean methods call each other.

### 15. What is `@Bean` and when do you use it instead of stereotype annotations?

`@Bean` is a method-level annotation inside a configuration class that tells Spring the method's return value should be registered as a bean. You use it when you can't annotate the class with a stereotype—for example third-party classes you don't own, or when bean creation needs custom logic. Stereotype annotations are for your own classes that you can annotate directly.

```java
@Configuration
public class AppConfig {
    @Bean
    RestClient restClient() {
        return RestClient.builder().baseUrl("https://api.example.com").build();
    }
}
```

### 16. What is component scanning and how does Spring Boot configure it?

Component scanning is the process by which Spring discovers classes annotated with stereotypes and registers them as beans. It's driven by `@ComponentScan`, which specifies base packages to scan. In Spring Boot, `@SpringBootApplication` implicitly enables scanning of the package containing the main class and all sub-packages. That's why placing your main class in a top-level package is a common convention.

### 17. What is `@Autowired` and how does Spring resolve it?

`@Autowired` tells Spring to inject a matching bean by type into a constructor, setter, or field. If multiple candidates match, Spring narrows by qualifier or bean name; if none or ambiguous matches exist, it throws unless the dependency is marked optional. On a single-constructor class since Spring 4.3, `@Autowired` is optional. By type resolution combined with `@Qualifier` or `@Primary` handles ambiguity.

### 18. How do you resolve ambiguity when multiple beans of the same type exist?

Use `@Primary` on the preferred bean to make it the default, or use `@Qualifier("beanName")` at the injection point to name a specific bean. You can also inject by a more specific type or use custom qualifier annotations. `@Primary` is a global default; `@Qualifier` is an explicit per-injection choice, and `@Qualifier` wins when both are present.

### 19. What does `@SpringBootApplication` do?

It's a convenience meta-annotation combining three annotations: `@SpringBootConfiguration` (a specialized `@Configuration`), `@EnableAutoConfiguration`, and `@ComponentScan`. This single annotation bootstraps the application by enabling auto-configuration, marking the class as a configuration source, and scanning its package for components. It's placed on the main class alongside `SpringApplication.run(...)`.

```java
@SpringBootApplication
public class Application {
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
```

### 20. What is auto-configuration in Spring Boot and how does it work?

Auto-configuration automatically configures beans based on the classpath, existing beans, and property settings. `@EnableAutoConfiguration` triggers loading of auto-configuration classes listed in `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`. Each configuration is guarded by `@Conditional` annotations (like `@ConditionalOnClass`, `@ConditionalOnMissingBean`) so it only applies when appropriate. This is why adding a starter often "just works" without manual configuration.

### 21. What are `@Conditional` annotations and give examples used in auto-configuration.

`@Conditional` annotations register a bean or configuration only when a condition is met, which is the backbone of Boot's auto-configuration. Common ones include `@ConditionalOnClass` (a class is on the classpath), `@ConditionalOnMissingBean` (no such bean already defined), `@ConditionalOnProperty` (a property has a given value), and `@ConditionalOnWebApplication`. They let Boot back off gracefully when you define your own beans. This "opinionated but overridable" behavior is central to Boot's philosophy.

### 22. What are Spring Boot starters?

Starters are curated dependency descriptors that pull in a coherent set of libraries for a purpose, so you don't have to hunt for compatible versions. For example `spring-boot-starter-web` brings in Spring MVC, Jackson, and an embedded Tomcat. `spring-boot-starter-data-jpa` brings Hibernate and Spring Data JPA. They pair with auto-configuration so the included libraries are configured sensibly by default.

### 23. What does `spring-boot-starter-web` include and enable?

It includes Spring MVC, the Jackson JSON library, validation glue, and an embedded servlet container (Tomcat by default). It enables building RESTful and MVC web applications with `@RestController`/`@Controller` and automatic JSON serialization. Auto-configuration wires up the `DispatcherServlet`, message converters, and an embedded server. This is the foundation for the REST API in a typical Boot service.

### 24. How does Spring Boot manage an embedded server, and how do you switch it?

Boot embeds a servlet container (Tomcat by default) so the app runs as a self-contained executable JAR via `SpringApplication.run`. Auto-configuration detects the container on the classpath and configures it. To switch, exclude Tomcat from the web starter and add `spring-boot-starter-jetty` or `spring-boot-starter-undertow`. Server settings like `server.port` are controlled through properties.

### 25. What is the difference between `application.properties` and `application.yml`?

Both configure the same externalized properties; they differ only in syntax. `.properties` uses flat `key=value` lines, while `.yml` uses hierarchical, indentation-based YAML that's more readable for nested structures and lists. YAML supports multiple documents separated by `---` (useful for profiles) but is whitespace-sensitive. You can use either, but not mix ambiguously for the same keys.

### 26. How does externalized configuration and property precedence work in Spring Boot?

Spring Boot loads configuration from many sources and applies a defined precedence so later sources override earlier ones. Command-line arguments and OS environment variables/`SPRING_APPLICATION_JSON` rank high, followed by profile-specific files, then `application.yml`/`application.properties`, then defaults. This lets you keep sensible defaults in files and override per environment without code changes. The `Environment` abstraction exposes all resolved properties.

### 27. What is `@Value` and when would you use it?

`@Value` injects a single property value or a SpEL expression into a field or parameter. It's handy for one-off simple values but doesn't offer type-safety, validation, or grouping. Use it for a small number of scalar values; prefer `@ConfigurationProperties` for related groups of settings.

```java
@Value("${app.jwt.expiration-minutes:60}")
private long expirationMinutes;
```

### 28. What is `@ConfigurationProperties` and why prefer it over many `@Value` fields?

`@ConfigurationProperties` binds a whole group of properties (by a common prefix) to a strongly-typed POJO, supporting nested objects, lists, relaxed binding, and validation. It's far cleaner than scattering many `@Value` annotations and centralizes related config. You enable it via `@EnableConfigurationProperties` or `@ConfigurationPropertiesScan`, and can add `@Validated` for constraint checking at startup.

```java
@ConfigurationProperties(prefix = "app.jwt")
@Validated
public record JwtProperties(@NotBlank String secret, long expirationMinutes) {}
```

### 29. What are Spring profiles and how do you use them?

Profiles let you group beans and configuration for specific environments (e.g. `dev`, `test`, `prod`) and activate them selectively. You mark beans with `@Profile("dev")` and put environment-specific properties in `application-dev.yml`. Activate with `spring.profiles.active=dev` via property, env var, or command line. This keeps environment differences declarative and avoids conditional code.

### 30. How do you provide profile-specific configuration files?

Create files named `application-{profile}.yml` or `.properties` (e.g. `application-prod.yml`). When a profile is active, Boot loads the base `application.yml` first and then overlays the profile-specific file, so profile values override base values. In YAML you can also use multi-document files separated by `---` with `spring.config.activate.on-profile`. The active profile is set through `spring.profiles.active`.

### 31. What is the DispatcherServlet and its role?

The `DispatcherServlet` is Spring MVC's front controller: a single servlet that receives all matching HTTP requests and dispatches them to the right handler. It coordinates the handler mapping, handler adapter, message converters, exception resolvers, and view resolution. Boot auto-configures and registers it for you. It's the central orchestration point of the request-processing pipeline.

### 32. Describe the request-processing flow through Spring MVC.

The request first passes through servlet filters, then reaches the `DispatcherServlet`. The dispatcher consults `HandlerMapping` to find the controller method, invokes it via a `HandlerAdapter`, and resolves arguments (e.g. `@RequestBody`) using argument resolvers and message converters. The controller returns a value that's converted to the response body (for REST) or resolved to a view. If an exception occurs, `HandlerExceptionResolver` handles it; finally the response travels back out through filters.

### 33. What is the difference between `@Controller` and `@RestController`?

`@Controller` is the classic MVC stereotype where methods typically return view names to be rendered; to return response bodies you add `@ResponseBody`. `@RestController` is a convenience annotation combining `@Controller` and `@ResponseBody`, so every method returns data serialized directly into the HTTP response body (usually JSON). Use `@RestController` for REST APIs and `@Controller` for server-side rendered views.

| Aspect | `@Controller` | `@RestController` |
|--------|--------------|-------------------|
| Return value default | View name | Response body |
| Needs `@ResponseBody` | Yes, per method | No (built in) |
| Typical use | MVC/HTML views | REST/JSON APIs |

### 34. What does `@RequestMapping` do and what are its shortcut annotations?

`@RequestMapping` maps HTTP requests to handler methods by path, HTTP method, headers, params, and content types. Spring provides method-specific shortcuts: `@GetMapping`, `@PostMapping`, `@PutMapping`, `@PatchMapping`, and `@DeleteMapping`, which are more concise and expressive. You can place `@RequestMapping` at class level to define a base path shared by all methods. The shortcuts are just `@RequestMapping` with the HTTP method preset.

### 35. What are `@PathVariable` and `@RequestParam` and how do they differ?

`@PathVariable` binds a value embedded in the URI path (e.g. `/users/{id}`), while `@RequestParam` binds a query-string or form parameter (e.g. `?status=active`). Path variables identify a specific resource, whereas request params typically filter, sort, or paginate. Both can be marked required or optional and support default values (request param) or type conversion.

| Aspect | `@PathVariable` | `@RequestParam` |
|--------|-----------------|-----------------|
| Source | URI path segment | Query/form parameter |
| Example | `/users/42` | `/users?status=active` |
| Typical use | Identify a resource | Filter/paginate/search |
| Default value support | No native default | Yes via `defaultValue` |

### 36. What is `@RequestBody` and how is deserialization handled?

`@RequestBody` binds the HTTP request body to a method parameter, using an `HttpMessageConverter` (Jackson for JSON) to deserialize it into a Java object. Combined with `@Valid` it triggers bean validation on the incoming payload. The content type of the request determines which converter is used. It's the standard way to accept JSON payloads in REST endpoints.

```java
@PostMapping("/users")
User create(@Valid @RequestBody CreateUserRequest request) { ... }
```

### 37. What is `@ResponseStatus` and how is it used?

`@ResponseStatus` sets the HTTP status code returned for a controller method or exception class. On a handler method it overrides the default 200; on an exception it maps that exception to a specific status (e.g. 404). It's a declarative alternative to building a `ResponseEntity` when you only need to control the status. For richer control over headers and body, prefer `ResponseEntity`.

```java
@ResponseStatus(HttpStatus.CREATED)
@PostMapping("/users")
User create(@RequestBody CreateUserRequest req) { ... }
```

### 38. When should you return `ResponseEntity` instead of a plain object?

Return `ResponseEntity` when you need explicit control over the status code, response headers, or conditional/empty bodies—for example returning 201 with a `Location` header, or 404 vs 200 based on lookup. Returning a plain object is simpler and fine when the default 200 and standard headers suffice. `ResponseEntity` gives full programmatic control at the cost of a bit more code.

### 39. What is Jakarta Bean Validation and how does `@Valid` work in Spring MVC?

Jakarta Bean Validation (JSR 380) defines constraint annotations like `@NotNull`, `@Size`, `@Email`, and `@Min` that you place on fields. Placing `@Valid` on a controller parameter tells Spring to validate the bound object before the handler executes; violations trigger a `MethodArgumentNotValidException`. The `spring-boot-starter-validation` brings in Hibernate Validator as the implementation. This keeps input validation declarative and centralized on the model.

### 40. What is the difference between `@Valid` and `@Validated`?

`@Valid` is the standard Jakarta annotation that triggers validation and supports nested/cascading validation on object graphs. `@Validated` is Spring's variant that additionally supports validation groups and enables method-level validation on beans when placed at class level. For controller request bodies, `@Valid` is typical; for group-based or service-layer method validation, use `@Validated`.

### 41. How do you perform cross-field or custom validation?

For custom single-field rules you create a constraint annotation plus a `ConstraintValidator` implementation. For cross-field rules you define a class-level constraint whose validator inspects multiple fields (e.g. password equals confirmPassword). You can also use validation groups to apply different rules in different contexts. This keeps complex rules reusable and declarative rather than scattered in controllers.

### 42. How do you handle exceptions globally in a Spring REST API?

Use a class annotated with `@RestControllerAdvice` containing `@ExceptionHandler` methods that map exception types to HTTP responses. This centralizes error handling across all controllers, keeping controllers clean and responses consistent. You can return `ResponseEntity` or a `ProblemDetail`, and set the status via `@ResponseStatus` or the response object. It's the standard pattern for uniform error contracts.

```java
@RestControllerAdvice
class ApiExceptionHandler {
    @ExceptionHandler(EntityNotFoundException.class)
    ProblemDetail handleNotFound(EntityNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }
}
```

### 43. What is the difference between `@ExceptionHandler` and `@RestControllerAdvice`?

`@ExceptionHandler` is a method-level annotation that handles specified exceptions; placed inside a single controller it handles only that controller's exceptions. `@RestControllerAdvice` is a class-level annotation that makes its `@ExceptionHandler` methods apply globally across all controllers, and it implies `@ResponseBody`. Use local handlers for controller-specific cases and advice for cross-cutting, application-wide handling.

### 44. What is `ProblemDetail` and how does it relate to RFC 7807?

`ProblemDetail` is Spring 6's built-in representation of RFC 7807 "Problem Details for HTTP APIs", a standardized JSON error format with fields like `type`, `title`, `status`, `detail`, and `instance`. It gives your API machine-readable, consistent error responses instead of ad-hoc shapes. Spring MVC can produce it automatically for many exceptions, and you can construct or extend it in exception handlers. It improves interoperability for API clients.

```json
{ "type": "about:blank", "title": "Not Found", "status": 404, "detail": "User 42 not found" }
```

### 45. What are some REST API best practices you follow?

Use nouns for resources and HTTP methods for actions (`GET`, `POST`, `PUT`, `PATCH`, `DELETE`), return appropriate status codes, and keep endpoints stateless. Version the API, validate inputs, and return consistent error bodies (e.g. `ProblemDetail`). Use pagination for large collections, `Location` headers on creation, and avoid leaking internal details in errors. Idempotency for `PUT`/`DELETE` and proper caching headers round out the essentials.

### 46. What is the difference between PUT and PATCH?

`PUT` replaces the entire resource with the provided representation and is idempotent—repeating the same request yields the same state. `PATCH` applies a partial modification, sending only the fields to change. Use `PUT` for full updates and `PATCH` for partial ones. Both should be designed to be safe to retry where possible.

### 47. What is the difference between a servlet Filter and a Spring interceptor?

A `Filter` is a Servlet API component that wraps the entire request/response before it reaches the `DispatcherServlet`, so it operates at the container level and works for all requests including static resources. A `HandlerInterceptor` is a Spring MVC construct that runs around handler execution and has access to the resolved handler and `ModelAndView`. Filters are lower-level and framework-agnostic; interceptors are MVC-aware and better for handler-specific concerns.

| Aspect | Filter | Interceptor |
|--------|--------|-------------|
| Layer | Servlet container | Spring MVC |
| Scope | All requests | Dispatcher-mapped handlers |
| Handler awareness | No | Yes (handler, ModelAndView) |
| Typical use | Logging, auth, compression | Pre/post handler logic, auth checks |

### 48. When would you choose a Filter over an interceptor?

Choose a filter when you need to act on every request regardless of whether it maps to a Spring handler, such as request logging, CORS, security, request/response wrapping, or content compression. Filters run before Spring MVC even sees the request, which is essential for security concerns like JWT authentication. Interceptors are better when you need MVC context like the matched handler or model. Spring Security itself is implemented as a chain of filters.

### 49. What is `OncePerRequestFilter` and why is it used for JWT auth?

`OncePerRequestFilter` is a Spring base class guaranteeing the filter's logic executes exactly once per request, even across forwards or async dispatches. This is ideal for JWT authentication because you want to parse the token and set the security context a single time. You extend it and implement `doFilterInternal` to read the `Authorization` header, validate the token, and populate the `SecurityContextHolder`.

```java
public class JwtAuthFilter extends OncePerRequestFilter {
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain) {
        // parse Bearer token, validate, set SecurityContextHolder
        chain.doFilter(req, res);
    }
}
```

### 50. What is Spring Security and what does it provide?

Spring Security is a framework for authentication and authorization in Spring applications. It provides a configurable filter chain, pluggable authentication mechanisms, method-level security, password encoding, CSRF/CORS handling, and protection against common attacks. It integrates deeply with Spring MVC and Boot's auto-configuration. It's the standard way to secure endpoints and enforce access rules.

### 51. What is the difference between authentication and authorization?

Authentication answers "who are you?"—verifying identity via credentials like a password or JWT. Authorization answers "what are you allowed to do?"—deciding whether an authenticated principal can access a resource based on roles or authorities. Authentication always precedes authorization. Conflating the two is a common security mistake.

| Aspect | Authentication | Authorization |
|--------|----------------|---------------|
| Question | Who are you? | What can you do? |
| Verifies | Identity/credentials | Permissions/roles |
| Order | First | After authentication |
| Spring artifact | `AuthenticationManager` | `AccessDecisionManager`/`@PreAuthorize` |

### 52. What is the `SecurityFilterChain` and how do you configure it in modern Spring Security?

`SecurityFilterChain` is a bean that defines the ordered chain of security filters applied to matching requests. In the component-based configuration (Spring Security 6), you define it via a `@Bean` method taking `HttpSecurity`, replacing the deprecated `WebSecurityConfigurerAdapter`. There you configure authorization rules, session management, CSRF, CORS, and custom filters. Returning this bean wires the whole security pipeline.

```java
@Bean
SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
    return http
        .csrf(csrf -> csrf.disable())
        .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/api/auth/**").permitAll()
            .anyRequest().authenticated())
        .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
        .build();
}
```

### 53. How does Spring Security's filter chain work?

Spring Security inserts a `FilterChainProxy` (registered as a single servlet filter) that delegates to an ordered list of security filters. Each filter has a specific responsibility—e.g. `SecurityContextPersistenceFilter`, `UsernamePasswordAuthenticationFilter`, `ExceptionTranslationFilter`, and `FilterSecurityInterceptor`/`AuthorizationFilter`. A request passes through the relevant filters in order until authenticated and authorized (or rejected). Custom filters like JWT auth are inserted at a defined position in this chain.

### 54. What is the `AuthenticationManager`?

The `AuthenticationManager` is the central interface that processes an `Authentication` request, returning a fully populated `Authentication` on success or throwing an `AuthenticationException` on failure. Its default implementation, `ProviderManager`, delegates to a list of `AuthenticationProvider`s. For example `DaoAuthenticationProvider` uses a `UserDetailsService` and `PasswordEncoder`. You typically obtain it as a bean to authenticate credentials during login.

### 55. What is `UserDetailsService` and `UserDetails`?

`UserDetailsService` is a single-method interface, `loadUserByUsername`, that retrieves user data from a store (DB, LDAP, etc.) and returns a `UserDetails`. `UserDetails` describes the user's username, hashed password, granted authorities, and account status flags. Spring Security uses these during authentication to verify credentials and build the principal. You implement `UserDetailsService` to bridge your user table into security.

```java
@Service
@RequiredArgsConstructor
public class DbUserDetailsService implements UserDetailsService {
    private final UserRepository users;
    public UserDetails loadUserByUsername(String username) {
        return users.findByUsername(username)
            .map(u -> User.withUsername(u.getUsername()).password(u.getPasswordHash())
                .authorities(u.getRoles().toArray(String[]::new)).build())
            .orElseThrow(() -> new UsernameNotFoundException(username));
    }
}
```

### 56. What is a `GrantedAuthority` and how do roles relate to it?

A `GrantedAuthority` represents a permission granted to a principal, typically a simple string like `ROLE_ADMIN` or `READ_PRIVILEGE`. A "role" is conventionally a `GrantedAuthority` prefixed with `ROLE_`; the `hasRole("ADMIN")` check automatically prepends this prefix. Authorities are the atomic units the authorization layer evaluates. Roles are just a naming convention on top of authorities.

### 57. What is the `SecurityContextHolder` and `SecurityContext`?

`SecurityContextHolder` holds the current `SecurityContext`, which stores the `Authentication` for the current request/thread (by default in a `ThreadLocal`). After authentication, you place the `Authentication` there so downstream code and authorization checks can access the current principal. In a stateless JWT flow, your filter populates it per request from the token. Clearing it after the request prevents leakage across threads.

### 58. How does stateless JWT authentication work end to end?

On login, the server validates credentials and issues a signed JWT containing claims like the subject and roles. The client sends this token in the `Authorization: Bearer <token>` header on each subsequent request. A `OncePerRequestFilter` extracts and validates the token, builds an `Authentication`, and stores it in the `SecurityContextHolder`—no server-side session. Authorization rules then apply based on the token's authorities.

### 59. Why is `SessionCreationPolicy.STATELESS` used for JWT APIs?

`STATELESS` tells Spring Security never to create or use an `HttpSession`, so no server-side session state is stored and `SecurityContext` isn't persisted between requests. This matches JWT's self-contained model where each request carries its own credentials in the token. It improves horizontal scalability because any node can serve any request without sticky sessions. It also avoids session-fixation concerns.

### 60. How do you generate and validate a JWT with jjwt 0.12.6?

With jjwt 0.12.x you use the builder to set claims, subject, issued/expiration dates, and sign with a `SecretKey`, then `compact()` to a string. To validate, you parse with the verification key and read claims, catching exceptions for expired or tampered tokens. The 0.12 API uses `Jwts.builder()` and `Jwts.parser().verifyWith(key).build()`.

```java
String token = Jwts.builder()
    .subject(username)
    .claim("roles", roles)
    .issuedAt(new Date())
    .expiration(Date.from(Instant.now().plus(Duration.ofMinutes(60))))
    .signWith(secretKey)
    .compact();

Claims claims = Jwts.parser().verifyWith(secretKey).build()
    .parseSignedClaims(token).getPayload();
```

### 61. What are the parts of a JWT?

A JWT has three Base64URL-encoded parts separated by dots: header, payload, and signature. The header declares the token type and signing algorithm; the payload carries claims (subject, expiry, custom data); the signature is computed over the header and payload using a secret or private key. The signature lets the server verify integrity and authenticity without storing state. Note the payload is encoded, not encrypted, so never put secrets in it.

### 62. Why must you never store sensitive data in a JWT payload?

The payload is only Base64URL-encoded, not encrypted, so anyone with the token can decode and read the claims. The signature guarantees integrity (it wasn't altered) but not confidentiality. Therefore secrets, passwords, or PII must not go in the payload. If confidentiality is required, use encryption (JWE) or keep sensitive data server-side.

### 63. What is `BCryptPasswordEncoder` and why is it used?

`BCryptPasswordEncoder` implements the `PasswordEncoder` interface using the bcrypt hashing algorithm, which is adaptive and includes a per-hash random salt. It's deliberately slow and its work factor (strength) can be increased over time to counter faster hardware, making brute-force attacks expensive. You use it to hash passwords before storing and to verify them at login via `matches`. Never store plaintext or fast-hash (MD5/SHA) passwords.

```java
@Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }
```

### 64. How does password verification work with a `PasswordEncoder`?

You store only the encoded (hashed) password. At login, `DaoAuthenticationProvider` calls `passwordEncoder.matches(rawPassword, storedHash)`, which re-hashes the raw input with the stored salt and compares. The raw password is never decrypted because bcrypt is a one-way hash. This means you can verify a password without ever recovering the original.

### 65. What is `DelegatingPasswordEncoder` and the `{bcrypt}` prefix?

`DelegatingPasswordEncoder` (the default from `PasswordEncoderFactories.createDelegatingPasswordEncoder()`) stores an encoding id prefix like `{bcrypt}` in the hash so it knows which algorithm to use for matching. This enables seamless migration between encoders over time without breaking existing hashes. New passwords are encoded with the current default while old ones can still be verified by their prefixed algorithm.

### 66. What is CORS and how do you configure it in Spring?

CORS (Cross-Origin Resource Sharing) is a browser security mechanism that controls which origins may call your API from client-side JavaScript. You configure allowed origins, methods, and headers via a `CorsConfigurationSource` bean and enable it in the `SecurityFilterChain` with `http.cors(...)`, or per-controller with `@CrossOrigin`. Proper CORS config lets trusted front-ends call your API while blocking others. It's enforced by the browser, not the server, but the server declares the policy.

### 67. What is CSRF and why is it typically disabled for stateless JWT APIs?

CSRF (Cross-Site Request Forgery) tricks a browser into sending authenticated requests using ambient credentials like cookies. CSRF protection matters when the server uses cookie-based sessions the browser attaches automatically. In a stateless JWT API where the token is sent explicitly in an `Authorization` header (not auto-attached by the browser), there's no ambient credential to exploit, so CSRF protection is commonly disabled. If you store tokens in cookies, however, you must reconsider CSRF defenses.

### 68. What is method-level security and how do you enable it?

Method-level security applies authorization checks directly on service or controller methods rather than only on URLs. You enable it with `@EnableMethodSecurity` (Spring Security 6) on a configuration class, then annotate methods with `@PreAuthorize`, `@PostAuthorize`, `@PreFilter`, or `@PostFilter`. This allows fine-grained, expression-based rules close to the business logic. It complements request-level rules in the filter chain.

```java
@Configuration
@EnableMethodSecurity
class MethodSecurityConfig {}
```

### 69. What is `@PreAuthorize` and how does it differ from `@PostAuthorize`?

`@PreAuthorize` evaluates a SpEL expression before the method executes and blocks the call if it fails—ideal for role/authority checks. `@PostAuthorize` evaluates after execution and can inspect the return value (via `returnObject`), useful when the decision depends on the result. Pre-authorization avoids running the method unnecessarily; post-authorization is for result-dependent rules like ownership checks.

```java
@PreAuthorize("hasRole('ADMIN')")
void deleteUser(Long id) { ... }

@PostAuthorize("returnObject.owner == authentication.name")
Document getDocument(Long id) { ... }
```

### 70. How do you access the currently authenticated user in a controller or service?

You can inject `Authentication` or `Principal` as a controller method parameter, use `@AuthenticationPrincipal` to get the `UserDetails`/principal directly, or call `SecurityContextHolder.getContext().getAuthentication()` anywhere. `@AuthenticationPrincipal` is cleanest for controllers. In a JWT flow, this principal was populated by your authentication filter from the token.

```java
@GetMapping("/me")
UserProfile me(@AuthenticationPrincipal UserDetails user) {
    return profileService.forUsername(user.getUsername());
}
```

### 71. What is `CommandLineRunner` and how does it differ from `ApplicationRunner`?

Both are functional interfaces whose beans run once after the application context is fully started, useful for startup tasks like seeding data or warming caches. `CommandLineRunner` receives raw `String... args`, while `ApplicationRunner` receives a parsed `ApplicationArguments` object that distinguishes option and non-option arguments. Choose `ApplicationRunner` when you need structured access to arguments. Multiple runners can be ordered with `@Order`.

```java
@Bean
CommandLineRunner seed(UserRepository repo) {
    return args -> repo.save(new User("admin"));
}
```

### 72. How do you schedule tasks with `@Scheduled` and enable scheduling?

Annotate a method with `@Scheduled` and enable the feature with `@EnableScheduling` on a configuration class. You can trigger by `fixedRate` (start-to-start interval), `fixedDelay` (end-to-start interval), `initialDelay`, or a `cron` expression. The method must be void and take no arguments. Scheduling runs on a single-threaded pool by default, so configure a `TaskScheduler` for concurrent jobs.

```java
@Scheduled(cron = "0 0 2 * * *") // daily at 02:00
void nightlyCleanup() { ... }
```

### 73. Explain the Spring cron expression format.

Spring's cron has six fields: second, minute, hour, day-of-month, month, and day-of-week (unlike Unix cron's five, which omits seconds). Each field supports values, ranges, steps (`*/5`), lists, and special characters like `*` (any) and `?` (no specific value for day fields). For example `0 0 2 * * *` runs at 02:00:00 every day. Spring also supports macros like `@daily` and `@hourly`.

### 74. What is `@Transactional` and how does it work?

`@Transactional` declaratively wraps a method in a database transaction managed by Spring's `PlatformTransactionManager`. Spring uses an AOP proxy to begin a transaction before the method, commit on normal return, and roll back on unchecked exceptions. It removes manual begin/commit/rollback code. Because it relies on proxies, calling a `@Transactional` method from within the same class bypasses the proxy and the transaction.

```java
@Transactional
public void transfer(Long from, Long to, BigDecimal amount) {
    accounts.debit(from, amount);
    accounts.credit(to, amount);
}
```

### 75. What are the default rollback rules for `@Transactional`?

By default Spring rolls back on unchecked exceptions (`RuntimeException` and `Error`) and commits on checked exceptions. You can override this with `rollbackFor` and `noRollbackFor` attributes. This surprises many developers, so if a checked exception should roll back, declare `rollbackFor = SomeCheckedException.class`. Understanding this prevents unexpected partial commits.

### 76. What are transaction propagation types and give a common example.

Propagation controls how a transactional method participates in an existing transaction. `REQUIRED` (default) joins an existing transaction or creates one; `REQUIRES_NEW` suspends any existing transaction and starts a fresh independent one; `SUPPORTS`, `MANDATORY`, `NOT_SUPPORTED`, `NEVER`, and `NESTED` handle other cases. A common use of `REQUIRES_NEW` is writing an audit log that must commit even if the outer transaction rolls back. Choosing the right propagation prevents subtle data-consistency bugs.

### 77. Why doesn't `@Transactional` work on self-invocation or private methods?

`@Transactional` is applied via a proxy that wraps the bean; the transactional behavior only triggers when the call comes through that proxy. A call from one method of a class to another method of the same class ("self-invocation") bypasses the proxy, so the annotation is ignored. Similarly, private methods aren't proxied. The fix is to move the transactional method to another bean or inject a self-reference/use `AopContext`.

### 78. What is Spring Data JPA and what does it provide?

Spring Data JPA is an abstraction over JPA/Hibernate that eliminates boilerplate DAO code by providing repository interfaces. You extend `JpaRepository` and get CRUD, paging, and sorting for free, plus derived query methods generated from method names (e.g. `findByEmail`). You can add custom `@Query` JPQL/native queries when needed. It dramatically reduces persistence-layer code while remaining standards-based.

### 79. How do derived query methods work in Spring Data JPA?

Spring Data parses the repository method name into a query at startup, mapping keywords like `findBy`, `And`, `Or`, `Between`, `OrderBy`, and property names to a JPQL query. For example `findByStatusAndCreatedAtAfter` generates the corresponding WHERE clause. This gives type-safe, boilerplate-free queries for common cases. For complex queries, use `@Query` or the Criteria API/Specifications.

```java
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    List<User> findByStatusOrderByCreatedAtDesc(Status status);
}
```

### 80. What is the difference between `JpaRepository`, `CrudRepository`, and `PagingAndSortingRepository`?

`CrudRepository` provides basic CRUD operations. `PagingAndSortingRepository` extends it with pagination and sorting. `JpaRepository` extends both and adds JPA-specific features like batch operations, flushing, and returning `List` instead of `Iterable`. In practice you typically extend `JpaRepository` for the fullest feature set.

### 81. What is the N+1 select problem and how do you avoid it?

The N+1 problem occurs when fetching a list of N entities triggers one query for the list plus one additional query per entity to load a lazy association—N+1 total queries. It causes serious performance degradation. You avoid it with a `JOIN FETCH` in JPQL, an `@EntityGraph`, or batch fetching (`@BatchSize`/`hibernate.default_batch_fetch_size`). Choosing the right fetch strategy is key to performant JPA.

### 82. What is the Spring Boot Actuator?

Actuator exposes production-ready operational endpoints for monitoring and managing a running application, such as `/actuator/health`, `/actuator/info`, `/actuator/metrics`, and `/actuator/env`. It's added via `spring-boot-starter-actuator` and endpoints are individually enabled and exposed through properties. It integrates with Micrometer for metrics and with orchestration platforms via health checks. Sensitive endpoints should be secured.

### 83. How does the Actuator health endpoint work and what are liveness/readiness probes?

The `/actuator/health` endpoint aggregates results from `HealthIndicator` beans (database, disk space, custom checks) into an overall status. Boot also supports Kubernetes-style liveness and readiness probes via health groups: liveness signals whether the app should be restarted, readiness whether it should receive traffic. You expose these with `management.endpoint.health.probes.enabled=true`. Custom indicators let you report dependencies' health.

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics
  endpoint:
    health:
      show-details: when_authorized
```

### 84. How do you secure Actuator endpoints?

Because endpoints can expose sensitive data (env, config, heap dumps), you should restrict exposure via `management.endpoints.web.exposure.include` and protect them with Spring Security authorization rules (e.g. require an admin role for `/actuator/**`). You can also run the management endpoints on a separate port. Never expose sensitive endpoints publicly in production.

### 85. What is `@SpringBootTest` and when do you use it?

`@SpringBootTest` bootstraps the full application context for integration testing, wiring real beans together. It's suited for tests that need multiple layers working together or the whole application. You can configure a web environment (`MOCK`, `RANDOM_PORT`) and inject test collaborators. Because it loads the whole context, it's heavier and slower than sliced tests.

### 86. What is `@WebMvcTest` and how does it differ from `@SpringBootTest`?

`@WebMvcTest` is a test slice that loads only the web layer—controllers, JSON converters, filters, and MVC infrastructure—while mocking the service layer. It's much faster and more focused than `@SpringBootTest`, which loads the entire context. Use `@WebMvcTest` to test controller behavior in isolation with `MockMvc`, providing collaborators via `@MockitoBean`. Use `@SpringBootTest` when you need real end-to-end wiring.

| Aspect | `@WebMvcTest` | `@SpringBootTest` |
|--------|---------------|-------------------|
| Context loaded | Web slice only | Full application |
| Speed | Fast | Slower |
| Services | Mocked | Real |
| Use case | Controller unit tests | Integration tests |

### 87. What is `MockMvc` and how is it used?

`MockMvc` lets you test Spring MVC controllers by performing simulated HTTP requests without starting a real server, then asserting on status, headers, and body. It's the standard tool inside `@WebMvcTest`. You build requests fluently and verify responses with matchers. This yields fast, deterministic controller tests.

```java
mockMvc.perform(get("/api/users/1"))
    .andExpect(status().isOk())
    .andExpect(jsonPath("$.username").value("alice"));
```

### 88. How do you test secured endpoints in Spring Security?

Add `spring-security-test` and use annotations like `@WithMockUser(roles = "ADMIN")` to run tests as an authenticated principal, or use request post-processors like `SecurityMockMvcRequestPostProcessors.jwt()`/`.user(...)` with `MockMvc`. This lets you assert that authorization rules permit or deny requests appropriately. You can verify both 200 for authorized and 401/403 for unauthorized access.

### 89. What is Testcontainers and why use it for integration tests?

Testcontainers spins up real dependencies (PostgreSQL, Kafka, Redis, etc.) in throwaway Docker containers during tests, giving high-fidelity integration tests against the actual technology rather than in-memory substitutes. This catches DB-specific behavior that an H2 database might hide. Spring Boot 3 integrates it via `@ServiceConnection` and `@Testcontainers`, auto-wiring connection properties. It produces reliable, environment-independent tests.

```java
@Testcontainers
@SpringBootTest
class RepoIT {
    @Container @ServiceConnection
    static PostgreSQLContainer<?> db = new PostgreSQLContainer<>("postgres:16");
}
```

### 90. What is `@MockitoBean` (formerly `@MockBean`) and when do you use it?

`@MockitoBean` (introduced in Spring Framework 6.2, replacing the deprecated `@MockBean`) adds or replaces a bean in the test application context with a Mockito mock. You use it in slice or integration tests to stub out collaborators like a service in a `@WebMvcTest`. It lets you control behavior and verify interactions while keeping the rest of the context real. This isolates the unit under test.

### 91. What are virtual threads and how do you enable them in Spring Boot 3.2+?

Virtual threads (Project Loom, stable in Java 21) are lightweight threads managed by the JVM that make blocking I/O cheap, allowing very high concurrency without a large OS-thread pool. In Spring Boot 3.2+ you enable them with `spring.threads.virtual.enabled=true`, after which the embedded server and various executors run request handling on virtual threads. This benefits I/O-bound, thread-per-request workloads. It's a simpler alternative to reactive programming for many use cases.

```yaml
spring:
  threads:
    virtual:
      enabled: true
```

### 92. What are the trade-offs and pitfalls of using virtual threads?

Virtual threads excel for blocking I/O but offer no benefit for CPU-bound work, and pinning can occur when a virtual thread holds a native monitor (e.g. inside `synchronized` blocks or certain JNI calls), temporarily tying it to a carrier thread. You should avoid pooling virtual threads and be careful with thread-locals since you may now have millions of threads. Libraries relying on thread-local caching may need review. Overall they simplify scalable I/O but require awareness of these edge cases.

### 93. Why does Java 21 matter for this stack and Spring Boot 3.x?

Spring Boot 3.x requires Java 17 as a baseline and fully supports Java 21, which is an LTS release bringing virtual threads, pattern matching for switch, records, sequenced collections, and performance improvements. Running on Java 21 lets you enable virtual threads and use modern language features throughout the codebase. It also ensures long-term support and security updates. The combination targets modern, high-throughput services.

### 94. What is Spring AOP and how does Spring implement it?

AOP (Aspect-Oriented Programming) modularizes cross-cutting concerns—logging, security, transactions—into aspects applied at defined join points via pointcuts and advice. Spring implements AOP using runtime proxies (JDK dynamic proxies for interfaces, CGLIB for classes), weaving advice around bean method calls. This is how `@Transactional` and method security work under the hood. Because it's proxy-based, it only intercepts calls that pass through the proxy.

### 95. What is the difference between `@Bean` proxying modes: full vs lite configuration?

In "full" mode (`@Configuration`), Spring subclasses the config class with CGLIB so calls between `@Bean` methods return the shared singleton. In "lite" mode (`@Bean` methods in a `@Component` or without `@Configuration`), no such proxy is created, so calling one bean method from another produces a new, unmanaged instance. Full mode guarantees singleton semantics for inter-bean references. Use `@Configuration` whenever bean methods call each other.

### 96. How does Jackson serialization work in a Spring Boot REST app and how do you customize it?

Spring Boot auto-configures a Jackson `ObjectMapper` used by the `MappingJackson2HttpMessageConverter` to serialize objects to JSON and deserialize request bodies. You customize it via properties (e.g. `spring.jackson.*`), a `Jackson2ObjectMapperBuilderCustomizer` bean, or annotations like `@JsonProperty`, `@JsonIgnore`, and `@JsonFormat` on fields. This controls naming strategies, date formats, null handling, and more. For per-endpoint views, `@JsonView` is available.

### 97. What is the difference between eager and lazy initialization of beans?

By default, singleton beans are eagerly instantiated at startup, so configuration errors surface immediately and first requests are fast. Lazy initialization (`@Lazy` or `spring.main.lazy-initialization=true`) defers bean creation until first use, speeding startup but potentially deferring errors and adding first-use latency. Eager is generally safer for production; lazy can help large apps or dev-time startup. Choose based on startup-time vs fail-fast priorities.

### 98. How does Spring handle configuration binding and validation at startup for `@ConfigurationProperties`?

Spring binds property values to the properties class using relaxed binding (kebab-case, camelCase, etc. all map correctly) and type conversion. Adding `@Validated` with Jakarta constraints causes validation during context startup, so invalid configuration fails fast with a clear error rather than at runtime. This makes misconfiguration a startup-time failure. Records and immutable classes with constructor binding are supported.

### 99. How do filters, Spring Security, and controllers fit together in one request for a secured JWT endpoint?

The request first hits servlet filters, including Spring Security's `FilterChainProxy`, which runs the security filter chain. Your JWT `OncePerRequestFilter` validates the Bearer token and populates the `SecurityContextHolder`, then the `AuthorizationFilter` enforces access rules. If authorized, the request reaches the `DispatcherServlet`, which routes to the controller method; method security (`@PreAuthorize`) may apply an additional check. The controller's return value is serialized to JSON and flows back out through the chain.

### 100. What are best practices for structuring and securing a production Spring Boot JWT API?

Use a clean layered structure (controller → service → repository), constructor injection with immutable dependencies, and `@ConfigurationProperties` for typed config. Keep security stateless with a well-ordered `SecurityFilterChain`, hash passwords with BCrypt, sign JWTs with a strong secret from externalized config, and set sensible token expirations. Centralize error handling with `@RestControllerAdvice` and `ProblemDetail`, validate all inputs, secure and limit Actuator exposure, and cover the code with sliced and Testcontainers-backed integration tests. Enable virtual threads for I/O-bound throughput and monitor via Actuator/Micrometer.
