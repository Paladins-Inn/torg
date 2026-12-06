# Implementation Plan: Admin Catalog Editor

**Branch**: `010-admin-catalog-editor` | **Date**: 2026-11-29 | **Spec**: [spec.md](spec.md)

**Input**: `/specs/010-admin-catalog-editor/spec.md`

## Summary

Add a dedicated editorial workspace and a versioned REST API for all 17 catalog categories. Both surfaces expose full source only for editable records and share authorization, draft validation, and write operations. The admin browser UI alone renders draft previews, including switchable simulated publication ownership and positive/negated DRM marker controls in US5. The reader surface and API retain existing sign-in, product ownership, censoring, and navigation behavior.

## Technical Context

| Area | Design |
|---|---|
| Language / build | Java 25; existing four-module Maven reactor and wrapper. |
| Dependencies | Spring Boot MVC, standard Spring Security OAuth2 Client and Resource Server, Keycloak OIDC/UMA, JTE, Bootstrap, htmx, MapStruct. EasyMDE from a pinned, local WebJar; Bootstrap toolbar and a server-rendered JTE preview refreshed by htmx (see [ADR-026](../../docs/modules/arc42/pages/09_architecture_decisions/026_editorial-markdown-editor.adoc)). Flexmark and OWASP Java HTML Sanitizer in the shared server rendering pipeline. |
| Storage | PostgreSQL and existing catalog entities and joins. Add revision and stable slug seed storage, local editorial identity mapping (unique, unencrypted `issuer`/`subject`), and transactional metadata-only audit via additive Liquibase changes. |
| Testing | Test-first JUnit/AssertJ/Mockito, ArchUnit, OpenAPI request/response validation, WireMock identity protocol tests, Testcontainers PostgreSQL under Failsafe for new integration tests, and existing Chrome/Chromium browser tooling. |
| Platform / scope | Existing server-rendered web service, desktop authoring and native form fallback. `/admin` browser; `/api/admin` API; 14 product-bound and 3 public-reference categories; four named collection types. No delete, bulk import, account administration, or approval workflow. |
| Performance | Server-side pagination (default 25, max 100), with authorization before slicing or counting. Evaluate role claims from unexpired credentials and resolve effective UMA scopes once per operation, not per row. Recheck stored and proposed scope before writes. Manual target: four of five editors complete the specified correction unaided in under three minutes. |

## Constitution Check

| Principle | Pre-research decision and post-design result |
|---|---|
| I. Hexagonal boundaries | Pass by design. Framework-free policy and ports; gated product reads remain inside `RestrictedCatalogQuery`. JPA and generated REST DTOs stay in adapters; MapStruct where models cross adapters. |
| II. Self-contained systems | Pass. Browser controllers call the same application use cases directly, not the REST endpoint. Reuse the prescribed IdP integration; no new content service or messaging workflow. |
| III. REST/OpenAPI | Pass. Separate [OpenAPI contract](contracts/admin-catalog.openapi.yaml), negotiated v1 media type, no reader contract change. |
| IV. Data evolution | Pass by design. Additive defaults/nullable expansions and explicit backfills as needed, immutable existing changesets, db-updater before application rollouts. Append released changeset identities and update the changelog manifest; no contract-phase drops. |
| V. Security and DRM | Pass by design under constitution 3.2.0. [ADR-025](../../docs/modules/arc42/pages/09_architecture_decisions/025_editorial-catalog-access.adoc) keeps editorial access within the restricted query, using `ROLE_CHIEF_EDITOR` or exact publication authorities with the applicable UMA scopes. [ADR-026](../../docs/modules/arc42/pages/09_architecture_decisions/026_editorial-markdown-editor.adoc) applies only to browser rendering of authorized drafts. The reader's `ProductOwnershipResolver` stays the sole real ownership source. Protect local identity with an ADR-009 JPA converter, and enforce post-closure retention and audit lifetime. IdP role assignments are not stored or retained by the application. |
| VI. Safe deterministic markup | **Prerequisite gate.** Baseline `MarkdownProcessor` uses CommonMark and `TorgMarkupService` does not apply the required final sanitizer. Before accepting interactive writes, align the shared pipeline with ADR-010 and prove reader rendering/DRM parity. EasyMDE edits inert source; only the sanitized server-rendered JTE fragment displays the draft. |
| VII. Observability | Pass by design. Transactional restricted audit; ECS logs and low-cardinality results only, no source, credentials, or subjects in operational logs. |
| VIII. Test-first | Pass as a plan; no build gate claimed yet. Public/synthetic fixtures, production filter-chain coverage, differential DRM and browser round-trip tests, full reactor before merge. |

**Post-design decision**: Constitution 3.2.0 resolves C1 by explicitly allowing the draft-only browser simulation in ADR-025/026. Do not extend it to API rendering or reader authorization. Markup baseline alignment remains a prerequisite for editorial writes, and implementation conformance remains to be verified before merge.

## Delivery sequence

1. Establish reader/markup characterization; align the shared renderer and add sanitization before either admin surface accepts writes. Verify the issuer, audience, role mappings, credential lifetime and Keycloak publication scopes against ADR-025.
2. Add the protected editorial query capability, shared scope policy, transactional write/audit foundation and local identity lifecycle. Prove browser/API isolation and fail-closed authorization before exposing editorial data.
3. Deliver US1 as a secure edit slice for one existing product-bound entry: formatting controls, free-tier browser preview, API draft validation without rendering, and revision-checked save. Preserve existing DRM markup and enforce its scope from this slice onward. Then cover all 17 categories, publication creation, and collection membership changes.
4. Prove browser/API authorization and validation parity, then add guided marker insertion and browser ownership switching in US5. Verify the two simulated variants against actual reader responses, run the manual usability scenario, and verify the protected audit and the account lifecycle jobs (`--torg.codex.job=<name>`, runnable as a Kubernetes CronJob). Regenerate the task breakdown with `/skill:speckit-tasks`.

## Project Structure

### Documentation (this feature)

```text
specs/010-admin-catalog-editor/
  spec.md
  plan.md
  research.md
  data-model.md
  contracts/admin-catalog.openapi.yaml
  contracts/editorial-behavior.md
  quickstart.md
docs/modules/arc42/pages/09_architecture_decisions/025_editorial-catalog-access.adoc
docs/modules/arc42/pages/09_architecture_decisions/026_editorial-markdown-editor.adoc
```

### Source Code (planned)

```text
torg-codex-domain/src/main/java/de/paladinsinn/torg/codex/domain/
  catalog/ and markup/                          # scope/identity rules, shared parsing/rendering
torg-codex-application/src/main/java/
  de/paladinsinn/torg/codex/application/         # protected queries and transactional use cases/ports
  de/paladinsinn/security/                      # Spring/Keycloak permission and identity integration
torg-codex-data/src/main/
  java/de/paladinsinn/torg/codex/data/           # write adapters, entity updates, audit
  resources/db/                                 # additive Liquibase changesets
torg-codex/src/main/
  java/de/paladinsinn/torg/codex/web/admin/      # browser MVC, view/form mapping, adapter wiring
  java/de/paladinsinn/torg/codex/api/admin/      # REST controllers and DTO mapping
  java/de/paladinsinn/torg/codex/operations/     # --torg.codex.job runner and account lifecycle jobs
  jte/admin/ and resources/static/themes/admin/ # editorial forms and local assets
```

**Structure decision**: No new Maven module or reader-path bypass. Keep permissions, source access, and write validation out of controllers; keep identity-provider access out of persistence. Add Failsafe coverage for new web integration tests without renaming existing suites.
