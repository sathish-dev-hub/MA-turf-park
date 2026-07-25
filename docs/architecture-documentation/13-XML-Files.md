# 13 — XML Files

> **Scope:** Every XML file in the repository.
> **Finding:** A repo-wide search (`**/*.{xml,xsd,dtd}`) returns exactly **one** XML file: `backend/pom.xml`. There are no other XML files anywhere in the project.

---

## 1. Why there is only one XML file

This is a modern Spring Boot 3 application. Spring Boot replaces the historical Java-EE XML descriptors with **auto-configuration + annotations + YAML**. The only XML that remains is the **Maven build descriptor** (`pom.xml`), because Maven itself is XML-based.

| Classic XML file | Present here? | Replaced by |
|------------------|:-------------:|-------------|
| `pom.xml` | ✅ **yes** | — (Maven's own format) |
| `web.xml` (servlet descriptor) | ❌ no | Spring Boot's embedded Tomcat + `@SpringBootApplication` auto-configuration; the `DispatcherServlet` is registered programmatically |
| `applicationContext.xml` / `beans.xml` (Spring bean XML) | ❌ no | Java `@Configuration` classes + component scanning (`@Component`/`@Service`/`@Repository`/`@RestController`) |
| `dispatcher-servlet.xml` (Spring MVC) | ❌ no | Spring Boot MVC auto-config + `@RestController` mappings |
| `hibernate.cfg.xml` / `*.hbm.xml` | ❌ no | Spring Data JPA auto-config + `@Entity` annotations; DB settings in `application.yml` |
| `persistence.xml` (JPA unit) | ❌ no | Spring Boot builds the `EntityManagerFactory` from `application.yml` and the scanned entities |
| `mybatis-config.xml` / MyBatis mappers | ❌ no | MyBatis isn't used — data access is Spring Data JPA |
| `logback.xml` / `logback-spring.xml` | ❌ no | Logging configured via `logging.level.*` in `application.yml` (Boot's default Logback) |
| `context.xml` (Tomcat) | ❌ no | Embedded Tomcat configured via `server.*` properties |
| `faces-config.xml`, `struts.xml`, etc. | ❌ no | No JSF/Struts; this is a REST API + React SPA |

**One-line interview answer:** *"The only XML is `pom.xml`. Spring Boot's convention-over-configuration means there's no `web.xml`, no Spring bean XML, no `persistence.xml`/`hibernate.cfg.xml`, and no `logback.xml` — all of that is handled by auto-configuration, annotations, and `application.yml`."*

---

## 2. `backend/pom.xml` — structure & key tags

`pom.xml` (Project Object Model) is Maven's build descriptor: it declares the project coordinates, its parent, dependencies, build plugins, and properties.

### 2.1 `<parent>` — inherit Spring Boot's dependency management
```xml
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>3.3.4</version>
    <relativePath/>
</parent>
```
- Inherits the **Spring Boot BOM** (Bill of Materials), so most dependencies need **no explicit version** — versions are managed centrally by Boot 3.3.4. It also pre-configures common plugins (compiler, surefire, the Boot plugin) with sensible defaults.

### 2.2 Project coordinates (GAV)
```xml
<groupId>in.maturfpark</groupId>
<artifactId>maturf</artifactId>
<version>1.0.0</version>
<name>MAturf</name>
<description>MA Turf Park — unified backend + frontend (Phase 1)</description>
```
- Uniquely identify the artifact: `in.maturfpark:maturf:1.0.0`.

### 2.3 `<properties>` — versions & build knobs
```xml
<properties>
    <java.version>21</java.version>
    <jjwt.version>0.12.6</jjwt.version>
    <lombok.version>1.18.40</lombok.version>
    <node.version>v20.17.0</node.version>
    <frontend.dir>${project.basedir}/../frontend</frontend.dir>
    <frontend.skip>false</frontend.skip>
    <frontend.copy.skip>false</frontend.copy.skip>
</properties>
```
| Property | Purpose |
|----------|---------|
| `java.version` = **21** | Compile/target Java 21 (records, virtual threads, text blocks used in `@Query`) |
| `jjwt.version` = 0.12.6 | Pins the JJWT (JWT) library version — not managed by the Boot BOM |
| `lombok.version` = 1.18.40 | Overrides Lombok to a version that fixes a `@Builder`-on-record issue on newer Eclipse |
| `node.version` / `frontend.*` | Drive the bundled React/Vite frontend build (see §2.5) |

### 2.4 `<dependencies>` — the real dependency set
| Dependency | Scope | Role |
|------------|-------|------|
| `spring-boot-starter-web` | compile | REST controllers, embedded Tomcat, Jackson JSON |
| `spring-boot-starter-data-jpa` | compile | Spring Data JPA + Hibernate |
| `spring-boot-starter-validation` | compile | Jakarta Bean Validation (`@Valid`, `@NotBlank`, `@Min`…) |
| `spring-boot-starter-security` | compile | Spring Security (JWT filter chain, BCrypt, method security) |
| `spring-boot-starter-actuator` | compile | Health/metrics endpoints (`/actuator/health` is permitted in `SecurityConfig`) |
| `flyway-core` | compile | Database migrations |
| `flyway-database-postgresql` | compile | Flyway's Postgres support module |
| `postgresql` | runtime | PostgreSQL JDBC driver |
| `lombok` | compile, `optional` | Boilerplate reduction (`@Getter`, `@Builder`, `@RequiredArgsConstructor`, `@Slf4j`) |
| `jjwt-api` | compile | JWT API (version `${jjwt.version}`) |
| `jjwt-impl` | runtime | JWT runtime implementation |
| `jjwt-jackson` | runtime | JWT ↔ Jackson serialization |
| `spring-boot-starter-test` | test | JUnit 5, Mockito, AssertJ, Spring test support |
| `spring-security-test` | test | Security-aware test helpers |
| `spring-boot-testcontainers` | test | Boot integration for Testcontainers |
| `testcontainers:junit-jupiter` | test | JUnit 5 Testcontainers extension |
| `testcontainers:postgresql` | test | Spins a **real PostgreSQL** in Docker for repository/integration tests (needed because the schema uses Postgres-only features: partial unique index, jsonb, `TIMESTAMPTZ`, regex CHECK) |

- `<optional>true</optional>` on Lombok = it is a compile-time-only helper and is not propagated transitively to consumers.
- `<scope>runtime</scope>` = needed at runtime but not for compilation (driver, JWT impl).
- `<scope>test</scope>` = only on the test classpath.

### 2.5 `<build>` — final name & plugins
```xml
<build>
    <finalName>maturf</finalName>
    <plugins> ... </plugins>
</build>
```
- `<finalName>maturf</finalName>` — output artifact is `maturf.jar`.

**Plugins:**

1. **`spring-boot-maven-plugin`** — repackages the app into an executable "fat" jar and enables `mvn spring-boot:run`. It explicitly *excludes* Lombok from the final jar (Lombok is compile-time only):
```xml
<configuration>
  <excludes>
    <exclude><groupId>org.projectlombok</groupId><artifactId>lombok</artifactId></exclude>
  </excludes>
</configuration>
```

2. **`frontend-maven-plugin` (com.github.eirslett, 1.15.1)** — builds the React/Vite frontend as part of the Maven build (three executions in the `generate-resources` phase):
   - `install-node-and-npm` → installs Node `v20.17.0`
   - `npm-install` → `npm install` in `../frontend`
   - `npm-build` → `npm run build` with `VITE_API_BASE_URL=/api/v1` (so the bundled SPA calls the API same-origin)
   - Skippable via `-Dfrontend.skip=true`.

3. **`maven-resources-plugin`** — `copy-frontend-dist` execution (phase `process-classes`) copies the built `frontend/dist` into `target/classes/static`, so Spring Boot serves the SPA and the API from **one** jar. Skippable via `-Dfrontend.copy.skip=true`.

> This wiring is what the pom description means by *"unified backend + frontend"*: a single `mvn package` produces one deployable jar containing both the API and the compiled React app.

### 2.6 Tags NOT present in this pom (and why)
| Tag | Present? | Note |
|-----|:--------:|------|
| `<dependencyManagement>` | ❌ | Inherited from the Spring Boot parent BOM; not needed locally |
| `<profiles>` | ❌ | Runtime profiles are handled by **Spring** (`application-<profile>.yml`), not Maven build profiles |
| `<repositories>` | ❌ | Everything resolves from Maven Central; no custom repos |
| `<modules>` | ❌ | Single-module project (not a Maven multi-module reactor) |
| `<distributionManagement>` | ❌ | Not published to an artifact repository |

---

## 3. Maven / pom.xml — Interview Q&A

**Q: What does `pom.xml` do?**
It's Maven's Project Object Model — declares coordinates, parent, dependencies, properties, and build plugins that define how the project is compiled, tested, and packaged.

**Q: What's the point of the `spring-boot-starter-parent`?**
It supplies a curated dependency-version BOM and plugin defaults, so you list starters without versions and get a tested, compatible set.

**Q: Starter vs regular dependency?**
A *starter* (e.g. `spring-boot-starter-web`) is a curated aggregate that pulls in everything for a capability. A regular dependency (e.g. `jjwt-api`) is a single library you version yourself.

**Q: Why is Lombok `optional` and also excluded by the Boot plugin?**
Lombok only runs at compile time to generate code; it isn't needed at runtime, so it's marked optional and stripped from the packaged jar.

**Q: What are Maven scopes?**
`compile` (default, everywhere), `runtime` (runtime + test, not compile — e.g. the Postgres driver), `test` (test classpath only), `provided` (compile/test but supplied by the container at runtime). This pom uses compile, runtime, and test.

**Q: How does one `mvn package` produce a jar with the React app inside?**
The `frontend-maven-plugin` builds `frontend/dist`, then `maven-resources-plugin` copies it into `target/classes/static`, and finally `spring-boot-maven-plugin` repackages everything into one executable jar served same-origin.

**Q: Where are runtime environment profiles (dev/prod) configured — in Maven?**
No. They're Spring profiles selected at runtime via `SPRING_PROFILES_ACTIVE` and resolved from `application-<profile>.yml`. The pom has no `<profiles>` block.

**Q: Why Testcontainers instead of H2 for tests?**
The schema relies on Postgres-only features (partial unique index, `jsonb`, `TIMESTAMPTZ`, regex `CHECK`). H2 can't emulate these faithfully, so tests run against a real Postgres in Docker.
