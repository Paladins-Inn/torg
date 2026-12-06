# Reader UI Contract: Publication Tiles

## Surfaces

### `GET /publications`

- Full requests render the existing publication category page and filter panel.
- The `#catalog-results` region renders matching publications as tiles, not a results table.
- Existing search, filters, counts, query-address state, and supported sort fields/directions remain intact.
- Existing sort choices are available through tile-page sort controls and keep the active criteria in generated URLs.
- An owned tile shows the accessible text marker **Owned**. An unowned tile does not show it.
- The tile's cover and title share one keyboard-accessible link to the existing publication detail page. The optional store link remains a separate external action.
- Empty results retain an explanatory message and filter-reset action.

### HTMX results

- Requests targeting `catalog-results` receive the results fragment only, without the page shell or navigation.
- Search/filter/sort updates replace `#catalog-results` and push the corresponding bookmarkable URL.
- Preserve `Vary: HX-Request` and `Cache-Control: private, no-store`.
- Fragment output contains the same result membership, ordering, ownership markers, counts, and empty-state behavior as a full request.

### `GET /`

- The publication section contains all known publications once, owned and unowned, in the existing default name order.
- Owned tiles show **Owned** as text; unowned tiles omit the marker.
- Keep existing thumbnails and fallback, publisher, detail navigation, conditional store link, library progress, and authentication controls.
- Omit the publication section when no known publications exist; show it even when all known publications are owned.
- Keep the existing all-publications link whenever the section is displayed.

## Compatibility boundaries

- Non-publication catalog categories retain their existing table UI and browse behavior.
- Publication detail pages, REST endpoints, OpenAPI documents, persistence, and ownership authorization are unchanged.
- No editorial "Can edit" or other write-permission marker is displayed on reader pages.
- Tiles expose no protected publication content and do not grant access.

## Accessibility and responsive behavior

- Ownership is expressed as text associated with the relevant tile, never by color or icon alone.
- Detail navigation is usable by keyboard and does not create duplicate identical focus stops for cover and title.
- Store navigation is distinct and identifies its external destination.
- The grid remains usable at 320, 768, and 1280 pixel viewports and at 200% text enlargement without horizontal page overflow.
