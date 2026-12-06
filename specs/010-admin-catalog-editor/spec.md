# Feature Specification: Admin Catalog Editor

**Feature Branch**: Not created by this command

**Created**: 2026-11-29

**Status**: Draft

**Input**: User description: "ich brauche ein admin-Interface, mit dem ich vorhandene EInträge editieren kann (WYSIWYG-Editor für Markdown). Außerdem möchte ich neue Einträge und neue Publikationen erfassen können. Die speziellen DRM- und Link-Funktionen sollen im Besten Fall integrierbar sein. Außerdem müssen auch die Gruppierungen und listen anpassbar sein."

**Clarifications**: Editors-in-chief can edit the entire catalog; editors can edit only within their assigned publications. OpenID Connect protects the admin interface and every operation of the admin API, but is not required for normal Codex pages or existing reader API calls.

**Editorial text access**: A permitted editor receives the full, uncensored text of an editable record, including every conditional passage, regardless of reader ownership. A scoped editor needs editorial access to all assigned publications and all publications named by DRM markers, including negated conditions. Otherwise there is no editorial access to the record, not even read-only access.

**Reader preview**: The admin browser UI can simulate whether a reader owns relevant publications in a separate preview. The admin API validates drafts but does not render them. A preview selection never changes real reader access.

**Editor interaction**: Direct WYSIWYG editing from the original request is replaced by Markdown source editing with formatting controls and a separate, server-rendered, read-only preview.

## Clarifications

### Session 2026-11-29

- Q: Which decision should govern ownership simulation for an authorized draft? → A: Apply ADR-025 and ADR-026 to this simulation only. The conflicting wording in Constitution Principle V must be aligned separately before implementing the simulation; real reader authorization remains unchanged.
- Q: Does the application apply its account retention rules to editorial role assignments managed by the identity provider? → A: No. Those assignments are outside application retention scope; existing rules still apply to locally stored identity and audit data.
- Q: What is the chief editor role, and when must an OIDC role change take effect? → A: Use `ROLE_CHIEF_EDITOR`. Immediate revocation of OIDC roles in valid credentials is not required; apply updated role claims on renewal, or deny access when the credentials expire without renewal.
- Q: Must the admin API render the simulated reader preview? → A: No. Keep rendering in the browser UI; the API still validates drafts and enforces publication assignments and DRM marker scope, including the assignment check when no markers are present.
- Q: When is guided DRM marker insertion delivered, and does the clarification change the revision contract? → A: Deliver marker insertion in US5, not US1. Leave the existing revision and `If-Match` contract unchanged.

### Session 2026-12-02

- Q: Must the local editor identity be encrypted? → A: No. The OIDC `issuer` and `subject` are pseudonymous identifiers, not credentials: they cannot be used to sign in without the identity provider's secrets, which the application never holds. Store them unencrypted under a unique constraint; personal-data retention still applies.
- Q: How is an editor shown? → A: By a unique display name stored with the identity. On first login it is the `preferred_username` claim, or `<subject> (<issuer>)` when the claim is absent; a name already in use gets ` (<issuer>)` appended.
- Q: How are relationship targets picked in the browser? → A: Through a search over all eligible records instead of a fixed first page.
- Q: Can list membership be maintained from the member? → A: Yes. When editing a spell, miracle or power, the editor selects the named lists it belongs to (several); when editing a perk, its perk group (one). The same scope and atomicity rules apply as when editing from the collection.
- Q: May scoped editors create named lists and perk groups? → A: Yes. Like every product-bound record, a new list or group needs at least one publication assignment, and every assigned publication must be one the editor has edit rights for; reader ownership is irrelevant.
- Q: Who may change a display name? → A: Every editor may change their own; the chief editor may change any editor's. Later logins do not overwrite a stored display name.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Edit and preview an existing entry (Priority: P1)

As an authorized catalog editor, I can find an existing entry by category and name, edit its content and category-specific fields, and save it without editing import files. I can apply standard formatting to Markdown with toolbar controls and see the result in a separate reader preview before saving. This increment preserves and validates DRM markup; guided marker insertion and ownership switching are delivered in US5.

**Why this priority**: Correcting existing entries is the core maintenance task. The editor must not lose markup or relationships it does not display as ordinary text.

**Independent Test**: Open a seeded entry with formatted prose, Codex-specific markup, and relationships. Use the toolbar to edit the Markdown, preview it, save, reopen it, and verify the corresponding reader detail.

**Acceptance Scenarios**:

1. **Given** an existing entry with formatted prose, **when** an authorized editor changes a heading, emphasis, or a list through the toolbar and previews it, **then** the preview shows the new formatting without saving it. After a successful save, reopening the entry and visiting it as an entitled reader show the change.
2. **Given** existing conditional passages, internal references, game tokens, or embedded HTML, **when** the editor changes only unrelated prose, refreshes the preview, and saves, **then** untouched constructs retain their source text and behavior, and no conditional text becomes unconditional.
3. **Given** invalid input or a version saved by another editor since the form was opened, **when** the editor tries to save, **then** the last saved record remains intact and the editor receives an actionable message without losing the attempted changes.
4. **Given** an anonymous visitor or a signed-in reader without editorial permission, **when** they try to open an editor, retrieve its source or preview, or submit a change directly, **then** they receive no editorial data and nothing changes.
5. **Given** an editor assigned only to publication A, an editor assigned to A and B, and an editor-in-chief, **when** they open or edit an entry shared by A and B or an A entry with a positive or negative condition on B, **then** the A-only editor cannot access the editorial record or save changes, while the other two can read and edit the full text of every passage without reader ownership. The A-only editor can still edit an A-only entry whose source is within scope. The editor-in-chief can also edit records with no publication scope.
6. **Given** a successful save, **when** an authorized audit reviewer inspects the change, **then** the record identifies the actor, time, target, and action without copying the edited text.

---

### User Story 2 - Register publications and create entries (Priority: P1)

As an editor-in-chief, I can register a new publication. As an editor, I can create entries using the fields relevant to each category and assign product-bound entries to publications within my editorial scope.

**Why this priority**: New content must be maintainable from the same interface, and readers must receive it under the correct access rules.

**Independent Test**: Register a new paid publication, create a spell assigned to it, and verify the saved publication, spell, and publication content browse behavior under matching and nonmatching reader access.

**Acceptance Scenarios**:

1. **Given** a unique publication identifier, a title, and optional storefront information, **when** an editor-in-chief saves the publication, **then** it appears in the publication catalog and is available for assignment to entries by editors authorized for it. Saving without a storefront product ID is supported.
2. **Given** a paid publication, **when** the editor creates a valid product-bound entry assigned only to it, **then** a reader with matching ownership sees it in the appropriate list and detail, while a reader without matching ownership cannot see protected fields or count the entry in publication tiles.
3. **Given** a duplicate publication identifier, a missing required field, or a new product-bound entry without a valid publication assignment, **when** the editor tries to save, **then** no partial record is created and the offending field is identified.
4. **Given** an existing publication assigned to an editor, **when** that editor corrects its title or an editor-in-chief corrects its storefront identifiers, **then** the changes are visible after save and existing content assignments and publication identity are retained.
5. **Given** an editor assigned only to publication A, **when** they attempt to create a publication or a record without publication scope, change A's storefront identifiers or B's metadata, or move an entry into a publication outside their scope, **then** the operation is denied without applying any change.

---

### User Story 3 - Maintain groups and named lists (Priority: P1)

As an authorized catalog editor, I can update a Perk Group or a Spell, Miracle, or Power List and manage its member entries without rewriting their prose.

**Why this priority**: Named collections are catalog content, not just reader-side filters. Their membership and descriptive fields must be maintainable.

**Independent Test**: Use a seeded group and lists to add and remove members, save, and compare the editorial view with the reader view for two ownership states.

**Acceptance Scenarios**:

1. **Given** a Perk Group, **when** the editor changes its description and adds or removes a perk, **then** the saved group and the perk's grouping agree, without changing unrelated perk fields.
2. **Given** a Spell, Miracle, or Power List, **when** the editor adds or removes eligible members and changes the list's descriptive fields or unlocking perks, **then** the changes persist, and readers see only members they may already access. Removing a member does not delete it from the catalog.
3. **Given** a duplicate, wrong-category, missing, or out-of-scope member selection, **when** the editor tries to save that selection, **then** it is not added, the reason is shown when safe to disclose, and existing membership remains intact.

---

### User Story 4 - Use the same editorial permissions in the browser and API (Priority: P1)

As a catalog editor, I sign in to the admin interface with the organization's OpenID Connect account. I can also perform catalog operations and validate drafts through the admin API under the same permissions, without opening the browser interface. The rendered preview is a browser feature. As a reader, I can keep using the normal Codex without an organizational account.

**Why this priority**: Both admin surfaces must protect the same records without changing how readers sign in or access content.

**Independent Test**: Sign in as a publication-scoped editor in the browser. With an admin access token for the same identity, repeat a record lookup, draft validation, and update through the API. Compare an allowed and a forbidden publication, then visit the normal Codex without an OpenID Connect session.

**Acceptance Scenarios**:

1. **Given** a visitor without an admin session, **when** they open the admin interface, **then** the interface requires organizational sign-in. An authenticated editor sees only permitted editorial content, and an authenticated identity without an editorial role is denied.
2. **Given** an API client without a valid admin access token, **when** it calls an admin operation, **then** it receives a programmatic authentication error rather than an interactive sign-in page. A reader API key, reader session, or OpenID Connect ID token alone is not accepted. A valid access token without the required editorial permissions returns a programmatic authorization outcome without disclosing protected data.
3. **Given** equivalent editorial permissions in the browser and API, **when** the editor performs the same catalog operation or validates the same draft, **then** the same records, validation outcomes, conflict handling, and saved changes apply. Toolbar interactions, rendered previews, and ownership switching are available only in the browser UI.
4. **Given** an anonymous reader, a DriveThruRPG-authenticated reader, or an admin without separate reader entitlement, **when** they use normal Codex pages or the existing reader API, **then** the service does not require OpenID Connect, and admin sign-in alone grants no protected reader content.
5. **Given** one admin identity with `ROLE_CHIEF_EDITOR` and another with `ROLE_EDITOR_<codex-id>`, **when** they use either admin surface, **then** the chief has catalog-wide editorial scope and the second identity can see or change records only within the matching publication scope. A similarly named role or a reader ownership role is not a substitute.
6. **Given** an editorial OIDC role is removed at the identity provider, **when** the editor next uses renewed credentials that no longer carry that role, or their credentials expire without renewal, **then** neither surface grants access based on the old role. The role may remain effective while the original credentials are still valid.

---

### User Story 5 - Author conditional passages and Codex links (Priority: P2)

As an authorized catalog editor, I can maintain Codex-specific links and ownership conditions alongside ordinary Markdown, and recognize what will appear in the reader view.

**Why this priority**: Preserving existing constructs is essential for safe edits; guided toolbar controls make new constructs easier to author without requiring a new markup language.

**Independent Test**: In an entry both test readers can open, add an owner-only passage, a non-owner alternative, and an internal reference. Compare the saved entry using two reader sessions with different ownership.

**Acceptance Scenarios**:

1. **Given** an editable Markdown field and an in-scope publication, **when** the editor uses the DRM marker insertion control to add a condition for owners or non-owners and adds a Codex reference, **then** reopening shows the same condition and target, with both passages editable in the editorial workspace. The source mode also supports the same existing Codex syntax.
2. **Given** an editable working copy with both owner and non-owner text, **when** the editor switches the reader preview between non-owner and owner, **then** the preview shows only the applicable passage and the working copy remains unchanged. Two actual reader sessions with the corresponding ownership states see equivalent output for the saved entry. Opening an internal link still enforces the destination's real reader access rules.
3. **Given** a newly added or changed condition with an unknown publication, an invalid delimiter, or unsupported nesting, or a newly added or changed Codex reference to an unresolved target, **when** the editor tries to save, **then** the editor identifies the affected construct and leaves the saved version unchanged.
4. **Given** an editor assigned only to A, **when** they submit a marker for B in an otherwise editable entry through the Markdown editor or the API, **then** validation and save reject the proposed change; B was not selectable in the insertion control.
5. **Given** a marker-free entry assigned to A and B, **when** an A-only editor tries to read, validate, or save it through either surface or preview it in the browser, **then** the missing B assignment still prevents access.

### User Story 6 - Maintain editor display names (Priority: P2)

As a catalog editor, I can change the name under which my editorial changes are shown; as editor-in-chief, I can correct any editor's display name.

**Why this priority**: Opaque OIDC subjects or clashing usernames make audit and editor lists hard to read. Editing the name does not affect permissions.

**Independent Test**: Sign in as two editors whose `preferred_username` values clash and one without the claim; verify the initial names, rename one's own name, have the chief rename another editor, and attempt a foreign rename as a non-chief editor through both surfaces.

**Acceptance Scenarios**:

1. **Given** a first admin login with `preferred_username` `alice`, **when** no other editor uses `alice`, **then** the display name is `alice`; when `alice` is already taken, it is `alice (<issuer>)`; without the claim it is `<subject> (<issuer>)`.
2. **Given** a signed-in editor, **when** they change their own display name to an unused, non-blank value through the browser or the API, **then** the new name is shown and later logins do not overwrite it.
3. **Given** the chief editor, **when** they change another editor's display name, **then** the change is saved; a non-chief editor attempting the same is denied on both surfaces.
4. **Given** a display name already used by another editor, **when** anyone tries to assign it, **then** the change is rejected with a field diagnostic and the stored name is unchanged.

### Edge Cases

- Cancelling or navigating away after confirming that unsaved changes should be discarded leaves the saved version untouched.
- Legacy constructs remain editable as source. Refreshing or switching the preview must not silently rewrite or remove them, or make conditional text unconditional. Untouched legacy markup is not rejected just because a current editor would not accept that markup as new input.
- An intentionally empty group or list can be saved where its existing category rules allow it. A member unavailable to the current editor is not offered for selection; an unrelated edit does not silently remove such a member.
- A catalog entry with missing or unresolved publication assignments, or protected source whose publication scope cannot be determined, is available for repair only to an editor-in-chief. A publication editor with no assignments cannot read or change editorial records.
- A publication can have a valid record without a storefront identifier. Creating a publication record does not grant ownership to any visitor.
- If an editorial session or API access token expires without renewal, or the effective editorial permissions no longer cover the submission, the save is denied. Removing an OIDC role need not invalidate still-valid credentials immediately. Unsaved protected content must not be recoverable by a later unauthorized visitor.
- If an API access token is expired, from the wrong provider, or not intended for the admin API, the request fails without reading or changing editorial content. Losing access to organizational sign-in does not force readers to sign in differently.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The system MUST provide a dedicated administrative interface restricted to authenticated users with explicit catalog-editing permission. It MUST enforce that permission on listing, lookup, source access, preview, and save, including direct requests. Purchasing or signing in as a reader MUST NOT grant editorial access.
- **FR-002**: Editors-in-chief MUST be able to maintain records of every catalog category and create publications. Other editors MUST be limited to explicitly assigned publications. They may edit assigned publication metadata and create or edit product-bound entries only when the entry is assigned to at least one publication and **all** its publication assignments and publication conditions in source (positive and negative) are within their scope. If source has no DRM markers, all publication assignments still apply. The system MUST check both the saved and proposed state before a change. Only editors-in-chief may create publications or maintain records without a determinable publication scope. On an editable record, the editorial UI and API MUST expose the full source, including every conditional passage, to the authorized editor independent of reader ownership. Otherwise they MUST NOT offer editorial read-only access. Public reference choices may expose only metadata already visible to the reader; selecting a reference does not grant editing rights to its target.
- **FR-003**: The interface MUST support finding records by category and name and creating and editing records in the existing catalog categories. Forms MUST expose the applicable fields and relationships without dropping existing values outside the changes submitted.
- **FR-004**: The editor MUST provide direct Markdown source editing with toolbar controls for headings, emphasis, lists, and ordinary links. It MUST provide a separate read-only preview rendered by the server. Refreshing or switching the preview and editing unrelated text MUST leave untouched Codex-specific constructs and their boundaries unchanged.
- **FR-005**: The interface MUST support creating and correcting publication metadata, including a unique, stable Codex identifier at creation, title, and optional storefront identifiers. Only editors-in-chief may set or change storefront identifiers, which are used to recognize reader ownership. Ordinary metadata edits MUST preserve the Codex identifier and existing content assignments.
- **FR-006**: The editor MUST support assigning a product-bound entry to one or more known publications. It MUST require a valid assignment for every new product-bound entry and reject an assignment edit that would remove the last valid assignment. It MUST NOT add a free-tier assignment implicitly.
- **FR-007**: The interface MUST support creating and editing Perk Groups and Spell, Miracle, and Power Lists, including existing descriptive fields, eligible member additions and removals, and list unlocking-perk assignments where applicable. Membership changes MUST stay within the editor's scope for the collection and the affected members and must not remove inaccessible members as a side effect. The interface MUST preserve the existing collection types and reader ordering rules and reject new duplicate or wrong-category memberships. A membership change alone MUST NOT change a member's product assignment.
- **FR-019**: Relationship pickers in the admin browser MUST offer a name search over all eligible, permitted targets rather than only a first page. When editing a spell, miracle or power, the editor MUST be able to select the named lists of the matching type it belongs to; when editing a perk, its perk group. Only lists and groups the editor has edit rights for MAY be offered, added or removed; memberships in other lists are shown read-only when readable, otherwise hidden, and are never changed. Saving applies the same scope checks, hidden-member protection, revision checks and audit as editing the collection itself, in one transaction. The admin API MUST offer the equivalent operation.
- **FR-020**: Scoped editors MUST be able to create Perk Groups and Spell, Miracle, and Power Lists on both admin surfaces. Creation MUST require at least one publication assignment, and every assigned publication MUST be within the editor's editorial scope; otherwise the list is not created. The new collection is then editable and selectable from member records under FR-019.
- **FR-021**: When a rejected save, preview or search reports a problem tied to a user input, the admin browser MUST mark that input as invalid and show the message directly below it, in addition to the summary at the top of the page. Problems not tied to an input remain in the summary only. Markup problems name line and column inside the Markdown field. Messages MUST NOT disclose hidden records or protected source.
- **FR-008**: The editor MUST support authoring existing Codex syntax for internal references and conditional publication passages (both possession and non-possession) in Markdown. It MUST offer a DRM marker insertion control restricted to eligible publications; a scoped editor MUST NOT save a marker for an unassigned publication. It SHOULD provide guided insertion of Codex links from eligible targets. New or modified malformed conditions, unknown condition publications, and unresolved Codex references MUST be flagged before saving.
- **FR-009**: In the admin browser UI, reader previews of working copies MUST be clearly distinguished from editorial source and allow switching simulated ownership of relevant, editorially permitted publications. Apply the same reader rules and safe rendering to the authorized draft for the selected scenario. Simulation MUST NOT grant real access, affect catalog saves, or expose related records beyond the editor's scope. Unsaved or protected editorial content MUST NOT be included in public responses, shared caches, or operational logs.
- **FR-010**: Only explicit saves MUST change the catalog. A successful save MUST persist across sessions and be reflected in subsequent authorized reads under the existing reader rules. A failed, unauthorized, or stale save MUST NOT apply partial changes or overwrite a newer revision; recoverable errors MUST identify the problem and retain input while the editor is still authorized.
- **FR-011**: The feature MUST preserve existing reader and public catalog behavior except for saved content changes. Editorial permissions MUST NOT grant reader entitlements; access checks MUST continue to apply independently to detail, list rows, group/list members, publication tiles and counts, linked targets, and gated passages. Changes to ordinary content MUST preserve record identity and existing references.
- **FR-012**: Successful changes MUST leave a restricted audit record with editor identity, time, target record, and action, without copying content, credentials, or source into operational logs.
- **FR-013**: Admin browser access MUST require OpenID Connect sign-in against the project's identity provider and an editorial role. Normal Codex pages and the existing reader API MUST retain anonymous and DriveThruRPG access behavior and MUST NOT prompt for or require OpenID Connect. Admin sign-in MUST NOT substitute for reader sign-in or ownership.
- **FR-014**: Every editorial catalog operation MUST have a documented admin API equivalent, including list/search, record and source retrieval, permitted publication/member/link target lookup, draft validation, and creating and updating entries, publications, groups, and lists. Both surfaces MUST enforce the same editorial roles, publication scope, validations, persistence, conflict handling, and audit behavior. The API does not render drafts, simulate reader ownership, or expose browser toolbar actions.
- **FR-015**: Admin API calls MUST require a valid OAuth access token from the configured OpenID Connect provider intended for the admin API, in addition to the required editorial role and publication permissions. The API MUST provide machine-readable authentication and authorization outcomes, without redirecting to a sign-in page or accepting a reader credential, browser session, or ID token as a substitute.
- **FR-016**: Both admin surfaces MUST recognize exactly `ROLE_CHIEF_EDITOR` for catalog-wide editorial access and `ROLE_EDITOR_<codex-id>` for the publication whose stable Codex ID exactly matches the suffix. Multiple publication roles combine. Neither role form grants reader ownership. OIDC role claims MAY remain effective while the credentials that carried them are valid. Both surfaces MUST use updated claims after renewal and MUST NOT continue to authorize from expired credentials.

- **FR-017**: The application MUST keep one unique, non-blank display name per local editor identity. A new identity gets its `preferred_username` claim, or `<subject> (<issuer>)` when the claim is absent; a name already in use gets ` (<issuer>)` appended. Editor names shown in the admin surfaces MUST use the display name, never the raw subject when a display name exists. Logins MUST NOT overwrite a stored display name.
- **FR-018**: An editor MUST be able to change their own display name, and the editor-in-chief MUST be able to change any editor's display name, in the admin browser and through an equivalent admin API operation. Duplicate or blank names MUST be rejected without changing the stored name. Display names grant no permissions.

### Key Entities *(include if feature involves data)*

- **Catalog editor**: An authenticated person explicitly authorized to maintain catalog records, either as an editor-in-chief with catalog-wide scope or as an editor with a set of assigned publications. Editorial permission is independent of reader entitlement. Shown by a unique, changeable display name.
- **Catalog entry**: A stable record in an existing category with structured fields, Markdown fields where applicable, and references to other records. A product-bound entry has one or more publication assignments.
- **Publication**: A catalog reference with a stable Codex identifier, title, and optional storefront identifiers; it can be associated with multiple catalog entries.
- **Group or named list**: An existing catalog collection with descriptive fields and category-specific membership; some lists also reference unlocking perks.
- **Codex markup construct**: An ownership condition controlling a passage, an internal link to a catalog entry, or other existing Codex notation that is part of the Markdown source.
- **Editorial change**: An explicitly saved creation or update associated with an editor, target, time, and action.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: At least four of five representative catalog editors can find a specified entry, format a prose correction using the toolbar, preview it, save it, and find the change again on their first unaided attempt in under three minutes.
- **SC-002**: Every existing catalog category has a verified create and update example using public or synthetic test content, including a publication with and without a storefront identifier.
- **SC-003**: All four collection types pass a save-and-reopen check with one member added and one removed. Across the same fixtures, readers with and without the relevant ownership see only the members they each have access to.
- **SC-004**: A representative set covering positive and negative conditions, internal references, game tokens, and embedded HTML survives preview, save, and reopen after an unrelated prose edit with zero unintended source or behavior changes for either reader ownership state.
- **SC-005**: The authorization checks cover anonymous visitors, non-editors, editors without assignments (including after credential renewal following role removal), editors assigned to one or all relevant publications, and editors-in-chief. Zero reads, browser previews, validations, or writes forbidden by the effective permissions succeed, including for shared records with and without DRM markers and changes of publication assignment; every allowed case in the same checks succeeds.
- **SC-006**: In a two-editor conflict check, zero saved updates are silently overwritten.
- **SC-007**: Every editorial catalog operation has a verified programmatic equivalent, with matching allowed and denied outcomes for the same permissions. No invalid admin credential grants access, and none of the existing reader flows requires an organizational account.
- **SC-008**: An editor with no reader ownership but with all relevant editorial assignments receives every conditional passage on the editable record in both admin surfaces. Section text remains intact when inserting either type of marker, while the same editor with one missing marker assignment receives no editorial record.
- **SC-009**: Toggling a relevant publication in an authorized draft preview produces the same applicable passage as each of two actual reader ownership states, and no such toggle changes saved content or access in normal reader requests.
- **SC-010**: In a display-name check, initial names follow FR-017 for clashing, unique and missing `preferred_username` values, an own and a chief rename succeed on both surfaces, and every foreign rename by a non-chief editor and every duplicate is rejected.

## Assumptions

- The reserved administrative area and project identity and access policy are the starting point. The separate reader login and publication ownership rules remain unchanged.
- **Required integration constraint**: Use standard Spring Security for OpenID Connect browser sign-in and admin API access-token validation, following [ADR-007](../../docs/modules/arc42/pages/09_architecture_decisions/007_authn-authz.adoc). Specify the separate admin API contract during planning, following the project's REST contract rules.
- **Required editor stack**: EasyMDE for Markdown source editing, Bootstrap for the toolbar, and server-side JTE/htmx for the preview; see [ADR-026](../../docs/modules/arc42/pages/09_architecture_decisions/026_editorial-markdown-editor.adoc).
- Any editorial access to protected source that differs from reader access requires an explicit, accepted architecture decision before implementation is merged; it must not be implemented as a reader bypass.
- **Governance prerequisite**: Apply the accepted ADR-025 and ADR-026 design for browser simulation of an already authorized draft. Before implementing simulation, align Constitution Principle V with this specific design through the constitution amendment process. No change to real reader authorization is in scope.
- Editorial roles and publication assignments are provisioned outside this feature. The application does not apply its account retention policy to role assignments held by the identity provider. This does not change protection or retention requirements for locally stored identities and audit records. Registering a publication neither assigns it to an editor nor grants reader ownership.
- "Groupings and lists" means the existing Perk Groups and named Spell, Miracle, and Power Lists. Within records, supported cosm, tag, and other existing relationships are maintained through their category fields. This is not a request to configure global navigation, reader filters, sorting, or new collection types.
- Saving applies changes to the live catalog. Deletion, bulk imports/edits, editorial approval workflows, revision history and rollback interfaces, and managing user roles or reader ownership are outside this feature.
