# TORG-CODEX Constitution

> **AI Agent Instruction:** This document is the single source of truth for architectural governance. Every `/speckit.specify`, `/speckit.plan`, `/speckit.tasks`, and `/speckit.implement` output MUST strictly comply with all `MUST` and `MUST NOT` rules below.

---

## 1. Module Architecture & Dependency Matrix

The project is a four-module Maven Reactor with strict Hexagonal Architecture boundaries enforced by automated architecture tests (e.g., ArchUnit) (ADR-005). Dependencies MUST point strictly inward.

| Module | Responsibility | Allowed Dependencies | Strictly Forbidden |
| :--- | :--- | :--- | :--- |
| **`torg-codex-domain`** | Pure domain models, domain events, domain services, deterministic markup pipeline (ADR-016). | Java SE, Lombok (`@Getter`, `@Builder`, `@AllArgsConstructor`, `@Slf4j`), `commonmark` / `flexmark-java`, OWASP HTML Sanitizer. | `org.springframework.*`, `jakarta.persistence.*`, JPA annotations, MapStruct mappers, AOP aspects. |
| **`torg-codex-application`** | Driving/driven port interfaces, use-case services, `MarkupConfiguration`, Keycloak/API-Key security integration, DriveThruRPG client, AOP aspects (ADR-015, ADR-016). | `torg-codex-domain`, Spring Core/Context/Security/AOP, OpenAPI interfaces, MapStruct (`componentModel = "spring"`). | Direct JPA repository calls (must go through driven ports), `jakarta.persistence.*` entities. |
| **`torg-codex-data`** | Persistence only: JPA entities, Spring Data repositories, Liquibase migrations, persistence adapters (`@EnableTorgData`). | `torg-codex-domain`, `torg-codex-application` (port interfaces), Spring Data JPA, Liquibase, MapStruct. | Markup processing, security logic, DriveThruRPG integration, REST controllers. |
| **`torg-codex`** | Spring Boot entry point, inbound REST controllers, JTE templates, DTO mappers, censoring composition. | `torg-codex-domain`, `torg-codex-application`, `torg-codex-data`, Spring Web/Security, JTE, MapStruct. | Direct database queries bypassing application services/ports. |

---

## 2. Core Architectural Principles

### I. Hexagonal Architecture, Domain Modeling & AOP
- **Separate Models:** Domain models and JPA entities MUST be separate classes.
- **Lombok & Equality:** Domain objects SHOULD use Lombok (`@Getter`, `@Builder`, `@AllArgsConstructor`, `@EqualsAndHashCode`, `@ToString`, `@Slf4j`) (ADR-013). JPA entities MUST restrict `@EqualsAndHashCode` to the ID field (`onlyExplicitlyIncluded = true`).
- **Validation:** Bean Validation (`jakarta.validation`) MUST NOT be placed on domain constructors; validate in use cases, domain services, or factory methods.
- **Mapping:** All layer conversions (DTO <-> Domain <-> JPA Entity) MUST use MapStruct with `componentModel = "spring"`, located inside the performing adapter package, never in `torg-codex-domain` (ADR-014).
- **AOP Boundaries:** Cross-cutting concerns (logging, metrics, tenant/security checks) implemented via Spring AOP MUST reside in `torg-codex-application` or `torg-codex` and target port/adapter boundaries. Domain classes MUST remain free of AOP annotations.

### II. Self-Contained Systems, Multi-Tenancy & Asynchronous Communication
- **Decoupled Services:** Services operate as autonomous vertical slices with no shared databases or synchronous runtime coupling (ADR-003).
- **Messaging & Events:** Inter-system communication MUST be asynchronous and event-driven via AMQP (RabbitMQ). In-process module workflows MUST use Spring Events (`ApplicationEventPublisher`, `@EventListener`).
- **Async Context Propagation:** Whenever asynchronous execution (`@Async`, `@EventListener`, RabbitMQ consumers) is introduced, tenant context and Spring Security `GrantedAuthority` context MUST be explicitly propagated (via `TaskDecorator` or message headers) and cleared after execution. Asynchronous workers MUST NEVER run with an unverified or leaked tenant/security context.

### III. Standardized REST APIs & OpenAPI Contracts
- **Contract-First REST:** All synchronous public APIs MUST be classic REST endpoints backed by OpenAPI specs as the single source of truth (ADR-006). GraphQL and full HATEOAS are prohibited.
- **Thin Controllers:** Controllers MUST only handle HTTP mapping, delegate to driving ports/repositories via MapStruct DTOs (summary DTOs for lists, detail DTOs for single items), and avoid business logic.
- **Header Versioning:** URLs MUST stay clean without version numbers. Versioning MUST use HTTP `Accept` / `Content-Type` header content negotiation with IANA PEN `33132`: `application/vnd.1.3.6.1.4.1.33132.1.v<version>+<format>` (ADR-008).
- **Incompatible API changes:** If an API changes incompatibly, the old version MUST remain available for at least 6 months after the new version is released. The old version MUST be clearly marked as deprecated in OpenAPI and in the API response headers.

### IV. Zero-Downtime Evolutionary Database Migrations
- **Expand-and-Contract:** Breaking schema changes MUST follow 3 separate deployments: `expand` (nullable/default columns) -> `migrate` (backfill) -> `contract` (drop legacy structures) (ADR-004, ADR-011).
- **Single-Deployment Exception:** All 3 phases MAY ship together ONLY if an accepted ADR explicitly confirms no rolling-update requirement, accepts downtime, and orders `contract` changesets strictly after `migrate` changesets in the same changelog (ADR-018).
- **Liquibase Rules:** Changesets live in `torg-codex-data/src/main/resources/db` named `<YYYY-MM-DD>-<seq>-<phase>` (e.g., `2024-06-01-001-expand`). Applied changesets (file, `id`, `author`) are immutable and MUST NEVER be modified.
- **Runtime Validation:** Application runs with `spring.jpa.hibernate.ddl-auto=validate`; schema changes are applied solely by `db-updater` prior to rollout.

### V. Multi-Tier Security, DRM Censorship & Data Protection
- **Authentication & Authorization:** Identity uses Keycloak OIDC (JWT) alongside external API-key authentication (`torg-codex-application`). Coarse access uses Spring Security RBAC (`Player`, `GM`, `Third Party Systems`, `Orga`, `Judge`, `Admin`); fine-grained resource access uses ABAC / UMA 2.0 scopes (ADR-007, ADR-009).
- **Single Censoring Mechanism (CRITICAL):**
  - Content rendering MUST censor gated blocks based exclusively on `ROLE_<codex-id>` `GrantedAuthority` entries in the active Spring Security `SecurityContext`, regardless of authentication method (OIDC, API key, or anonymous).
  - Resolving product ownership via principal-type-specific lookups (e.g., checking a custom API-key user object directly) or maintaining parallel ownership services is strictly prohibited.
  - Repositories, entities, controllers, and mappers MUST NOT bypass censoring.
- **Editorial Draft Preview Exception (ADR-025, ADR-026):**
  - Admin UI MAY simulate `ROLE_<codex-id>` ownership strictly in-memory for an already-authorized draft edit session, starting from free-tier permissions and varying only publications referenced in that draft.
  - Simulation MUST use the standard reader censoring and sanitization pipeline (Section VI) and MUST NOT mutate `SecurityContext`, create real authorities, authorize catalog queries, persist simulated state, or leak into URLs/caches.
- **Data Protection:** Sensitive fields at rest MUST use JPA `AttributeConverter` encryption (ADR-009). External IdP identities map to internal UUIDs; closed accounts retain data for 3 years; audit logs persist for account lifetimes.

### VI. Deterministic Markdown Pipeline & Template Safety
- **Pipeline Location & Order:** Owned by `torg-codex-domain` (framework-free) and wired via `MarkupConfiguration` (`de.paladinsinn.torg.codex.markup.spring`) in `torg-codex-application` (ADR-010, ADR-016).
- **Strict Execution Sequence:** `1. Conditional product blocks (<IF:...>)` -> `2. Entity references` -> `3. Raw HTML` -> `3b. Entity info blocks ([BLOCK:area:slug], ADR-030)` -> `4. Game tokens` -> `5. CommonMark (flexmark-java)` -> `6. OWASP Java HTML Sanitizer` (prior to caching).
- **XSS Prevention:** JTE templates MUST only receive pre-sanitized safe HTML. Raw user HTML MUST NEVER be rendered unescaped.

### VII. Production Observability
- **Structured Logging:** Production MUST use Spring Boot native structured JSON logging (`logging.structured.format.console=ecs`) preserving SLF4J structured fields (ADR-017). Logstash encoders/dependencies MUST NOT be used.
- **Metrics & Alerting:** Expose Micrometer metrics via `/actuator/prometheus` for Prometheus alerting rules.

### VIII. Testing & Verification (NON-NEGOTIABLE)
- **Test Stack:** Every feature, migration, integration, and bugfix MUST include JUnit 5, AssertJ, and Mockito tests (`./mvnw test` for unit tests; `./mvnw clean verify` with Failsafe + Testcontainers PostgreSQL for `*IT` integration tests).
- **Censoring Test Proof:** Tests for gated content MUST assert an actual output difference between at least two ownership states (e.g., anonymous vs. `ROLE_<codex-id>` owner) on known gated markup. Byte-identical outputs across auth states do NOT prove censoring works.
- **Editorial Preview Tests:** MUST verify parity between simulated preview and real reader output for matching roles, denial of unauthorized preview requests, and zero side effects on saved data or security context.
- **External HTTP Mocking:** External services (e.g., DriveThruRPG) MUST be tested using WireMock (`@WireMockTest` / `@AutoConfigureWireMock` plus declarative JSON mappings in `src/test/resources/mappings` and fixtures in `src/test/resources/__files`) (ADR-012).
- **Fixtures & Git:** Tests MUST run against public free-tier CSV fixtures (proprietary game CSVs are git-ignored). All commits require Git sign-off (`CONTRIBUTING.md`).
- **Full Code Coverage with Tests:** All code must be tested. 100% branch, line and method coverage is required. All tests must pass before merging. Old tests must not be changed without explicit approval. New tests must be added for new code. All tests must be deterministic and not rely on external services or state.

---

## 3. Workflow & Quality Gates

1. **ADRs First:** Architectural changes require an accepted ADR in `docs/modules/arc42/pages/09_architecture_decisions` before merging implementation code (ADR-001).
2. **Incremental & Buildable:** Every task/commit MUST leave the multi-module Maven reactor compiling and passing `./mvnw clean verify`.
3. **Documentation Sync:** Keep `docs/modules/arc42` aligned with code and ADR changes.
4. **Mandatory ADR Lookup:** The summaries in Section 2 are not a substitute for the ADRs themselves. Before touching module boundaries, security/censoring, persistence/migrations, REST/OpenAPI contracts, or the markup pipeline, the AI agent MUST open and read the full, current text of the relevant ADR(s) under `docs/modules/arc42/pages/09_architecture_decisions/<NNN>_*.adoc` — do not rely solely on this file's paraphrase. If no ADR covers the decision at hand, a new ADR MUST be drafted there (using `_template.adoc`) before implementation proceeds.
5. **Mandatory Concept Compliance:** The concept papers under `docs/modules/arc42/pages/08_concepts/` (see Section 5 index) describe binding, already-decided solution approaches (RBAC/ABAC, data protection, DB migrations, event bus, hexagonal architecture, JTE+Markdown, logging, observability, SCS, WireMock, TORG data/markup parsing) and MUST be read and followed whenever work touches their topic area — the same way as ADRs (Rule 4). Deviating from a concept is NOT a private implementation choice: the AI agent MUST only deviate if there are overriding, clearly stated reasons, MUST present those reasons plus the proposed deviation to the user, and MUST obtain the user's explicit confirmation before implementing it. Absent that confirmation, the concept as documented MUST be followed.

---

## 4. ADR Index (`docs/modules/arc42/pages/09_architecture_decisions/`)

| ADR | File |
| :-- | :--- |
| 001 | `001_using-adrs.adoc` |
| 002 | `002_spring-boot.adoc` |
| 003 | `003_messaging-rabbitmq.adoc` |
| 004 | `004_sql-data-store.adoc` |
| 005 | `005_hexagonal-architecture.adoc` |
| 006 | `006_rest-openapi.adoc` |
| 007 | `007_authn-authz.adoc` |
| 008 | `008_api_versioning.adoc` |
| 009 | `009_encryption-for-database-fields.adoc` |
| 010 | `010_markdown.adoc` |
| 011 | `011_zero-downtime-database-migrations.adoc` |
| 012 | `012_wiremock.adoc` |
| 013 | `013_lombok.adoc` |
| 014 | `014_mapstruct.adoc` |
| 015 | `015_application-integration-boundaries.adoc` |
| 016 | `016_markup-domain-service.adoc` |
| 017 | `017_spring-boot-structured-logging.adoc` |
| 018 | `018_multi-valued-references-and-encoded-list-repair.adoc` |
| 019 | `019_domain-level-drm.adoc` |
| 020 | `020_bootstrap-ui-framework.adoc` |
| 021 | `021_htmx-hypermedia-interactivity.adoc` |
| 022 | `022_logging-policy.adoc` |
| 023 | `023_async-library-sync-and-notifications.adoc` |
| 024 | `024_event-driven-user-notifications.adoc` |
| 025 | `025_editorial-catalog-access.adoc` |
| 026 | `026_editorial-markdown-editor.adoc` |
| 027 | `027_kubernetes-mounted-secret-configuration.adoc` |
| 028 | `028_price-split-single-deployment-migration.adoc` |
| 029 | `029_reader-theme-sidebar-navigation.adoc` |
| 030 | `030_entity-info-block-markup-token.adoc` |
| 031 | `031_gated-publication-asset-endpoint.adoc` |

> This index MUST be kept in sync whenever an ADR is added, renamed, or superseded.

---

## 5. Concept Index (`docs/modules/arc42/pages/08_concepts/`)

| Topic | File |
| :--- | :--- |
| ABAC (fine-grained authorization) | `abac.adoc` |
| Accessibility | `accessability.adoc` |
| Asynchronous data handling | `asynchronus-data-handling.adoc` |
| Data protection | `data-protection.adoc` |
| Database migrations | `db-migrations.adoc` |
| Event bus | `event-bus.adoc` |
| Hexagonal architecture | `hexagonal-architecture.adoc` |
| JTE with Markdown | `jte-with-markdown.adoc` |
| Logging policy | `logging-policy.adoc` |
| Observability | `observability.adoc` |
| RBAC | `rbac.adoc` |
| Self-contained systems (SCS) | `scs.adoc` |
| WireMock | `wiremock.adoc` |
| TORG data overview | `torg_data/index.adoc` |
| Markup parser | `torg_data/markup-parser.adoc` |
| Markup syntax | `torg_data/markup-syntax.adoc` |
| Role mapping | `torg_data/role-mapping.adoc` |

> This index MUST be kept in sync whenever a concept page is added, renamed, or superseded.
> Per Rule 3.5: these concepts are binding. Deviation requires overriding reasons presented to, and explicitly confirmed by, the user before implementation.

**Version**: 3.6.0 | **Base Ratified**: 2026-08-15 | **Last Amended**: 2026-12-12
