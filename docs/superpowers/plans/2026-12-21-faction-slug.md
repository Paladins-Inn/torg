# Faction as Data Object with Slug Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Factions become a complete DCIS data object (domain, table, use cases, REST API, JTE pages) that the API
addresses by UUID or by slug on the same path `/api/faction/{id|slug}`.

**Architecture:** Hexagonal like the operatives: `dcis-domain` model and rules, `dcis-application` ports and
`FactionService`, `dcis-data` JPA adapter, `dcis` controllers and JTE pages. Two controller methods per verb are told
apart by regular expressions in the path variable. `CatalogReferencePort.factions()` reads the table.

**Tech Stack:** Java, Spring Boot (MVC, Security, Data JPA), MapStruct, Liquibase, JTE, JUnit 5, AssertJ, Mockito,
Testcontainers PostgreSQL, WireMock.

**Spec:** `docs/superpowers/specs/2026-12-21-faction-slug-design.md`

## Global Constraints

* Worktree `.claude/worktrees/faction-slug`, branch `feat/faction-slug`; rebase onto `main`, full
  `./mvnw clean verify` and the leak check before the squash merge. Until then, build only the touched aggregator
  (`dcis-root`) and its dependencies.
* Module rules of CLAUDE.md section 1; mappers with `componentModel = "spring"` inside the adapter package; no AOP or
  Spring in `dcis-domain`; `dcis-application` services framework-free; `@Transactional` only in the persistence adapter.
* Changeset `2026-12-21-003-expand`, author `paladins-inn`, label `dcis-data-schema-2.0.1`, no schema name in
  changesets or entities; applied changesets are immutable (ADR-047). No data in `dcis-data-schema`.
* DCIS is unreleased (2.0.1-SNAPSHOT): no `!` markers, no compatibility shims.
* SPDX header in every new file. British English in documentation, Oxford comma. Conventional Commits in English,
  sign-off, one commit per finished task, `Co-Authored-By` trailer as the session instructs.
* Media type `application/vnd.1.3.6.1.4.1.33132.1.v1+json`. 100 % line, branch, and method coverage of new code.
  Existing tests are adapted within their purpose, never deleted. Synthetic test data only.
* Slug rule `(?![0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$)[a-z][a-z0-9-]{1,62}`; UUID pattern for
  the id variable is the strict 8-4-4-4-12 hexadecimal form.
* Seed (user's text, verbatim): slug `delphi-council`, name `Delphi Council`, description
  `The Delphi Council is a Core-Earth organization. It organizes the resistance against the invaders.`
  **Placement is my call:** ADR-047 forbids data loads in `dcis-data-schema`, so the seed is a changeset of
  `dcis-data-open` (production) and `dcis-data-test` (tests), not of the schema module as the spec text says.

## Review Focus

* A UUID that begins with a letter (`a3f1…`) reaches the UUID method, never the slug method, for GET, PUT, and DELETE.
* A slug that has the UUID shape, one of 1 or 64 characters, one with upper case, or one that starts with a digit is
  rejected at creation with 400.
* Creating a slug of a soft-deleted faction answers 409; a deleted faction answers 404 on every read and write.
* Delete of a faction with active operatives answers 409 and leaves the faction listed.
* `PUT` with a different slug in the body does not change the slug.
* An anonymous caller, a player, a handler, and a judge cannot create, change, or delete (401 or 403); `Orga` and
  `Admin` can; reading stays anonymous.
* The sidebar select box and `FactionSelection` use factions from the table; a faction deleted while selected in a
  session falls back to the default faction.

---

### Task 1: Domain model and rules

**Files:**
* Create: `dcis-root/dcis-domain/src/main/java/de/paladinsinn/torg/dcis/domain/model/{Faction,FactionSlug,FactionNamingPolicy}.java`
* Test: `dcis-root/dcis-domain/src/test/java/de/paladinsinn/torg/dcis/domain/model/{FactionTest,FactionSlugTest,FactionNamingPolicyTest}.java`

**Interfaces:**
* Produces: `Faction` (Lombok `@Builder(toBuilder = true)`, fields `UUID id`, `String slug`, `String name`,
  `String description`, `Instant created`, `Instant modified`, `Instant deleted`; `isDeleted()`; static
  `newFor(String slug, String name, String description, Clock clock)`; `withDetails(name, description, Clock)`;
  `delete(Clock)`), `FactionSlug` (`String PATTERN`, `String UUID_PATTERN`, `boolean isValid(String)`),
  `FactionNamingPolicy.violationsOf(Faction): List<Violation>` (slug rule, name 1..100, description max 5000; codes as
  constants on `Violation`).

- [ ] **Step 1:** Write failing tests with the Review Focus slug cases (valid: `delphi-council`, `a1`; invalid: UUID shape
  starting with `a`, `1abc`, `A-b`, 1 and 64 characters, `-x`) and the lifecycle (`delete` sets `deleted`, details
  never change the slug).
- [ ] **Step 2:** Run `./mvnw -pl dcis-root/dcis-domain test`; expect compile failure or FAIL.
- [ ] **Step 3:** Implement the three classes following `Operative` and `OperativeNamingPolicy` (read both first).
- [ ] **Step 4:** Run the module tests; expect PASS with full coverage of the new classes.
- [ ] **Step 5:** Commit `feat(dcis): add the faction model and the slug rule`.

### Task 2: Schema, seed, and test data

**Files:**
* Create: `torg-data/dcis-data-schema/src/main/resources/db/changelog/2026-12-21-003-expand.yaml`
* Modify: `torg-data/dcis-data-schema/.../dcis-schema.changelog-master.yaml` (include before the version tag)
* Create the **open data import** (the free layer of the data images, ADR-047): changeset file
  `torg-data/dcis-data-open/src/main/resources/db/changelog/2026-12-21-001-migrate.yaml` (id
  `2026-12-21-001-migrate`, author `paladins-inn`, label `dcis-data-open-<version>`) with `loadData` of
  `db/load/open/dcis_faction.csv` (one row `delphi-council`, a fixed UUID, text from Global Constraints; model: the
  `loadData` changesets and CSVs of `codex-data-open`). Include it in `dcis-open.changelog-master.yaml` after the schema
  and before the version tag, and update that master's header comment, which says DCIS has no open data yet.
* Create the **test data import**: `torg-data/dcis-data-test/src/main/resources/db/load/dcis-test-factions.yaml` with
  `delphi-council` and the invented `other-faction` (synthetic text), included in `dcis-test.changelog-master.yaml`
  **before** `dcis-test-operatives.yaml`, because the operatives name their faction.
* Modify: the guard fixtures `liquibase-changelog-manifest.sha256` and `liquibase-changeset-identities.txt` of the
  schema, open, and test modules, exactly as the guard tests demand.

**Interfaces:**
* Produces: table `dcis_faction` (`id uuid pk`, `version int default 0 not null`, `created`, `modified`, `deleted`
  timestamptz, `slug varchar(63) not null` unique with `CHECK (slug ~ '<Slug rule>')`, `name varchar(100) not null`,
  `description varchar(5000)`), remarks on table and columns like the other tables.

- [ ] **Step 1:** Extend `DcisMigrationIT` (schema module) with a test that inserts a row with a bad slug (UUID shape,
  upper case) and expects a constraint violation, and one with a good slug that succeeds.
- [ ] **Step 2:** Run it (`./mvnw -pl torg-data/dcis-data-schema verify`); expect FAIL.
- [ ] **Step 3:** Write the expand changeset and the master include; write the open data import and the test data
  import (verbatim seed text from Global Constraints); extend `OpenMasterIT`, `OpenDataScopeTest`,
  `SyntheticDataMasterIT`, and `TestDataScopeTest` so each asserts the faction rows; regenerate the guard fixtures with the procedure the guard tests describe.
- [ ] **Step 4:** Run `./mvnw -pl torg-data/dcis-data-schema,torg-data/dcis-data-open,torg-data/dcis-data-test verify`;
  expect PASS, including `SyntheticDataMasterIT` and `OpenMasterIT`.
- [ ] **Step 5:** Commit `feat(dcis): add the table of the factions and the faction data`.

### Task 3: Persistence adapter

**Files:**
* Create in `dcis-root/dcis-data/src/main/java/de/paladinsinn/torg/dcis/data/`: `model/Faction.java` (entity, equality
  on id only), `repository/FactionRepository.java`, `mapper/FactionEntityMapper.java`,
  `adapter/out/persistence/JpaFactionPersistenceAdapter.java`
* Create: `dcis-application/.../port/out/FactionPersistencePort.java`
* Test: matching `*Test` classes next to the operative tests (`JpaOperativePersistenceAdapterTest` is the model).

**Interfaces:**
* Produces `FactionPersistencePort`: `Optional<Faction> findById(UUID)`, `Optional<Faction> findBySlug(String)`
  (both include deleted ones), `List<Faction> findAllActive()`, `Page<Faction> findAllActive(PageRequest)`,
  `boolean slugExists(String)` (deleted included), `long countActiveOperatives(String slug)`,
  `Faction save(Faction, HistoryEntry)` (writes object and history entry in one `@Transactional` call like
  `JpaOperativePersistenceAdapter.save`).

- [ ] **Step 1:** Write adapter tests with mocked repository and mapper: save writes entry and object together; slug
  lookup; active listing excludes deleted; counting delegates to the operative repository.
- [ ] **Step 2:** Run `./mvnw -pl dcis-root/dcis-data -am test`; expect FAIL.
- [ ] **Step 3:** Implement entity, repository, mapper, adapter; register the adapter as bean in
  `OperativeConfiguration` (rename the class to `DcisConfiguration` only if that stays a one-line change; otherwise add
  `FactionConfiguration` beside it) so `@Transactional` is proxied.
- [ ] **Step 4:** Run the module tests; expect PASS with full coverage.
- [ ] **Step 5:** Commit `feat(dcis): persist the factions`.

### Task 4: Use cases and catalog

**Files:**
* Create in `dcis-application/.../port/in/`: `FactionQuery.java`, `FactionCommand.java`, `FactionNotFoundException.java`,
  `FactionSlugTakenException.java`, `FactionInUseException.java`, `InvalidFactionException.java`
* Create: `dcis-application/.../service/FactionService.java`
* Modify: `HistoryOwner` (add `of(Faction)` with the creating caller as controller), `CatalogReferencePort` stays, new
  implementation `PersistedCatalogReferenceAdapter` replaces `ConfiguredCatalogReferenceAdapter` for factions (cosms stay
  configured; `default-faction` stays a property); remove `dcis.catalog.factions` from `application.yaml`.
* Test: `FactionServiceTest`, exception tests, adapter test.

**Interfaces:**
* Produces `FactionQuery`: `Optional<Faction> findById(UUID)`, `Optional<Faction> findBySlug(String)` (active only),
  `Page<Faction> list(PageRequest)`. `FactionCommand`: `Faction create(Faction, OperativeCaller)`,
  `Faction update(UUID id, String name, String description, String historyEntry, OperativeCaller)`,
  `Faction updateBySlug(String slug, …)`, `void delete(UUID id, OperativeCaller)`, `void deleteBySlug(String, caller)`.
  The by-id and by-slug variants resolve the faction and call one private method; the controller picks the variant.
* Rules: create/update/delete need `caller.isPrivileged()` (`ORGA`, `ADMIN`), else `OperativeAccessDeniedException`
  (reuse); invalid data → `InvalidFactionException` (violations from `FactionNamingPolicy` and
  `history.violationsOf`); taken slug → `FactionSlugTakenException`; delete with active operatives →
  `FactionInUseException`; history entries via `HistoryService.entryFor(HistoryOwner.of(faction), action, text, caller)`.

- [ ] **Step 1:** Write `FactionServiceTest` (Mockito) for every rule above and every Review Focus line that is a
  service rule (409 taken incl. deleted, 409 in use, slug never changes on update, deleted → not found).
- [ ] **Step 2:** Run `./mvnw -pl dcis-root/dcis-application -am test`; expect FAIL.
- [ ] **Step 3:** Implement the ports, exceptions, service, and the catalog adapter; update every existing test and the
  properties that set `dcis.catalog.factions` (for example `OperativesApiContractIT`) so the factions come from the
  table, within the purpose of each test.
- [ ] **Step 4:** Run `./mvnw -pl dcis-root/dcis-application -am test`; expect PASS.
- [ ] **Step 5:** Commit `feat(dcis): add the faction use cases and read the catalog from the table`.

### Task 5: REST API, contract, and WireMock identity provider

**Files:**
* Create in `dcis-root/dcis/src/main/java/de/paladinsinn/torg/dcis/api/`: `controller/FactionApiController.java`,
  `dto/{FactionSummaryDto,FactionDetailDto,FactionPageDto,FactionWriteDto}.java`, `mapper/FactionApiMapper.java`
* Modify: `ApiExceptionHandler` (404, 409, 400 mappings), `DcisSecurityConfig` (`/api/faction`, `/api/faction/*` in
  `PUBLIC_API_READS` for GET; POST, PUT, DELETE need `ORGA` or `ADMIN` like the operative writes),
  `CatalogReferenceApiController` (`/api/factions` reads the table).
* Create: `dcis/src/test/resources/contracts/factions-api.openapi.yaml`, `FactionsApiContractIT`,
  `FactionApiPathBindingTest`, `FactionApiIdentityIT` with declarative WireMock stubs
  `dcis/src/test/resources/mappings/*.json` and `__files/*` (JWKS and token fixtures; model: `DcisApiAudienceIT`,
  ADR-012).

**Interfaces:**
* Consumes: `FactionQuery`, `FactionCommand` (Task 4), `FactionSlug.PATTERN` and `UUID_PATTERN` (Task 1).
* Produces: `GET/POST /api/faction`; `GET/PUT/DELETE /api/faction/{id:UUID_PATTERN}` and
  `/api/faction/{slug:PATTERN}` as separate methods (`get`/`getBySlug`, `update`/`updateBySlug`,
  `delete`/`deleteBySlug`); `POST` answers 201 with `Location: /api/faction/<slug>`. DTO `FactionDetailDto(UUID id,
  String slug, String name, String description, Instant created, Instant modified)`; list DTO `FactionSummaryDto(slug,
  name)`. Names are translated through the catalog bundle key `faction.<slug>` with the table name as fallback.

- [ ] **Step 1:** Write `FactionApiPathBindingTest` (MockMvc, mocked ports): 200 for 100 random UUIDs including ones that
  start with `a`-`f` (the id method gets them), 200 for `delphi-council`, no `Ambiguous handler methods`; first check
  whether `PathPatternParser` accepts `{8}` in the pattern, else write the quantifiers out or use a `RequestCondition`.
- [ ] **Step 2:** Run it; expect FAIL. Then write `FactionsApiContractIT` (CRUD, 400, 404, 409, anonymous read,
  anonymous and player writes denied, `Orga` allowed) against the new contract, and `FactionApiIdentityIT` with the
  declarative WireMock mappings for `Orga`, `Admin`, `Handler`, and `Judge` tokens.
- [ ] **Step 3:** Implement controller, DTOs, mapper, handler mappings, security rules, and the OpenAPI contract.
- [ ] **Step 4:** Run `./mvnw -pl dcis-root/dcis -am verify`; expect PASS (Docker needed for the `*IT` classes).
- [ ] **Step 5:** Commit `feat(dcis): add the faction REST API`.

### Task 6: JTE pages

**Files:**
* Create: `dcis/src/main/jte/dcis/pages/faction-{list,detail,form}.jte`, `web/FactionPagesController.java`,
  `web/model/FactionFormInput.java`; extend `DcisViewMapper` and `Frame` with the faction views and URLs.
* Modify: `layout/sidebar.jte` (menu **Factions**: list for everybody, **New faction** for `Orga` and `Admin`),
  `i18n/messages{,_de,_es,_fr}.properties` and `catalog*.properties`, `OperativePagesExceptionHandler` (or its own
  handler) for the faction exceptions.
* Test: `FactionWebIT`, `FactionViewMapperTest`; extend `I18nBundlesTest` expectations if it counts keys.

**Interfaces:**
* Consumes: `FactionQuery`, `FactionCommand`, `Frame`, `DcisViewMapper` patterns of the operative pages.
* Produces: `GET /factions` (list, public, HTMX result fragment like the operatives), `GET /factions/{slug}` and
  `GET /factions/{id}` as separate methods (same regex rule), `GET/POST /factions/new` and
  `GET/POST /factions/{id|slug}/edit` (privileged), `POST /factions/{id|slug}/delete` with the confirm modal. The detail
  page shows the history fragment (`fragments/history.jte`) for owner type `FACTION`.

- [ ] **Step 1:** Write `FactionWebIT` (anonymous list and detail; `Orga` creates, edits, deletes; player gets 403; delete
  of a faction in use shows the error; selected faction in session deleted falls back to the default) and the
  `FactionViewMapperTest`.
- [ ] **Step 2:** Run it; expect FAIL.
- [ ] **Step 3:** Implement controller, templates, mapper, sidebar entries, and all four language bundles (no missing
  keys; HTML escaping through JTE only, no raw HTML).
- [ ] **Step 4:** Run `./mvnw -pl dcis-root/dcis -am verify`; expect PASS.
- [ ] **Step 5:** Commit `feat(dcis): add the faction pages`.

### Task 7: Documentation (parallel to Tasks 5 and 6, no builds)

**Files:** ADR-043 and ADR-053 (change in place, one row each in the `Changelog` table, no amendment sections), the
arc42 data-object page of the faction (`_data-objects-*.adoc` family; follow the sibling pages, `_include.adoc`,
`_nav.adoc`, indices in `CLAUDE.md` if a page is added), the user documentation of the DCIS API and UI (factions
endpoint, slug rule, roles, delete rule), the OpenAPI description, `dcis-root/CHANGELOG.md` is not edited (release-please).

- [ ] **Step 1:** Edit the ADRs and pages; follow section 8 of CLAUDE.md (British English, Oxford comma, short sentences).
- [ ] **Step 2:** Run the docs link and structure checks the repository has (`docs/` build or the check named in the
  repository's `CONTRIBUTING.md`); expect no broken includes.
- [ ] **Step 3:** Commit `docs(dcis): document the factions and the slug`.

### Task 8: Final verification and handover

- [ ] **Step 1:** Rebase `feat/faction-slug` onto `main`.
- [ ] **Step 2:** Run `./mvnw clean verify` for the whole reactor and the leak check (`torg-data-closed` `leak_check.py`);
  expect BUILD SUCCESS, 100 % coverage of new code, no `@Disabled` test added.
- [ ] **Step 3:** Report to the user; the squash merge into `main` only after the user's go (type `feat(dcis)`).
