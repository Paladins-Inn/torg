# Quickstart: Publication Tiles

## Prerequisites

- JDK 25.
- Docker running for the Spring Boot/Testcontainers test contexts.
- Repository Maven wrapper available at the root.

## Focused validation

Run the reader controller and homepage thumbnail test coverage, including the data-module dependency:

```bash
./mvnw -pl torg-codex -am \
  -Dtest='CodexCategoryBrowseControllerTest,HomePublicationThumbnailsTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

Add the feature's publication-specific rendering/browser test class to `-Dtest` when it is introduced.

## Acceptance walkthrough

1. Request `/publications` anonymously and with a reader who owns a non-free publication. Confirm matching results are tiles, the table is absent, only effectively owned publications show **Owned**, and covers/titles open the existing detail route.
2. Verify an optional store action remains separate; publications without a cover or store product use the existing fallback and omit the unavailable action.
3. Use search and every supported sort choice, then reload the generated URL. Confirm the result membership/order is unchanged and remains tiles.
4. Send equivalent HTMX requests targeting `catalog-results`. Confirm the response is a fragment only and preserves result counts, markers, empty state, query state, and cache/variation headers.
5. Request `/` as anonymous, partial owner, and all-publication owner. Confirm the full known catalog appears once in default order, the free-tier publication is owned, progress remains consistent, and an empty catalog omits the publication section.
6. Check 320, 768, and 1280 pixel widths and 200% text enlargement. Confirm no horizontal overflow and that marker, title/detail link, and optional store action remain accessible.

## Expected outcome

All publication results and homepage publication cards meet `contracts/publication-tiles.md`; other catalog categories remain tables. There are no REST, database, or editorial-permission changes.
