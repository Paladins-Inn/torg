# TORG-CODEX Constitution

> **AI Agent Instruction:** This document is the single source of truth for architectural governance. Every `/speckit.specify`, `/speckit.plan`, `/speckit.tasks`, and `/speckit.implement` output MUST strictly comply with all `MUST` and `MUST NOT` rules below.

---

## 1. Module Architecture & Dependency Matrix

The project is a Maven Reactor with strict Hexagonal Architecture boundaries enforced by automated architecture tests (e.g., ArchUnit) (ADR-005). It hosts the Torg Codex (`torg-codex`, `codex-*`, aggregated in `codex-root/`), the self-contained Delphi Council Information System (`dcis-*`, aggregated in `dcis-root/`), the self-contained news portal Core Earth News (`cen-*`, aggregated in `cen-root/`), the shared Torg core modules (`torg-domain`, `torg-application`, `torg-content`, `torg-i18n`, `torg-observability`, `torg-persistence`, `torg-notifications`, `torg-security`, `torg-events`, `torg-test-support`, and the Keycloak theme `torg-keycloak-theme`, aggregated in `core-root/`), and the public data modules of all systems (`<system>-data-schema`, `<system>-data-test`, `<system>-data-open`, aggregated in `torg-data/`) (ADR-033, ADR-036, ADR-047, ADR-055, ADR-064, ADR-065). `torg-data/` only aggregates: it is no parent, no release component, and is never published (ADR-048). Dependencies MUST point strictly inward.

| Module | Responsibility | Allowed Dependencies | Strictly Forbidden |
| :--- | :--- | :--- | :--- |
| **`codex-domain`** | Pure domain models of the catalog and the publications, domain events, domain services, deterministic markup pipeline (ADR-016, ADR-033). | `torg-domain` (Torg rules kernel), Java SE, Lombok (`@Getter`, `@Builder`, `@AllArgsConstructor`, `@Slf4j`), `commonmark` / `flexmark-java`, OWASP HTML Sanitizer. | `org.springframework.*`, `jakarta.persistence.*`, JPA annotations, MapStruct mappers, AOP aspects. |
| **`codex-application`** | Driving/driven port interfaces, use-case services, `MarkupConfiguration`, Keycloak/API-Key security integration, DriveThruRPG client, AOP aspects (ADR-015, ADR-016). | `codex-domain`, Spring Core/Context/Security/AOP, OpenAPI interfaces, MapStruct (`componentModel = "spring"`). | Direct JPA repository calls (must go through driven ports), `jakarta.persistence.*` entities. |
| **`codex-data`** | Persistence only: JPA entities, Spring Data repositories, persistence adapters (`@EnableTorgData`), MapStruct mappers; no changelogs, no data; version of `codex-root` (ADR-047). | `codex-domain`, `codex-application` (port interfaces), Spring Data JPA, MapStruct, `codex-data-schema` and Liquibase (test scope only). | Markup processing, security logic, DriveThruRPG integration, REST controllers, schema changelogs, data loads. |
| **`torg-codex`** | Spring Boot entry point, inbound REST controllers, JTE templates, DTO mappers, censoring composition, Discord interactions adapter (`discord..`, ADR-038), cluster-event messaging adapter (`messaging..`, ADR-003, ADR-023). | `codex-domain`, `codex-application`, `codex-data`, `torg-content`, `torg-i18n`, `torg-observability`, `torg-persistence`, `torg-security` (user profiles, roles, API keys, field encryption, ADR-064), `torg-events` (asynchronous events, ADR-003), `torg-notifications` (notifications to users by the preferred channel of their profile, ADR-055, ADR-064), Spring Web/Security, JTE, MapStruct, Spring Cloud Stream (RabbitMQ binder), Spring Session / Spring Data Redis (session store, ADR-027). | Direct database queries bypassing application services/ports. |
| **`torg-domain`** | Generic, framework-free Torg Eternity building blocks: the Torg rules kernel (`ClearanceLevel`, `SuccessState`, `DifficultyNumber`), dice, the bonus chart, the image model/policy (`Image`, `ImagePolicy`), the article record `Article`, and the system information `SystemInformation` with its rules `SystemInformationPolicy` (ADR-033, ADR-042, ADR-054, ADR-059). | Java SE, Lombok. | Spring, JPA, Jackson, any `codex*`/`torg-codex` or `dcis-*` module. |
| **`torg-application`** | Generic Torg use cases and framework adapters: image ports and service (`ImageCommand`, `ImageQuery`, `ImagePersistencePort`, `ImageService`, `ImageUrls`) and article ports and service (`ArticleQuery`, `ArticleRepositoryPort`, `ArticleViewObserver`, `ArticleQueryService`), and system information ports and service (`SystemInformationQuery`, `SystemInformationCommand`, `SystemInformationPersistencePort`, `SystemInformationChangeListener`, `SystemInformationService`) (ADR-033, ADR-042, ADR-054, ADR-059). | `torg-domain`, Spring Core/Context. | Any `codex*`/`torg-codex` or `dcis-*` module, persistence. |
| **`torg-content`** | Shared content functions: the image function (JPA entity/repository/persistence adapter, MapStruct mapper, `ImageController`, Liquibase changelog for `torg_image`; `TorgImagesAutoConfiguration`, ADR-042) and the file-based articles (front matter parser, repository over the class path and a directory with language variants `<slug>.<lang>.md`, plain Markdown renderer with flexmark-java and the OWASP sanitizer with the image-reference SPI `ArticleImageResolver` (resolver `image:<uuid>`), the shared JTE fragments `torg/articles/article.jte` (with the language flags and the note for a missing language), `torg/articles/alternates.jte`, and the pager `torg/paging/pager.jte` as template source, the system information function (JPA entity/repository/persistence adapter, MapStruct mappers, the REST controller `SystemInformationController`, the bar `SystemInformationBar` with a local memo of at most 60 seconds, the view models `SystemInformationViews`, the shared JTE fragments `torg/system-information/bar.jte`, `form.jte`, `history.jte`, and `detail.jte` as template source, the UI bundles `i18n/torg-system-information*.properties`, the Liquibase changelog for `torg_system_information`; `TorgSystemInformationAutoConfiguration`, opt-in with `torg.system-information.enabled`, ADR-059), the shared image field `torg/images/imageField.jte` as template source with its view `ImageFieldView`, its texts `ImageFieldTexts` from the bundles `i18n/torg-images*.properties`, its framing (focal point or frame, script `/torg/js/image-framing.js`, `ImageFramingForm`, rendition as CSS with `ImageRendition` and `torg/images/framedImage.jte`), and its script `/torg/js/image-field.js` (drag-and-drop and paste, status through the DOM event `torg:announce`, ADR-042), the image import from other websites (`SafeRemoteImageFetcher`, guarded against server-side request forgery, opt-in with `torg.images.remote-import.enabled` and HttpClient 5 of the application; `TorgRemoteImageImportAutoConfiguration`, ADR-042), the shared Markdown editor `torg/markdown/markdownEditor.jte` as template source with its view `MarkdownEditorView`, its texts `MarkdownEditorTexts` from the bundles `i18n/torg-markdown-editor*.properties`, and its script `/torg/js/markdown-editor.js` on top of the EasyMDE of the application (ADR-026), the flag icons below `/torg/flags/`, the shared legal articles `data-protection` and `terms-of-service` of the Torg Platform; `TorgArticlesAutoConfiguration`, ADR-054). | `torg-domain`, `torg-application`, Spring Core/Context/Web/Data JPA, Liquibase, MapStruct, SnakeYAML, `flexmark-java`, OWASP HTML Sanitizer, Apache HttpClient 5 (`httpclient5`, optional, for the image import only, ADR-042), the WebJar of Cropper.js 2 (`org.webjars.npm:cropperjs`, framing of the image field, ADR-042); `torg-test-support`, JTE, and WireMock in test scope only. | Any `codex*` or `dcis-*` module. |
| **`torg-i18n`** | Locale resolution and JTE localization (`MessageLocalizer`, `SlugLabels`); time zone resolution of the web UI (`TimeZoneResolver`, the SPI `UserTimeZoneProvider`, the browser zone cookie `TORG_TZ` written by the script `/torg/js/time-zone.js`, default zone UTC) and the date, time, and period functions of the web UI (`UserTime`, `TimeFormats`, `TimeForms`, `TimeZones`, `PeriodParts`, texts in the bundle `torg/i18n/time`); REST APIs stay in UTC; auto-configured via `TorgI18nAutoConfiguration` (ADR-044). | Spring Web MVC, JTE. | Any `codex*` or `dcis-*` module; conversion of REST API timestamps into a user zone. |
| **`torg-observability`** | Log correlation: the log field `sessionId` (session correlation id, otherwise the `traceId`), a new trace for requests without one, and the hand-over of `sessionId` to worker threads (`SessionCorrelationFilter`, `SessionIdThreadLocalAccessor`), auto-configured via `TorgObservabilityAutoConfiguration` (ADR-022). | Spring Web, Spring Boot auto-configuration, Servlet API, SLF4J, Micrometer Tracing, context-propagation. | `logback-classic` or any other logging backend; any `codex*` or `dcis-*` module. |
| **`torg-persistence`** | Read-only connection pool behind the lazy connection proxy of Spring Boot: the post processor `ReadOnlyDataSourcePostProcessor` copies the primary Hikari pool and derives the read-only URL from the primary URL (CloudNativePG service `-r` or `-ro`), auto-configured via `TorgPersistenceAutoConfiguration`; transactions of the use cases decided from the driving port (`UseCaseTransactionAutoConfiguration`, `torg.transactions.use-cases.*`), so that commands read on the primary and queries on the read-only database (ADR-049). | Spring Boot auto-configuration, `spring-jdbc`, `spring-tx`, HikariCP (provided scope), SLF4J. | Any `codex*` or `dcis-*` module; JPA, Liquibase; a connection pool other than Hikari. |
| **`torg-notifications`** | Notification delivery by email and Discord (ADR-055): the framework-free API (`NotificationCommand`, the delivery channel SPI `NotificationChannel`, the port `TemplateRenderer`, the event `UserNotificationRequested` and the SPI `UserContactResolver` for notifications to user profiles by their preferred channel), the asynchronous `NotificationService` with retry, the central `UserNotificationListener`, the templating with JTE as the only engine and Markdown as the shared source, the email channel (`JavaMailSender`), and the Discord channel (bot REST API through `RestClient`, invitations), each in a package of its own, auto-configured via `TorgNotificationsAutoConfiguration`. | `torg-i18n`, Spring Core/Context/Web (`RestClient`), `spring-tx` (transaction synchronisation, package `service`), Spring Boot auto-configuration, `spring-boot-starter-mail` (Jakarta Mail) and `angus-mail` (SMTP reply codes), JTE, `flexmark-java` with `flexmark-ext-tables`, OWASP HTML Sanitizer, Jackson, `io.micrometer:context-propagation`, SLF4J. | Any `codex*` or `dcis-*` module; persistence (JPA, Liquibase); a Discord library; a second template engine; dependencies of the `mail` and `discord` packages on each other or on the `templates` package. |
| **`torg-security`** | Shared user profiles of OIDC users (created at the first OIDC login, core fields and extension fields from `application.yaml`, history, lifecycle with closing, deletion after three years, and retention hold), Keycloak role synchronisation through the one SSO client of the application (closed list of role groups below `kp.sso.role-group-parent`, Keycloak first, compensation), API keys of the profiles in the header `X-API-Key` (keyed digests, prefix per application), field encryption `torg.encryption` (AES-256-GCM, `v1:<key id>:<base64>`), Discord link codes (`/link <code>`), shared JTE profile pages as template source and the REST contract `/api/user-profile`, and the Liquibase changelog of the tables `torg_user_profile*` and `torg_api_key*`, which the schema masters of the Torg Codex and of DCIS include; `TorgSecurityAutoConfiguration`, opt-in below `torg.security`; hexagonal inside (`domain`, `application`, `persistence`, `web`, `api`, `security`), enforced with ArchUnit (ADR-009, ADR-061, ADR-064). | `torg-domain`, `torg-application`, `torg-i18n`, Spring Core/Context/Web/Security, OAuth2 client and resource server, Spring Data JPA, MapStruct, `RestClient`, Liquibase changelog resources; JTE in test scope and as template source only. | Any `codex*` or `dcis-*` module. |
| **`torg-events`** | Asynchronous events between systems and between the replicas of one system (ADR-003): the framework-free contract in the package `api` (`@CloudEventType`, `CloudEventSubject`, `CloudEventAttributes`, the filter SPI `EventFilter`, and the port `EventSender`), the type registry of the classes with `@CloudEventType` in `torg.events.packages`, the CloudEvent mapping in the binary content mode (`ce-*` headers, JSON data with Jackson), the publisher (local Spring events of the own system after the commit, best effort, no outbox), one consumer per subscription `torg.events.subscriptions.<name>` (routing key patterns as the filter list, `EventFilter` beans, delivery modes `group` with a quorum queue and `broadcast` with a stream queue, rejection without requeue for the dead letter queue), the derived Spring Cloud Stream bindings, and the start offset of stream consumers; local Spring events only without the broker (`torg.events.enabled`, profile `messaging`); `TorgEventsAutoConfiguration`. | Spring Core/Context, `spring-tx`, Spring Boot auto-configuration, Spring Cloud Stream with the RabbitMQ binder, Jackson, SLF4J, Micrometer, Spring Security (optional, to clear the `SecurityContext`). | Any `codex*` or `dcis-*` module; persistence (JPA, JDBC, Liquibase); a CloudEvents SDK; declarations of exchanges, queues, or bindings by the application. |
| **`torg-test-support`** | Shared test helpers (`OpenApiContract`, `ResourceBundleCompleteness`) and the tooling of the UI tests (browser fixture, devices, OIDC stand-in, layout rules, screenshots, ADR-058); test scope only. | JUnit 5, AssertJ, test libraries, Playwright for Java, `mock-oauth2-server`. | Use outside test scope; any `codex*` or `dcis-*` module. |
| **`torg-keycloak-theme`** | The Keycloak theme `torganized-play` of the realm of the Torg Codex and DCIS: a login theme on top of `keycloak.v2` (styles and images only) and an email theme on top of `keycloak` with copies of the email templates of Keycloak (Apache License 2.0); built only with the Maven profile `keycloak-theme`, shipped only as the image `quay.io/paladinsinn/torganized-play-keycloak-theme` by the workflow `keycloak-theme-image.yml` (release run of its release component `keycloak-theme`, or by hand for snapshots); its version lives in `keycloak-theme-version.properties`, its Maven version is that of `core-root`; no Maven package, not in the BOM (ADR-048, ADR-063). | Keycloak theme resources (CSS, images, FreeMarker templates, `theme.properties`); JUnit 5, AssertJ, and Jackson in test scope only. | Java main code; protected data; use by any application module; a build in the normal reactor. |
| **`dcis-domain`** | DCIS domain model (operatives, factions with their images and XP accounts, missions, briefings, debriefs, reports, notes to operatives, arbitrations with their arbitration-blocklist, decision points of the campaign, API keys; the personnel file is the list of briefings and reports of an operative) and DCIS rules, domain events with the history of their change (`de.paladinsinn.torg.dcis.domain.event`, ADR-053, ADR-060) (ADR-033, ADR-060, ADR-061, ADR-062). | `torg-domain` (Torg rules kernel), Java SE, Lombok. | `org.springframework.*`, `jakarta.persistence.*`, any `codex*` module. |
| **`dcis-application`** | DCIS driving/driven ports, framework-free use-case services, the central `HistoryRecorder` that writes the history of the domain events (ADR-053), Keycloak integration (`de.paladinsinn.torg.dcis.security`); the user profiles, roles, and API keys come from `torg-security` (ADR-064). | `dcis-domain`, the framework-free packages `domain` and `application.port` of `torg-security`, Spring Security (integration package only). | JPA, `@Transactional`, framework types in `application.port`/`application.service`. |
| **`dcis-data`** | DCIS persistence only: JPA entities, repositories, MapStruct mappers, persistence adapters (`@EnableDcisData`); no changelogs, no data; version of `dcis-root` (ADR-047). | `dcis-domain`, `dcis-application` (ports), Spring Data JPA, MapStruct, `dcis-data-schema` and Liquibase (test scope only). | Security logic, web/UI, Torg Codex persistence, schema changelogs, data loads. |
| **`cen-domain`** | Core Earth News domain model (source objects copied from the DCIS events, articles with their language variants, images, and publication states, notices of source changes, the expiry rule with the decision-point exception, the faction catalogue, the link rules, and the editor scope) (ADR-065). | `torg-domain`, Java SE, Lombok. | `org.springframework.*`, `jakarta.persistence.*`, any `codex*` or `dcis-*` module. |
| **`cen-application`** | Core Earth News driving ports (`*Command`, `*Query`), driven ports (`*PersistencePort`, `DraftTemplates`), framework-free use-case services, and the view models of the public pages and of the editor (ADR-065). | `cen-domain`, Java SE, Lombok, SLF4J. | JPA, Spring, `@Transactional`, any `codex*` or `dcis-*` module. |
| **`cen-data`** | Core Earth News persistence only: JPA entities, repositories, MapStruct mappers, persistence adapters (`@EnableCenData`); no changelogs, no data; version of `cen-root` (ADR-047, ADR-065). | `cen-domain`, `cen-application` (ports), Spring Data JPA, MapStruct, `cen-data-schema` and Liquibase (test scope only). | Security logic, web/UI, event handling, schema changelogs, data loads. |
| **`cen`** | Core Earth News Spring Boot entry point: wiring, the subscription `dcis-events` of `torg-events` with the local event classes of the DCIS events (`cen.events`), the expiry job, the purge of closed user profiles (`cen.profiles`, ADR-064), the security filter chain (public pages, OIDC login of the editors and administrators through `torg-security`, the closed list of the groups `/cen/admin`, `/cen/editor`, and `/cen/editor/<faction-slug>`, CSRF), the draft templates of the resource bundles, and the JTE web UI with the public pages (`cen.web`), the editor pages (`cen.web.editor`), and the admin pages of the system information (`cen.web.admin`, ADR-059) (ADR-065). | `cen-domain`, `cen-application`, `cen-data`, `torg-domain`, `torg-application`, `torg-content`, `torg-i18n`, `torg-observability`, `torg-persistence`, `torg-security`, `torg-events`, Spring Web/Security, JTE, MapStruct, Spring Session / Spring Data Redis (session store of the editors, ADR-027), Apache HttpClient 5 (`httpclient5`, image import of the editors, ADR-042). | Direct database queries bypassing application services/ports; any `codex*`/`torg-codex` or `dcis-*` module; synchronous calls to the DCIS or the Torg Codex; a REST API or API keys. |
| **`<system>-data-schema`** | Schema of a system (`codex`, `dcis`, `cen`) in `torg-data/`: Liquibase schema changelogs, the schema master changelog, the version tag changeset, and the changelog guard tests; the schema image `<system>-data-schema`; release component with a version of its own (ADR-047, ADR-048). | Liquibase changelogs; Liquibase and test libraries in test scope. | Java main code, data loads, use by an application outside test scope. |
| **`<system>-data-test`** | Synthetic test data and the test master changelog of a system in `torg-data/`; checks the scope of its data; also synthetic articles for the tests of the application (`torg-codex`, `dcis`); version of `<system>-root` (its schema is a dependency), never published (ADR-047, ADR-048). | `<system>-data-schema`, Liquibase. | Production data, real personal data, use outside test scope. |
| **`<system>-data-open`** | Open data (not protected intellectual property) in `torg-data/`, its master changelog, its data checks, and the data image `<system>-data-open`, which declares its compatible schema versions in `torg.data.schema-versions`; for the Torg Codex also the credits article, for the DCIS the home article; release component with a version of its own (ADR-045, ADR-047, ADR-048). | `<system>-data-schema`, `<system>-data` and `<system>-application` (data checks), Liquibase. | Protected data. |
| **`<system>-data-closed`** | Protected data, its master changelog, its data checks, and the data image `<system>-data-closed`, built `FROM` the open data image; lives in the private repository `Paladins-Inn/torg-data-closed` (ADR-047). | `<system>-data-schema`, `<system>-data-open`, `<system>-data` and `<system>-application` (data checks), Liquibase. | Use by any module of the public repository. |
| **`dcis`** | DCIS Spring Boot entry point, wiring, security filter chains (OIDC login for the UI, bearer-JWT resource server and API keys of the user profiles in the header `X-API-Key` for the API, ADR-061), multi-tenant (faction) JTE web UI (`dcis.web`) and REST API (`dcis.api`), the wiring of `torg-security` (shared profile pages in the DCIS layout with the DCIS tabs as page fragments, shared REST contract `/api/user-profile`, adapter of the DCIS profile port over the `torg-security` ports, ADR-064), domain event adapter (`dcis.api.events`, synchronous Spring events, ADR-060), published events of the event catalogue (`dcis.api.events.cloud`, sent through `torg-events`, ADR-003), notification adapter (`dcis.notifications`, ADR-055), Discord interactions adapter (`dcis.discord`, `/link <code>`, ADR-038), the adapter of the image import of the faction images over the shared import of `torg-content` (`dcis.api.remote`, ADR-042) (ADR-041, ADR-043). | `dcis-domain`, `dcis-application`, `dcis-data`, `torg-domain`, `torg-application`, `torg-content`, `torg-i18n`, `torg-observability`, `torg-persistence`, `torg-notifications`, `torg-security` (user profiles, roles, API keys, field encryption, Discord link codes, ADR-064), `torg-events` (asynchronous events, ADR-003), Spring Web/Security, Apache HttpClient 5 (`httpclient5`, only as the dependency that enables the shared image import of `torg-content`, ADR-042). | Direct database queries bypassing application services/ports, any `codex*`/`torg-codex` module. |

---

## 2. Core Architectural Principles

### I. Hexagonal Architecture, Domain Modeling & AOP
- **Separate Models:** Domain models and JPA entities MUST be separate classes.
- **Lombok & Equality:** Domain objects SHOULD use Lombok (`@Getter`, `@Builder`, `@AllArgsConstructor`, `@EqualsAndHashCode`, `@ToString`, `@Slf4j`) (ADR-013). JPA entities MUST restrict `@EqualsAndHashCode` to the ID field (`onlyExplicitlyIncluded = true`).
- **Validation:** Bean Validation (`jakarta.validation`) MUST NOT be placed on domain constructors; validate in use cases, domain services, or factory methods.
- **Mapping:** All layer conversions (DTO <-> Domain <-> JPA Entity) MUST use MapStruct with `componentModel = "spring"`, located inside the performing adapter package, never in `codex-domain` (ADR-014).
- **AOP Boundaries:** Cross-cutting concerns (logging, metrics, tenant/security checks) implemented via Spring AOP MUST reside in `codex-application` or `torg-codex` and target port/adapter boundaries. Domain classes MUST remain free of AOP annotations.

### II. Self-Contained Systems, Multi-Tenancy & Asynchronous Communication
- **Decoupled Services:** Services operate as autonomous vertical slices with no shared databases or synchronous runtime coupling (ADR-003).
- **Messaging & Events:** Inter-system communication MUST be asynchronous and event-driven via AMQP (RabbitMQ), as CloudEvents through the core module `torg-events` (ADR-003). In-process module workflows MUST use Spring Events (`ApplicationEventPublisher`, `@EventListener`). Events carry the full state of their object but never credentials, contact data, or session ids; events about user profiles carry only the UUID and the name. The event catalogue `08_concepts/events-catalogue.adoc` lists every event, routing key, and CloudEvent type.
- **Async Context Propagation:** Whenever asynchronous execution (`@Async`, `@EventListener`, RabbitMQ consumers) is introduced, tenant context and Spring Security `GrantedAuthority` context MUST be explicitly propagated (via `TaskDecorator` or message headers) and cleared after execution. Asynchronous workers MUST NEVER run with an unverified or leaked tenant/security context.

### III. Standardized REST APIs & OpenAPI Contracts
- **Contract-First REST:** All synchronous public APIs MUST be classic REST endpoints backed by OpenAPI specs as the single source of truth (ADR-006). GraphQL and full HATEOAS are prohibited.
- **Thin Controllers:** Controllers MUST only handle HTTP mapping, delegate to driving ports/repositories via MapStruct DTOs (summary DTOs for lists, detail DTOs for single items), and avoid business logic.
- **Header Versioning:** URLs MUST stay clean without version numbers. Versioning MUST use HTTP `Accept` / `Content-Type` header content negotiation with IANA PEN `33132`: `application/vnd.1.3.6.1.4.1.33132.1.v<version>+<format>` (ADR-008).
- **Incompatible API changes:** If an API changes incompatibly, the old version MUST remain available for at least 6 months after the new version is released. The old version MUST be clearly marked as deprecated in OpenAPI and in the API response headers. For Core Earth News (CEN), this rule and every other rule about the parallel maintenance of incompatible versions apply only from the release 1.0.0 of `cen-root`; before 1.0.0, CEN maintains no old versions of its interfaces, events, or schema (ADR-065).

### IV. Zero-Downtime Evolutionary Database Migrations
- **Expand-and-Contract:** Breaking schema changes MUST follow 3 separate deployments: `expand` (nullable/default columns) -> `migrate` (backfill) -> `contract` (drop legacy structures) (ADR-004, ADR-011).
- **Single-Deployment Exception:** All 3 phases MAY ship together ONLY if an accepted ADR explicitly confirms no rolling-update requirement, accepts downtime, and orders `contract` changesets strictly after `migrate` changesets in the same changelog (ADR-018).
- **Liquibase Rules:** Schema changesets live in `src/main/resources/db` of `torg-data/codex-data-schema` (Torg Codex) and `torg-data/dcis-data-schema` (DCIS, own database); data changesets live in `<system>-data-open`, `<system>-data-closed`, and, for tests, `<system>-data-test` (ADR-047). Changesets are named `<YYYY-MM-DD>-<seq>-<phase>` (e.g., `2024-06-01-001-expand`). Applied changesets (file, `id`, `author`) are immutable and MUST NEVER be modified. The one-time exception is the schema baseline of the Torg Codex and of DCIS (ADR-047): the old chain is retired with the databases (DCIS has no deployment), the new chain starts on empty databases, and from then on every applied changeset is immutable again. Until the first productive release (1.5.1, 2026-12-17), the databases were rebuilt from empty schemas, so changesets could change, their identity included. That exception is closed: since 1.5.1, every applied changeset is immutable without exception. Core Earth News (CEN) has the same exception until its release 1.0.0: before 1.0.0, CEN needs no expand and contract across deployments, and its changelogs MAY be squashed or changed on the instruction of the project owner without regard to checksums; from 1.0.0, the rules of this section apply to CEN without exception (ADR-065). Every changeset has the author `paladins-inn` (ADR-047).
- **Schema per System:** All database objects of a system, including `DATABASECHANGELOG` and `DATABASECHANGELOGLOCK`, MUST live in a PostgreSQL schema of its own (`codex`, `dcis`, `cen`, `torgen`), never in `public`. Changesets, the baseline SQL, and JPA entities MUST NOT name a schema; the configuration sets it: `LIQUIBASE_DEFAULT_SCHEMA` for the `db-updater`, which also creates the schema, and `spring.datasource.hikari.schema` plus `spring.jpa.properties.hibernate.default_schema` for the applications (ADR-047).
- **Version Labels and Tags:** Every changeset MUST carry the Liquibase label `<module>-<version>` (without `-SNAPSHOT`) of the module that ships it, and the label MUST NOT change later. Every data module ends its changelog with the version tag changeset `<module>-version` (`runOnChange`, `tagDatabase`); release-please keeps its version in `<module>-version.properties` (ADR-047, ADR-048).
- **Runtime Validation:** Application runs with `spring.jpa.hibernate.ddl-auto=validate`; schema changes are applied solely by `db-updater` prior to rollout. Application jars MUST NOT contain `liquibase-core` or `spring.liquibase` properties (ADR-047).

### V. Multi-Tier Security, DRM Censorship & Data Protection
- **Authentication & Authorization:** Identity uses Keycloak OIDC (JWT) alongside external API-key authentication (`codex-application`). Coarse access uses Spring Security RBAC (`Player`, `GM`, `Third Party Systems`, `Orga`, `Judge`, `Admin`); fine-grained resource access uses Keycloak groups per resource, for example `/torg-codex/editors/<codex-id>` (ADR-007, ADR-025). The roles of the Torg Codex are `admin`, `chief-editor`, and `editors/<codex-id>`; editorial roles never grant reader ownership `ROLE_<codex-id>`, and `/admin` and `/api/admin` require an OIDC sign-in or, for `/api/admin`, an API key of a user profile (ADR-025, ADR-064). Applications map only a closed list of full group paths to authorities and compare each path exactly (case-sensitive, without trimming); client roles and other groups grant nothing (ADR-056). Bearer tokens MUST carry the client ID as audience and the claim `typ` `Bearer`. The Torg Codex and the DCIS use no Keycloak Authorization Services (UMA).
- **Single Censoring Mechanism (CRITICAL):**
  - Content rendering MUST censor gated blocks based exclusively on `ROLE_<codex-id>` `GrantedAuthority` entries in the active Spring Security `SecurityContext`, regardless of authentication method (OIDC, API key, or anonymous).
  - Resolving product ownership via principal-type-specific lookups (e.g., checking a custom API-key user object directly) or maintaining parallel ownership services is strictly prohibited.
  - Repositories, entities, controllers, and mappers MUST NOT bypass censoring.
- **Editorial Draft Preview Exception (ADR-025, ADR-026):**
  - Admin UI MAY simulate `ROLE_<codex-id>` ownership strictly in-memory for an already-authorized draft edit session, starting from free-tier permissions and varying only publications referenced in that draft.
  - Simulation MUST use the standard reader censoring and sanitization pipeline (Section VI) and MUST NOT mutate `SecurityContext`, create real authorities, authorize catalog queries, persist simulated state, or leak into URLs/caches.
- **Data Protection:** Sensitive fields at rest MUST use the JPA `AttributeConverter` encryption of `torg-security` (`torg.encryption`, ADR-009, ADR-064). Credentials and contact data (the DriveThruRPG API key of a profile, the Discord ID, and the email address) MUST be stored only encrypted; the secret of an API key and a link code are stored only as keyed digests; no passwords are stored. External IdP identities map to internal UUIDs (user profiles); closed accounts retain data for 3 years unless a retention hold applies; audit logs persist for account lifetimes.

### VI. Deterministic Markdown Pipeline & Template Safety
- **Pipeline Location & Order:** Owned by `codex-domain` (framework-free) and wired via `MarkupConfiguration` (`de.paladinsinn.torg.codex.markup.spring`) in `codex-application` (ADR-010, ADR-016).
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
- **Test Data & Git:** Tests MUST use only synthetic data from `<system>-data-test` or data generated in the test; production data is allowed only in the data checks of `<system>-data-open` and `<system>-data-closed` and in smoke tests during a deployment (ADR-047, concept `testing.adoc`). Synthetic data MUST NOT contain text from protected publications or real personal data. A public repository MUST NOT contain a string longer than 30 characters that comes from protected data. Titles and product identifiers of publications (card decks included) and names that the free tier displays as teasers are public listings and do not count as protected. Real quotes from protected publications stay forbidden. All commits require Git sign-off (`CONTRIBUTING.md`).
- **Full Code Coverage with Tests:** All code must be tested. 100% branch, line and method coverage is required. All tests must pass before merging. Old tests must not be changed without explicit approval. New tests must be added for new code. All tests must be deterministic and not rely on external services or state.
- **Core Module Tests:** Functions of a shared core module (`torg-*`) MUST be tested only in that module. Applications that use it MUST NOT make their tests depend on what it provides, for example the log fields `sessionId`, `traceId`, or `spanId` of `torg-observability` (ADR-022).
- only run the full build with tests at the end to verify the implementation. during runtime concentrate on the respective aggregator module and its dependencies. the full build is only required to verify that the implementation does not break any other module.

---

## 3. Workflow & Quality Gates

1. **ADRs First:** Architectural changes require an accepted ADR in `docs/modules/arc42/pages/09_architecture_decisions` before merging implementation code (ADR-001). Accepted ADRs change in place; each change adds a row to the `Changelog` section of the ADR, and ADRs contain no amendment sections (ADR-001).
2. **Incremental & Buildable:** Every task/commit MUST leave the multi-module Maven reactor compiling and passing `./mvnw clean verify`.
3. **Documentation Sync:** Keep `docs/modules/arc42` aligned with code and ADR changes.
4. **Mandatory ADR Lookup:** The summaries in Section 2 are not a substitute for the ADRs themselves. Before touching module boundaries, security/censoring, persistence/migrations, REST/OpenAPI contracts, or the markup pipeline, the AI agent MUST open and read the full, current text of the relevant ADR(s) under `docs/modules/arc42/pages/09_architecture_decisions/<NNN>_*.adoc` — do not rely solely on this file's paraphrase. If no ADR covers the decision at hand, a new ADR MUST be drafted there (using `_template.adoc`) before implementation proceeds.
5. **Mandatory Concept Compliance:** The concept papers under `docs/modules/arc42/pages/08_concepts/` (see Section 5 index) describe binding, already-decided solution approaches (RBAC/ABAC, data protection, DB migrations, event bus, hexagonal architecture, JTE+Markdown, logging, observability, SCS, WireMock, TORG data/markup parsing) and MUST be read and followed whenever work touches their topic area — the same way as ADRs (Rule 4). Deviating from a concept is NOT a private implementation choice: the AI agent MUST only deviate if there are overriding, clearly stated reasons, MUST present those reasons plus the proposed deviation to the user, and MUST obtain the user's explicit confirmation before implementing it. Absent that confirmation, the concept as documented MUST be followed.
6. **Larger changes on branches:** A larger change (several work packages, a refactoring, or a change across several modules) is developed on a branch of its own; agents use a git worktree. Before the merge, the branch MUST be rebased onto the current `main`, and the full reactor build (`./mvnw clean verify`) and the leak check MUST pass on the rebased branch. The branch is then merged into `main` as one squash commit and deleted afterwards. The type of the squash commit follows Section 7, rule 6. Small changes MAY go to `main` directly.

---

## 4. ADR Index (`docs/modules/arc42/pages/09_architecture_decisions/`)

| ADR | File |
| :-- | :--- |
| 001 | `001_technical-writing-and-adrs.adoc` |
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
| 032 | `032_ownership-filtered-deck-archives.adoc` |
| 033 | `033_dcis-scs-and-torg-core-modules.adoc` |
| 034 | `034_editorial-select-controls-and-preview-tabs.adoc` |
| 035 | `035_catalog-entry-tags.adoc` |
| 036 | `036_reactor-aggregators-and-torg-codex-module.adoc` |
| 037 | `037_per-publication-proprietary-data-loads.adoc` |
| 038 | `038_discord-bot-inbound-adapter.adoc` |
| 039 | `039_shared-spring-boot-application-parent.adoc` |
| 040 | `040_reader-catalog-route-allowlist.adoc` |
| 041 | `041_operative-profile-and-pseudonymization.adoc` |
| 042 | `042_shared-image-function.adoc` |
| 043 | `043_dcis-multi-tenancy-by-faction.adoc` |
| 044 | `044_internationalization-with-resource-bundles.adoc` |
| 045 | `045_file-based-articles.adoc` |
| 046 | `046_gated-assets-as-image-volume.adoc` |
| 047 | `047_data-management.adoc` |
| 048 | `048_release-versioning-with-release-please.adoc` |
| 049 | `049_lazy-connections-and-read-write-routing.adoc` |
| 050 | `050_shared-test-contexts-and-lean-test-containers.adoc` |
| 051 | `051_native-deployment-with-graalvm.adoc` |
| 052 | `052_combined-application-container.adoc` |
| 053 | `053_history-of-dcis-data-objects.adoc` |
| 054 | `054_shared-file-based-articles.adoc` |
| 055 | `055_notification-delivery-by-email-and-discord.adoc` |
| 056 | `056_dcis-user-profiles-and-role-synchronisation.adoc` |
| 057 | `057_sonarqube-cloud-code-analysis.adoc` |
| 058 | `058_automated-ui-tests-with-playwright.adoc` |
| 059 | `059_system-information.adoc` |
| 060 | `060_dcis-arbitrations-and-judge-assignment.adoc` |
| 061 | `061_dcis-api-keys.adoc` |
| 062 | `062_campaign-and-decision-points.adoc` |
| 063 | `063_keycloak-theme.adoc` |
| 064 | `064_shared-user-profiles-and-api-keys.adoc` |
| 065 | `065_core-earth-news.adoc` |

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
| Event catalogue (routing keys, CloudEvent types, payloads, dead letter contract) | `events-catalogue.adoc` |
| Hexagonal architecture | `hexagonal-architecture.adoc` |
| JTE with Markdown | `jte-with-markdown.adoc` |
| Logging policy | `logging-policy.adoc` |
| Multi-tenancy (DCIS) | `multi-tenancy.adoc` |
| Internationalization | `internationalization.adoc` |
| Observability | `observability.adoc` |
| RBAC | `rbac.adoc` |
| Self-contained systems (SCS) | `scs.adoc` |
| Technical writing | `technical-writing.adoc` |
| Testing and test data | `testing.adoc` |
| Release workflow (development push, release build, next development phase) | `release-workflow.adoc` |
| WireMock | `wiremock.adoc` |
| TORG data overview | `torg_data/index.adoc` |
| Markup parser | `torg_data/markup-parser.adoc` |
| Markup syntax | `torg_data/markup-syntax.adoc` |
| Role mapping | `torg_data/role-mapping.adoc` |
| Card decks | `torg_data/card-decks.adoc` |

> This index MUST be kept in sync whenever a concept page is added, renamed, or superseded.
> Per Rule 3.5: these concepts are binding. Deviation requires overriding reasons presented to, and explicitly confirmed by, the user before implementation.


## 6. Agent Handling

1. Use sub agents when appropriate.
2. Subagents MUST be given the full context of this constitution and the relevant ADRs/concepts.
3. Subagents MUST be instructed to follow the same rules as the main agent, including the requirement to obtain explicit user confirmation for any deviation from ADRs or concepts.
4. Subagents MUST not take any decisions that would violate the rules of this constitution or the relevant ADRs/concepts without explicit user confirmation.
5. Subagents MUST report back to the main agent with their findings and recommendations, and the main agent MUST make the final decision on any actions to be taken.

## 7. Versioning

1. This constitution is versioned separately from the codebase. The version number is updated whenever there are changes to the rules or principles outlined in this document.
2. The codebase uses pure semantic versioning for releases. A component keeps its release version until its first release-relevant change (`feat`, `fix`, `perf`, `deps`, `revert`, or a breaking change), then it moves to the next patch `-SNAPSHOT` version. Consumers reference the releases of their dependencies; a snapshot reference is set only on purpose with `versions.yml use-snapshot`, and the dependency MUST then be released first. A release of a dependency moves its consumers to the new release and to `-SNAPSHOT` but releases none of them. release-please derives each release version from the Conventional Commits; the workflow `versions.yml` (`tools/versions/versions.py`) moves the snapshot versions and the references (ADR-048). The Keycloak theme versions itself only. Versions MUST NOT be changed by hand.
3. `torg-parent`, `spring-boot-starter-parent`, `core-root`, `keycloak-theme` (`core-root/torg-keycloak-theme`), `codex-root`, `dcis-root`, `cen-root`, `codex-data-schema`, `codex-data-open`, `dcis-data-schema`, `dcis-data-open`, `cen-data-schema`, and `cen-data-open` are release components with independent versions, tags (`<component>/v<version>`), and releases (ADR-048). `<system>-data-test` has the version of `<system>-root`. `keycloak-theme` uses the release type `java`: its version lives in `keycloak-theme-version.properties` and tags the theme image, its POM keeps the version of `core-root`, it has no BOM, and it is never deployed as a Maven package (ADR-063). Each component has a BOM with only the versions of its own modules (`torg-core-bom`, `codex-bom`, `dcis-bom`, `cen-bom`), except the data components: they have no BOM, and their consumers use the version properties `<component>.version`, which `versions.yml` moves; a schema consumer references a fixed schema release and moves only when a new schema release lies outside the range of the current and the next minor version, which is also the range `torg.data.schema-versions` of the data images (ADR-047). The root POM `torg-root` and the data aggregator `torg-data` only aggregate; they are never released or published. Every release component published as a Maven package sets `torg.deploy.skip.<component>` and `maven.deploy.skip=${torg.deploy.skip.<component>}`. `torg-parent` (libraries, `torg-data-closed`) and `spring-boot-starter-parent` (applications) MUST build alike apart from the Spring Boot parts.
4. release-please writes the changelog of each release component from the Conventional Commits (ADR-048). The changelog of `torg-parent/`, `spring-boot-starter-parent/`, `core-root/`, `core-root/torg-keycloak-theme/`, and the data components below `torg-data/` is the `CHANGELOG.md` in the directory of the component. The changelog of `codex-root/`, `dcis-root/`, and `cen-root/` is the article `articles/changelog.md` of the application (`torg-codex/src/main/resources/articles/changelog.md`, `dcis/src/main/resources/articles/changelog.md`, `cen/src/main/resources/articles/changelog.md`; `changelog-path` in `release-please-config.json`). These changelogs MUST NOT be edited by hand; the entries up to the first automated release stay as written. A change of the Spring Boot version is a commit of type `deps` that names the version.
5. The applications show their changelog article at `/articles/changelog` and link it in the footer (ADR-054). A change of `torg-codex`, `codex-data`, or `dcis` needs no manual changelog entry; a new application with a changelog, such as Torgen, sets `changelog-path` the same way.
6. Use Conventional Commits for commit messages to ensure consistency and clarity in the changelog. Each commit message should follow the format: `<type>(<scope>): <description>`, where `<type>` is one of `feat`, `fix`, `perf`, `deps`, `revert`, `chore`, `docs`, `style`, `refactor`, `test`, `build`, or `ci`. Only a change of the behaviour of the software triggers a release: a new feature (`feat`), a bug fix (`fix`), a performance change (`perf`), a dependency update of the shipped software (`deps`), a revert of such a change (`revert`), and every incompatible change. Internal changes that users do not notice use `chore`, `docs`, `style`, `refactor`, `test`, `build`, or `ci` and trigger no release (ADR-048). The `<scope>` is optional and can be used to indicate the area of the codebase affected by the change (e.g. dcis, codex, core). The `<description>` should be a brief summary of the change made.

## 8. Language

This section summarises the writing standard for technical documentation. The concept `docs/modules/arc42/pages/08_concepts/technical-writing.adoc` and ADR-001 (`docs/modules/arc42/pages/09_architecture_decisions/001_technical-writing-and-adrs.adoc`) define it in full. They decide every question that this section leaves open or unclear.

1. **Scope:** English technical documentation MUST follow the concept: the arc42 pages including ADRs and concepts, the user documentation, `README.md`, `CONTRIBUTING.md`, `SECURITY.md`, this constitution, the module and reader changelogs, and the `summary` and `description` texts of the OpenAPI contracts. Javadoc, code comments, commit messages, and pull request descriptions SHOULD follow it. The rules apply to new and changed text.
2. **British English:** Write British English (en-GB), like the UI texts (ADR-044). Always use the serial (Oxford) comma: "A, B, and C". Names and terms taken from code keep their spelling, for example `catalog`.
3. **Words:** Choose short, common words: "use", not "utilise"; "before", not "prior to"; "A, B, or both", not "and/or". Do not claim more than a mechanism does.
4. **Terms:** Use one term for one thing, and give each term one meaning. Write names from code, configuration, and the UI exactly as they appear, and code names in monospace. Explain an abbreviation at its first use unless it is well known, such as API, HTTP, or JSON.
5. **Sentences:** Write one statement in each sentence. Aim for an average of 20 words or fewer, and split sentences that are longer than 30 words. Use active voice when the actor matters, commands for instructions, no more than three nouns in a row, and pronouns that cannot be misread.
6. **Requirements:** Write the requirement keywords of BCP 14 (RFC 2119, RFC 8174) in capitals: MUST, MUST NOT, SHOULD, SHOULD NOT, and MAY. Make each requirement specific enough for a reviewer to check it.
7. **Lists and instructions:** Give all items of a list the same form. Use numbered lists for steps and sequences, with one action in each step, in the order of execution. Write UI labels in bold as the UI shows them, and placeholders as `<name>`.
8. **Numbers and dates:** Write counts from zero to nine in words, and values from code as numerals in monospace. Put a space between a value and its unit. Write dates as `YYYY-MM-DD` (ISO 8601), and times in UTC or with an offset.
9. **Structure and references:** Write headings as short noun phrases in title case, and emphasise with bold only. Start each page with a short introduction. Link instead of copying text, and cite external sources only through the attributes of the shared bibliography. Wrap AsciiDoc source at about 120 characters, and place `include::partial$config.adoc[]` directly below the page title.
10. **Commits:** Documentation changes, including style-only fixes, use the Conventional Commits type `docs`.

**Version**: 3.52.0 | **Base Ratified**: 2026-08-15 | **Last Amended**: 2026-12-27
