# Research: Publication Tiles with Ownership Markers

## Decisions

### Publication-list presentation

- **Decision**: Keep the existing generic category page and filter panel, but select a publication-specific results presentation for `/publications`. Render the same matching entries as a responsive tile grid; keep every other category on its existing table template.
- **Rationale**: `CodexCatalogController` already funnels all categories through one query and supports both a full page and an HTMX fragment. A scoped results view preserves its query and request behavior without changing unrelated category pages.
- **Alternatives considered**: Replacing the shared table template for every category was rejected because it changes unrelated surfaces. A separate publication query/route was rejected because it would duplicate existing filtering, access, and result-count behavior.

### Filtering, sorting, and HTMX behavior

- **Decision**: Reuse the existing `FilterPanelViewModel`, descriptor-derived matching results, `#catalog-results` target, response headers, and bookmarkable URLs. Replace table-header sorting with visible tile-page sort controls that expose the same sortable descriptor fields and direction.
- **Rationale**: Sorting is performed by `CatalogBrowseService` using descriptor columns and `CatalogFilterCriteria`; the query result is already sorted. Hiding those controls would remove supported behavior. Full and partial requests must keep rendering the same result state.
- **Alternatives considered**: Retaining table headers was rejected because the table is removed. Dropping sorting was rejected because sorting is an existing browse capability.

### Publication tile content and ownership

- **Decision**: Reuse the homepage card content conventions and `publicationThumbnail.jte` fallback behavior. Derive a visible "Owned" text marker from the current caller's effective ownership via the existing `CallerProductsPort` / `ProductOwnershipResolver` path, including the free tier. Do not add a separate ownership rule or any editorial edit-right marker.
- **Rationale**: `Publication` exposes its codex ID, publisher, and derived cover/store/thumbnail URLs. Existing overview code classifies publications by effective owned codex IDs, and the shared ownership resolver is the sole source used for censoring/access. The user explicitly excluded an editorial permission marker; the editorial context remains separate from reader authentication.
- **Alternatives considered**: Inferring ownership from purchase/payment or requiring every linked store product was rejected because current rules represent effective access, including free-tier access. Bridging editorial permissions into reader pages is out of scope and would violate the deliberately separate security boundary.

### Homepage membership, ordering, and progress

- **Decision**: Render every known publication once, in the publication list's default name-ascending order, with ownership represented per tile. Preserve the existing library unlock percentage and signed-in count semantics. Keep the publication section absent when the catalog is empty and present when all entries are owned.
- **Rationale**: `CodexOverviewService` already obtains the full publication set without incrementing category-browse counters, sorts by case-insensitive name, partitions by ownership, and calculates progress. The combined presentation must not place all owned items ahead of unowned items.
- **Alternatives considered**: Keeping only the unowned subset was rejected because it omits the reader's library. Concatenating the owned and unowned lists was rejected because it changes the overall alphabetical order.

### API and persistence boundaries

- **Decision**: No REST/OpenAPI, database, or external integration changes. Document the server-rendered reader UI contract instead.
- **Rationale**: Both requested surfaces are JTE pages backed by existing application queries and publication records. Tile rendering changes presentation only.
- **Alternatives considered**: Adding a new endpoint or storing ownership/display state was rejected as unnecessary and potentially duplicative.

## Repository Evidence

- `torg-codex/src/main/java/de/paladinsinn/torg/codex/web/codex/CodexCatalogController.java` selects full-page versus HTMX-fragment rendering and retains `Vary: HX-Request` and private no-store response behavior.
- `torg-codex/src/main/jte/codex/pages/category.jte` and `fragments/filterPanel.jte` preserve the shared search/facet controls and result target.
- `torg-codex/src/main/jte/codex/pages/home.jte` and `fragments/publicationThumbnail.jte` define the existing card layout, thumbnail fallback, title/detail link, publisher, and separate store action.
- `torg-codex-application/src/main/java/de/paladinsinn/torg/codex/application/service/CodexOverviewService.java` sorts publications and derives the owned/missing split and unlock percentage without browsing counters.
- `torg-codex/src/main/java/de/paladinsinn/torg/codex/api/security/ProductOwnershipResolver.java` derives effective ownership from current `ROLE_<codex-id>` authorities and includes the free tier through `CallerProductsPort.current()`.
- `torg-codex/src/test/java/de/paladinsinn/torg/codex/web/codex/CodexCategoryBrowseControllerTest.java` covers generic tables, filtering, full/HTMX behavior, query state, and result counts. `HomePublicationThumbnailsTest.java` covers homepage card ordering, links, fallback, ownership states, and no outbound thumbnail calls.

## Resolved Unknowns

- No implementation unknowns remain for this plan. The design is presentation-only, uses existing ownership and browse mechanisms, and does not alter access control or public API contracts.
