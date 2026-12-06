# Data Model: Publication Tiles with Ownership Markers

This feature adds no persistent entities or database fields. It changes the reader-facing presentation models for existing publication data.

## Existing domain data

### Publication

`de.paladinsinn.torg.codex.domain.model.Publication` is the source record for a catalog publication:

- `id`: catalog UUID.
- `codexId`: normalized product/access identifier used by existing ownership rules.
- `name`: publication title.
- `primaryProductId`: source for optional cover, thumbnail, and store URLs.
- `thirdParty`: optional publisher label.
- `productIds`: associated external product identifiers.

The domain record derives its detail slug and optional thumbnail/store URLs. The UI adapter retains the current publisher fallback when `thirdParty` is absent.

### Effective ownership

Ownership is request-specific presentation state, not publication data. A publication is owned when its `codexId` is present in the effective owned codex IDs supplied by the existing `CallerProductsPort` implementation. Effective ownership includes the free tier. The marker means the reader has access under current rules; it does not assert payment or editorial rights.

## Presentation models

### Publication tile

Each tile needs the existing publication card data and an ownership boolean:

- `publication`: title, codex ID, publisher, detail path, optional thumbnail/fallback, and optional store URL.
- `owned`: whether effective reader ownership includes this publication.

The same semantic tile is used on the publication list and homepage so its visible marker, accessible association, navigation, and external store action remain consistent.

### Publication results

The publication results presentation retains:

- `area` and navigation context.
- Existing filter-panel state, active publication-selection status, and supported query criteria.
- Descriptor-generated sortable fields/URLs and active direction.
- Ordered matching publication tiles.
- Matching and total-accessible result counts.

Other catalog results continue using the existing table rows and headers.

### Homepage overview

The homepage presentation contains the complete known publication set once, in the existing case-insensitive name order, with per-publication ownership state. Its unlock percentage remains the existing owned-known-publications count divided by all known publications, with existing empty-catalog behavior. It retains category summaries, authentication/navigation controls, and the all-publications link.

## Invariants

- Tile membership on `/publications` is identical to the existing filtered, accessible result set.
- The home grid includes owned and unowned publications once each; ownership does not reorder the grid.
- No publication outside the known catalog is synthesized from an entitlement.
- A marker never changes catalog access, content censorship, or detail-page authorization.
- No ownership or editorial permission state is persisted.
