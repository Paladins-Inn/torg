# Implementation Plan: Publication Tiles with Ownership Markers

**Branch**: `011-publication-ownership-tiles` (planned; current checkout: `010-admin-catalog-editor`) | **Date**: 2026-12-05 | **Spec**: [spec.md](spec.md)

**Input**: Replace the publication table with homepage-style tiles, mark effective reader ownership, and include all known publications on the homepage. Editorial edit-right markers are explicitly excluded.

## Summary

Render `/publications` results as responsive publication tiles while retaining its current filtering, sort choices, result state, and full-page/HTMX behavior. Reuse the existing publication thumbnail and card semantics, add a text-only-when-owned marker, and update the homepage to show every known publication in its existing default order. Keep library progress and access-control behavior unchanged; no REST or persistence contract changes are needed.

## Technical Context

**Language/Version**: Java 25

**Primary Dependencies**: Spring Boot, Spring MVC/Security, JTE, HTMX, Bootstrap 5, Maven multi-module reactor

**Storage**: Existing PostgreSQL/JPA catalog; this feature adds no stored data

**Testing**: JUnit 5, AssertJ, Mockito, Spring MockMvc; Testcontainers-backed application tests where required

**Target Platform**: Server-rendered responsive web pages

**Project Type**: Four-module Maven web application; implementation is in the `torg-codex` reader UI with existing application/domain queries

**Performance Goals**: No additional external calls or catalog browse-counter increments for the homepage; keep thumbnail loading lazy and fallback non-blocking

**Constraints**: Preserve reader ownership resolution, censorship/access restrictions, publication list query state and order, other categories' table UI, and current thumbnail behavior. No public REST/OpenAPI or database changes. Do not bridge the separate editorial security context into reader pages.

**Scale/Scope**: The `/publications` category and homepage only; all other catalog categories and administrative pages are unchanged

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle / constraint | Gate | Plan |
|---|---|---|
| I. Hexagonal architecture | PASS | Keep catalog ownership computation in existing application/use-case boundaries and page presentation in the `torg-codex` web adapter. Add no framework dependencies to domain modules. |
| II. Self-contained systems | PASS | No new synchronous inter-system or external service integration. |
| III. REST/OpenAPI | PASS | No REST API changes; the affected surfaces are server-rendered JTE reader pages. |
| IV. Database evolution | PASS | No schema or migration changes. |
| V. Security, DRM, and data protection | PASS | Reuse the existing effective ownership path (`CallerProductsPort` / `ProductOwnershipResolver`); a tile or marker never grants access. Editorial permissions remain isolated and are not displayed. |
| VI. Template safety | PASS | Continue escaped JTE output and the existing publication thumbnail fragment and fallback behavior. |
| VII. Observability | PASS | No new runtime operations or metrics are required. |
| VIII. Test-first | PASS | Add/adjust focused rendering and controller tests for owned/unowned tiles, ordering, empty states, sorting, and HTMX behavior. |

No constitution violations or architecture-level decisions are identified; an ADR is not required.

## Project Structure

### Documentation (this feature)

```text
specs/011-publication-ownership-tiles/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
└── contracts/
    └── publication-tiles.md
```

### Source Code (repository root)

```text
torg-codex-application/src/main/java/de/paladinsinn/torg/codex/application/
├── port/in/CodexHomeOverview.java
└── service/CodexOverviewService.java
torg-codex/src/main/java/de/paladinsinn/torg/codex/web/codex/
├── CodexCatalogController.java
├── mapper/CodexViewMapper.java
└── model/
    ├── HomeViewModel.java
    └── TableViewModel.java
torg-codex/src/main/jte/codex/
├── pages/category.jte
├── pages/home.jte
└── fragments/
    ├── categoryResults.jte
    └── publicationThumbnail.jte
torg-codex/src/test/java/de/paladinsinn/torg/codex/web/codex/
├── CodexCategoryBrowseControllerTest.java
└── HomePublicationThumbnailsTest.java
```

**Structure Decision**: Extend the existing application overview and reader web adapter. Add publication-specific tile presentation without changing the generic table path used by other catalog areas. Reuse the existing publication card/thumbnail rendering and preserve the existing filter form, query service, and `#catalog-results` HTMX target.

## Complexity Tracking

> **Fill ONLY if Constitution Check has violations that must be justified**

None.
