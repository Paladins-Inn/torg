# Feature Specification: Publication Tiles with Ownership Markers

**Feature Branch**: Not created by this command; current branch is `010-admin-catalog-editor`

**Created**: 2026-12-05

**Status**: Draft

**Input**: User description: "change the publication list to display tiles like on the front page instead of the table. Add a marker for owned publications to the tiles. Add the owned publications to the tiles on the home page"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Browse Publications as Familiar Tiles (Priority: P1)

A reader opens the publication list and recognizes books by their cover, name, and publisher in the same tile presentation used on the homepage, rather than scanning a table.

**Why this priority**: Replacing the publication table is the primary requested change and makes browsing consistent with the homepage.

**Independent Test**: Open the publication list with known publications, use its existing search, filters, and sorting, and activate a publication tile. Verify the expected publications appear as tiles and lead to the existing detail pages.

**Acceptance Scenarios**:

1. **Given** a catalog containing publications, **When** a reader opens the publication list, **Then** each matching publication appears once as a homepage-style tile with a cover thumbnail or placeholder, publication name, publisher, and store link when available, and no publication results table appears.
2. **Given** a reader viewing publication tiles, **When** they activate a tile's cover or title by pointer, touch, or keyboard, **Then** the corresponding existing publication detail page opens; its store link remains a separate action.
3. **Given** supported search, filter, or sort controls on the publication list, **When** the reader uses them or reloads the resulting address, **Then** the same result membership and ordering as before this feature are preserved, with results still displayed as tiles.
4. **Given** no publications match the selected criteria, **When** the reader views the list, **Then** an understandable empty state and the existing filter-reset action appear without an empty table.
5. **Given** a publication without an available cover or store destination, **When** the reader views its tile, **Then** the existing cover placeholder appears, no nonexistent store action is offered, and the title and detail navigation remain usable.

---

### User Story 2 - Recognize Owned Publications (Priority: P1)

A reader sees an explicit ownership marker on publication tiles they already have access to, so they can distinguish their library from books they have not unlocked.

**Why this priority**: Ownership is essential context for deciding which publication to browse or purchase.

**Independent Test**: Compare publication tiles for signed-out readers and signed-in readers with different known ownership sets, including the free-tier publication. Check visible and assistive-technology ownership labels against each reader's effective access.

**Acceptance Scenarios**:

1. **Given** a signed-in reader who owns some but not all known publications, **When** they view the publication list, **Then** every owned publication tile has a readable "Owned" marker and every unowned tile lacks that marker.
2. **Given** a signed-out reader with existing free-tier access, **When** they view publication tiles, **Then** the free-tier publication is marked "Owned" and publications outside that access are not.
3. **Given** a publication with multiple linked products and a reader considered its owner under existing access rules, **When** its tile appears, **Then** it is marked "Owned" without requiring ownership of every linked product.
4. **Given** a reader using a screen reader or unable to distinguish colors, **When** they inspect an owned tile, **Then** its ownership is understandable through text associated with that publication and does not depend on color or an icon alone.
5. **Given** ownership changes through the existing sign-in, sign-out, or library-refresh flow, **When** the reader next loads either affected page after that flow completes, **Then** markers reflect their current effective ownership without retaining another reader's state.

---

### User Story 3 - See the Whole Library on the Homepage (Priority: P2)

A reader opens the homepage and sees owned publications alongside the available unowned books, using the same tiles and ownership markers as the publication list.

**Why this priority**: Including owned books makes the homepage useful as a starting point for browsing the reader's library, not only discovering purchases.

**Independent Test**: Open the homepage with no paid ownership, partial ownership, and ownership of all known publications. Verify that the publication grid contains the full known catalog exactly once and correctly marks the reader's owned publications.

**Acceptance Scenarios**:

1. **Given** a reader who owns some known publications, **When** they open the homepage, **Then** the publication grid includes both owned and unowned publications once each, with the same ownership markers and tile content as the publication list.
2. **Given** a reader who owns every known publication, **When** they open the homepage, **Then** the publication grid remains visible and every tile is marked "Owned".
3. **Given** a signed-out reader, **When** they open the homepage, **Then** the free-tier publication is included and marked "Owned" alongside unowned publications.
4. **Given** a reader viewing the expanded homepage grid, **When** they use category navigation, the all-publications link, sign-in or sign-out controls, or inspect library progress, **Then** those features retain their existing behavior and the progress reflects the same ownership represented by the markers.
5. **Given** an empty publication catalog, **When** the homepage loads, **Then** no empty publication grid appears and the rest of the homepage remains usable.

### Edge Cases

- A publication linked to multiple products appears only once on each page; its marker follows existing publication ownership rules.
- A reader has an entitlement that has no matching known publication: it does not create an invented tile or inflate the displayed known-publication count.
- Long publication names or publisher names remain readable without overlapping ownership markers or links.
- Missing, blocked, or slow cover images use the existing thumbnail fallback behavior without preventing titles, ownership markers, and navigation from working.
- With browser scripting disabled, ownership text, publication titles, placeholders, and detail links remain available.
- Narrow screens and enlarged text do not cause horizontal page overflow or hide ownership labels.
- No paid books owned, some books owned, and all books owned produce correct markers and a complete homepage grid.
- A change of reader session must not expose a previous reader's ownership markers.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The reader-facing publication list MUST replace its result table with a responsive tile grid matching the homepage's existing publication-card presentation. Other catalog lists MUST retain their existing presentation.
- **FR-002**: Every publication tile on the publication list and homepage MUST show the publication's name, publisher when available, existing cover thumbnail or placeholder, and existing store link when available.
- **FR-003**: The cover and title MUST navigate to the same existing publication detail page through a keyboard-accessible named link without forcing duplicate identical link stops. Store navigation MUST remain a separate action with its existing destination and behavior.
- **FR-004**: Publication-list search, supported filters, supported sort choices, result counts, result membership, and address-based state MUST remain available and preserve existing behavior after the table is removed. Updated results MUST remain tiles. Empty results MUST retain an understandable message and filter-reset action.
- **FR-005**: Both pages MUST display an explicit "Owned" text marker on every tile whose publication belongs to the current reader's effective ownership under existing rules, including free-tier access. Unowned publications MUST NOT display that marker.
- **FR-006**: Ownership markers MUST use the same effective publication ownership as existing library progress and content access. Publications linked to multiple products MUST retain existing ownership semantics; this feature MUST NOT introduce new ownership rules or require all linked products to be owned.
- **FR-007**: Ownership MUST be understandable without color, be associated with the correct publication for assistive technology, and not obstruct the cover, title, or navigation.
- **FR-008**: The homepage MUST include all known publications, both owned and unowned, exactly once in a combined publication grid. The section heading MUST describe both groups rather than imply that all books shown are unowned.
- **FR-009**: The homepage grid MUST remain visible when all known publications are owned. It MUST be omitted when no known publications exist. The existing all-publications link MUST remain available whenever the grid is shown.
- **FR-010**: Ownership markers on both pages MUST reflect the current reader when the page is next loaded after a completed existing authentication or ownership-refresh flow. One reader MUST NOT see ownership markers derived from another reader's session.
- **FR-011**: Both grids MUST remain usable at viewport widths of 320, 768, and 1280 pixels and with text enlarged to 200%, without horizontal page overflow, overlapping labels, or inaccessible tile actions. Existing cover sizing, fallback, and non-blocking image behavior MUST be preserved.
- **FR-012**: Homepage category navigation, accessible-entry counts, library progress, authentication controls, publication detail content, and content access restrictions MUST remain unchanged. Showing a tile or ownership marker MUST NOT grant access or reveal protected content.
- **FR-013**: The combined homepage grid MUST use the publication list's default ordering without automatically moving owned books ahead of unowned books. Ownership markers MUST NOT change list ordering or matching results.

### Key Entities

- **Publication**: A known sourcebook or other publication, identified independently of its linked store products, with a name, publisher, detail destination, and optional cover and store destination.
- **Effective publication ownership**: Whether the current reader has access to a known publication under the existing ownership rules, including free-tier access.
- **Publication tile**: A visual representation of one publication containing its cover or placeholder, identifying text, navigation, and an ownership marker when applicable.
- **Publication result set**: The publications matching the existing list criteria in the selected order; tile presentation does not change membership.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Across signed-out, partial-owner, and all-owner reader states, 100% of matching publication-list results appear exactly once as tiles, with zero publication result tables.
- **SC-002**: For every known publication in those reader states, ownership markers on both pages match expected effective ownership in 100% of cases, including free-tier access and publications linked to multiple products.
- **SC-003**: In each reader state, the homepage shows 100% of known publications exactly once, including when every publication is owned; an empty catalog produces zero publication tiles.
- **SC-004**: Every existing publication-list search, filter, and sort scenario retains its expected result set and ordering, and every tile's detail destination is reachable in one activation.
- **SC-005**: At viewport widths of 320, 768, and 1280 pixels and 200% text enlargement, all titles, ownership labels, and tile actions remain readable or operable with zero horizontal page overflow. Unavailable covers produce zero broken-image indicators.
- **SC-006**: At least 4 out of 5 representative readers can identify whether a named displayed publication is owned and open its detail page on either surface within 10 seconds, without assistance.

## Assumptions

- "Tiles like on the front page" means the existing publication cover cards, not the homepage's category-count tiles.
- "Add the owned publications to the tiles on the home page" means expanding the existing publication grid to include owned books alongside unowned books, not creating a separate owned-only section.
- "Owned" describes existing effective access, including the free tier; it is not proof that a reader paid for the publication.
- The scope is the reader-facing publication list and homepage only. Administration, publication detail layouts, public data interfaces, new ownership filters, and new authentication or purchase flows are out of scope.
- Editorial write-permission indicators such as "Can edit" are out of scope; this feature displays reader ownership only.
- The existing publication catalog, cover fallback behavior, publication ownership information, and list browsing controls are dependencies reused by this feature.
- Homepage ordering follows the publication list's existing default order; no ownership-first sorting is introduced.
- Ownership updates appear on the next page load after existing flows complete; a new automatic live-refresh mechanism is not required.
- This feature intentionally supersedes the earlier thumbnail feature's restriction to unowned homepage publications and its exclusion of publication-list thumbnails. Existing thumbnail behavior otherwise remains unchanged.
