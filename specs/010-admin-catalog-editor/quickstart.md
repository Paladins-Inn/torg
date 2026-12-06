# Quickstart: Verify the Admin Catalog Editor

Run from the repository root with JDK 25, `./mvnw`, a Testcontainers-compatible Docker daemon, and Chrome/Chromium. Use synthetic text and schema-only PostgreSQL fixtures with isolated class-level seed and cleanup. Automated identity checks use WireMock and test signing keys; they must not contact a production IdP or storefront.

## Baseline and acceptance commands

Before feature code, record the reader baseline separately; the shared Markdown alignment must preserve legitimate formatting, links, game tokens, and ownership outcomes:

```sh
./mvnw -pl torg-codex -am \
  -Dtest='CatalogDrmArchitectureTest*,CatalogDrmDifferentialTest,CatalogOpenApiContractTest,CodexWebUiDifferentialTest,PublicationContentTilesTest' \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

Pre-change baseline at `30b054f` (2026-11-29): the command above ran 247 tests
on JDK 25 with the Maven wrapper and rootless Podman; no failures, errors or skips.
Google Chrome 147 was available. For rootless Podman, point `DOCKER_HOST` at its
Unix socket and set `TESTCONTAINERS_RYUK_DISABLED=true`.

`EditorialFixtureIT` is the Phase 1 Failsafe smoke test. Use one suite-specific
`SET LOCAL editorial.fixture_suite` script per test class, followed by
`editorial-fixture-keys.sql` and the seed or cleanup in the **same** class-level
`@Sql` batch. Keys and publication Codex IDs are derived from that suite name.
Once T010 installs `torg_editorial_publication_resource(publication_id, resource_id)`,
append `editorial-resource-seed.sql` to the seed batch and put
`editorial-resource-cleanup.sql` before the catalog cleanup. Neither fixture
creates a production table or assigns a role. Suites that create records through
the editor (US2) run `editorial-created-cleanup.sql` first in the cleanup batch;
it removes the suite's audited creations (editor subjects prefixed with the suite
name), records named `<suite> …`, publications with Codex IDs `<suite>-…`, and all
element-collection rows of them and of the fixture keys. The US3 membership suite
appends `editorial-collections-seed.sql` to its seed batch: extra A and B members
named `collections …` (IDs `md5('editorial:<suite>:<key>')`, see
`EditorialTestSupport#fixtureId(String, String)`), hidden B members after the A
members of the base lists, a hidden B unlocking perk and a perk in a B group.
`EditorialListCreationIT` (FR-020, suite `creation`) uses only the base and resource
seeds; its created groups and lists are named `creation …` and removed by
`editorial-created-cleanup.sql`.

After implementation, run the focused integration classes planned for this feature, then the whole reactor:

```sh
./mvnw -pl torg-codex -am \
  -Dit.test='EditorialSecurityIT,EditorialCatalogIT,EditorialApiContractIT,EditorialEditorBrowserIT,EditorialIdentityLifecycleIT,EditorialLinkStabilityIT,EditorialCollectionIT' \
  -Dfailsafe.failIfNoSpecifiedTests=false verify

./mvnw clean verify
```

Confirm the selectors actually executed, including Chromium and the browser OpenID callback path through the production security chain. Stub remote identity endpoints rather than replacing that chain with a permissive test configuration.

### US3 membership checkpoint (T036, 2026-12-02)

`EditorialCollectionIT` (6 tests) and the `EditorialApiContractIT` membership checks
(13 tests, 3 of them for US3) passed against PostgreSQL in the combined acceptance run
(540 tests, 0 failures, 0 Checkstyle violations). Each collection type was changed by
an A-only editor through the browser, saved and reopened, with one member added and
one removed:

| Collection | Added / removed | Stored afterwards | Readers |
|---|---|---|---|
| Perk group (`collections-a-group`) | `Perk A2` / `Editorial perk` | `Perk A2` joined; `Editorial perk` left the group but kept its products; hidden B member unchanged | A owner sees only `Perk A2`; A+B owner also the hidden B perk |
| Spell list (`Editorial spells`) | `Spell A2` / `Editorial spell 4` | `[Spell B, Spell A2]`: hidden member kept in place, addition appended | A owner sees only `Spell A2`; A+B owner sees `Spell B` before `Spell A2`; B owner sees no member of the A list |
| Miracle list (`Editorial miracles`) | `Miracle A2` / `Editorial miracle` | `[Miracle B, Miracle A2]` | A owner sees only `Miracle A2` |
| Power list (`Editorial powers`) | `Power A2` / `Editorial power` | `[Power B, Power A2]` | A owner sees only `Power A2` |

Removed members still exist. Unlocking perks persist as canonical perk slugs next to a
retained hidden one; a list emptied of its last member saves as empty. Moving a perk from
a B group is denied to the A-only editor without any change and, for the A+B editor,
advances the perk and both groups (audited `relate` for the perk and the previous group),
so an older form of the previous group is stale. Duplicate, non-member, contradictory,
missing, wrong-category and out-of-scope selections fail with safe, identical messages
for the last three, without partial change; through the API the lookups offer only eligible
typed targets, and a mixed or stale multi-record move advances no revision.

### US4 parity checkpoint (T041, 2026-12-02)

`EditorialSecurityIT` (12 tests, suite `secured`, seeded per test because its
annotation-based WireMock issuer is only known after start) and
`EditorialApiContractIT` (19 tests) ran through the production chains: real OIDC
authorization-code callbacks, signed test JWTs validated by the resource server,
UMA exchanges and tickets from WireMock stubs, no permissive filter. Red first:
5 failures (browser UMA outage answered `403`, a refused browser exchange denied
the whole operation instead of granting nothing, a rejected bearer token had no
problem body, no operation telemetry); all green after T039. The combined
acceptance run (551 tests, 0 failures, 0 Checkstyle violations) included the
reader characterization replay, DRM differential and web UI differential suites.

| Identity | Spells found (API = browser) | Read, validate, preview, save |
|---|---|---|
| Chief | 3–8 | all allowed, including the unresolved legacy record |
| A-only | 4 | `404` on both surfaces for marker-free A+B (5), A+B with markers (6) and A with positive/negated B markers (7); a B marker of either polarity is `403` |
| A+B | 4–7 | allowed; saving a negated B marker on the marker-free shared record succeeds |
| Non-editor / unknown publication role | — | API `403`; browser callback `401` / every page `403` |
| Role without UMA permission | none | empty search and `404` (RPT without permission, refused browser exchange); plain token gets the same UMA challenge for hidden, missing and visible records |
| Permission service down | — | `503` on both surfaces without draft; an RPT still works |

Expired credentials are rejected (`401`, no redirect); a draft opened before the
browser deadline is redirected to sign-in on save, and renewed claims without the
role return `404` for save and preview without echoing it. Readers saw the same
responses anonymously, with an admin bearer token and with an admin session, and
`/login` stayed available. Logs carried no draft text, source, token or subject;
`torg.codex.editorial.operations` (`operation`, `area`, `outcome`) and ECS events
recorded the results. US5 rendering parity remains with its own checkpoint.

### ADR-025/ADR-026 and Principle V conformance (T049, 2026-12-02)

Reviewed against the shipped code at `3d68119` plus the Phase 9 changes. Evidence run (JDK 25, rootless
Podman, Google Chrome): `./mvnw -pl torg-codex -am verify -Dtest='*ArchitectureTest*,RestrictedCatalogQueryServiceTest,EditorialScopeTest'
-Dit.test='EditorialSecurityIT,EditorialApiContractIT,EditorialEditorBrowserIT,EditorialCatalogIT'` — 102 unit and
architecture tests and 51 integration tests (EditorialApiContractIT 23, EditorialCatalogIT 12, EditorialSecurityIT 12,
EditorialEditorBrowserIT 4, no skips), `BUILD SUCCESS`.

| Rule | Implementation | Evidence |
|---|---|---|
| ADR-025: product-bound records are read only through `RestrictedCatalogQuery`, with explicit editorial operations | `RestrictedCatalogQuery.editorialSearch`/`editorialDetail` check `EditorialPermissionsPort` grants before paging or returning source; `EditorialSources` uses them for the 14 product-bound areas and filters publications, articles and tags with the same grants; no admin adapter reads a repository | `CatalogDrmArchitectureTest` A1–A6 incl. `allRestrictedQueriesHaveTheEditorialPortAndKeepTheExistingReaderBindings` (Spring bean bindings); `WebUiSurfaceSeparationArchitectureTest.editorialValuesAndQueriesDoNotReachReaderRoutes`, `neitherAdminAdapterReadsPersistence`; `RestrictedCatalogQueryServiceTest` (18) |
| ADR-025: OIDC on `/admin`, stateless JWT on `/api/admin`, exact `ROLE_CHIEF_EDITOR`/`ROLE_EDITOR_<codex-id>` client roles plus UMA `publication:read`/`publication:write` per publication resource; scoped editors need every assigned and condition publication | Production security chains; roles only from `resource_access.<audience>.roles`; RPT exchange/UMA ticket per operation; `EditorialScope` | `EditorialSecurityIT` (12: real authorization-code callback, token use/audience/expiry/exact roles, UMA resource and scope on both surfaces, fail-closed `503`, renewal, closed accounts); `EditorialApiContractIT.umaChallengesAreTargetIndependentAndRptsKeepHiddenRecordsHidden`; `EditorialScopeTest` (26); publication resource registration in `EditorialCatalogIT` |
| ADR-025: editorial authorities separate from `ROLE_<codex-id>`; no partial or read-only projection on scope failure; transactional audit | Missing and out-of-scope records are both `404` without draft; write, revision check and audit commit together | `EditorialCatalogIT` (`submitIsDeniedWhenEffectiveGrantsNoLongerCoverTheRecord`, `failedWritesRollBackWithoutAudit`, reader owner/non-owner views after editorial saves); `EditorialSecurityIT.identitiesWithoutUsableEditorialGrantsAreDeniedOnBothSurfaces` |
| ADR-025/026: only the admin browser renders previews; the REST API validates without rendering | `POST /api/admin/catalog/{area}/drafts` returns `{"valid":true}` or problems; browser-only `preview.owned` is rejected there | `EditorialApiContractIT.draftValidationAcceptsWithoutRenderingOrPersistingAndRejectsSafely`, `draftsRejectBrowserOnlyFieldsAndNeverRenderOrReturnRelatedProtectedContent`, `validationAndPreviewShareOutcomesAndNeverWrite` |
| ADR-026: local EasyMDE, no client preview/autosave/remote assets, textarea fallback, server-rendered JTE/htmx "Simulated reader", stale responses ignored | EasyMDE 2.21.0 WebJar and `editorial-editor.js`; `EditorialDraftPreview` | `EditorialEditorBrowserIT.authorsFormatsPreviewsSavesAndReopensWithFreeTierParity` (local assets only, `localStorage` empty, no-JS fallback), `insertsMarkersAndLinksAndSimulatesOwnershipLikeRealReaders` (late responses dropped) |
| Principle V: simulation starts with the free tier, varies only relevant and permitted publications, applies the reader rule and the sanitized pipeline to the authorized draft alone, creates no authority and changes no saved content | `EditorialDraftPreview` uses a request-local `OwnedProducts`, never the `SecurityContext`; scope is rechecked by `EditorialCatalogService.simulation` | `EditorialEditorBrowserIT`: both simulated outputs equal the ordinary reader pages of matching owners and the paid-only teaser; `outOfScopeEditorsAndNonEditorsReceiveNoPreview` and `previewsDenyOutOfScopeDraftsAndIrrelevantOrUnauthorizedOwnership` deny unauthorized previews with source, catalog and reader state unchanged |
| Principle V: no drafts or previews in URLs, caches or navigation history | Previews are `POST`; admin layout `hx-history="false"`; admin pages, fragments and API responses `no-store` | `EditorialCatalogIT.rejectedInputsAreMarkedWithTheirMessageBelowThemAndTheSummaryKept` (page and preview `Cache-Control: no-store`), `EditorialApiContractIT.errorsAreMachineReadableNonInteractiveAndNeverStored`, browser `location.pathname` unchanged after preview |
| Principle V: identity tuples map to UUIDs, 3-year retention, audit for the account lifetime | Unique `(issuer, subject)` → local UUID; close/hold/release/purge jobs | `EditorialIdentityLifecycleIT` (see T052) |

Recorded deviations and open items:

* **ADR-009 field encryption of the identity tuple** is intentionally not applied: issuer and subject are a
  pseudonymous identifier, not credentials, stored unencrypted under a unique constraint (maintainer decision,
  documented in `data-protection.adoc`). Principle V's encryption rule is read as applying to sensitive secrets;
  maintainers should confirm this reading when merging.
* **Live Keycloak configuration is not verified here.** All OIDC, JWKS, UMA and Protection API interactions ran
  against WireMock stubs of the production chains. The realm's client roles, the `editorial-protection` resource
  server, its policies and permissions per publication must be checked in the target realm before production use.

### Final focused feature and reader run (T051, 2026-12-02)

Command (from the root, JDK 25, rootless Podman with `TESTCONTAINERS_RYUK_DISABLED=true`, Google Chrome):

```sh
./mvnw verify \
  -Dtest='*Markup*Test,MarkdownProcessorTest,GameTokenProcessorTest,ConditionalBlockProcessorTest,EntityReferenceProcessorTest,EditorialScopeTest,RestrictedCatalogQueryServiceTest,EditorialPublicationReconcilerTest,EditorialMarkupValidatorTest,EditorialDisplayNameServiceTest,LiquibaseChangelogGuardTest,*ArchitectureTest*,CatalogDrmDifferentialTest,CatalogOpenApiContractTest,CodexWebUiDifferentialTest,PublicationContentTilesTest,AdminNotificationControllerTest,CharacterizationReplayTest' \
  -Dsurefire.failIfNoSpecifiedTests=false \
  -Dit.test='EditorialSchemaIT,EditorialFixtureIT,EditorialIdentityLifecycleIT,EditorialSecurityIT,EditorialApiContractIT,EditorialCatalogIT,EditorialEditorBrowserIT,EditorialLinkStabilityIT,EditorialCollectionIT,EditorialListCreationIT,EditorialDisplayNameIT' \
  -Dfailsafe.failIfNoSpecifiedTests=false
```

Result: `BUILD SUCCESS`, 598 tests (597 before plus the FR-021 case), 0 failures, errors or skips, 0 Checkstyle
violations in domain, application and data. Unit and reader suites: domain 67, application 47, data 2, application
module 404 (incl. `CatalogDrmDifferentialTest` 186, `CharacterizationReplayTest` 118, `CatalogOpenApiContractTest` 22,
`CodexWebUiDifferentialTest` 15, `PublicationContentTilesTest` 4 and the architecture tests). Failsafe reports
(`*/target/failsafe-reports`) confirm every selected integration class ran without skips: `EditorialSchemaIT` 1,
`EditorialFixtureIT` 1, `EditorialIdentityLifecycleIT` 2, `EditorialSecurityIT` 12, `EditorialApiContractIT` 23,
`EditorialCatalogIT` 12, `EditorialEditorBrowserIT` 4, `EditorialLinkStabilityIT` 3, `EditorialCollectionIT` 11,
`EditorialListCreationIT` 4, `EditorialDisplayNameIT` 5 (77).

* **Chromium**: all four `EditorialEditorBrowserIT` cases ran in headless Chrome (they are skipped, not passed,
  without a browser; 0 skipped), including the FR-021 check that the markup problem appears directly below the
  EasyMDE editor after a rejected save and after a refused htmx preview.
* **PostgreSQL**: Testcontainers started `postgres:17-alpine` and `postgres:latest`; all editorial ITs ran against it.
* **OIDC callback**: `EditorialSecurityIT.oidcCallbackEstablishesOnlyAdminStateAndLogoutRequiresCsrf` went through the
  production browser chain with the WireMock issuer.
* **Identity lifecycle**: `EditorialIdentityLifecycleIT` ran close, hold, release and purge jobs with a test clock and
  the reviewer role (see T052).
* **All 17 categories**: `EditorialCatalogIT.chiefCreatesAndUpdatesEveryCategoryWithTypedFields` creates, updates
  and reopens one record of each of the 17 categories and asserts exactly 17 creations with `create`/`update` audit.
* **Four collections**: `EditorialCollectionIT` (perk groups, spell, miracle and power lists) and
  `EditorialListCreationIT`; see the US3 checkpoint above.
* **Reader ownership regressions with actual differences**: `CatalogDrmDifferentialTest` compares owner and
  non-owner outputs, and `CharacterizationReplayTest` replays every captured reader response per authentication
  variant unchanged (proprietary catalog data present, no skips); `EditorialCatalogIT` shows a paid entry created
  in the editor to an owner and only the teaser to a non-owner; `EditorialCollectionIT` checks list members per
  reader; `EditorialEditorBrowserIT` compares both simulated outputs with ordinary reader pages.
* **All seven admin catalog API operations** of the contract are exercised by `EditorialApiContractIT`:
  `describeEditorialFields` (`GET …/fields`), `searchEditorialCatalog` (`GET …/{area}`), `createEditorialRecord`
  (`POST …/{area}`), `readEditorialRecord` (`GET …/{id}`), `updateEditorialRecord` (`PATCH …/{id}`),
  `findEditorialChoices` (`GET …/choices`) and `checkEditorialDraft` (`POST …/drafts`). The two US6 operations
  `listEditorialEditors` and `renameEditorialEditor` are covered by `EditorialDisplayNameIT`.

### Audit reviewer and account runbook (T052, 2026-12-02)

Rehearsed with synthetic accounts in the T051 run against PostgreSQL (`postgres:17-alpine`), the real
`CommandLineJobRunner` and a fixed test clock; the runbook is `data-protection.adoc` (Editorial operations).

| Runbook step | Rehearsal evidence |
|---|---|
| One local UUID per verified `(issuer, subject)`; role removal or renewal keeps it; display names as documented | `EditorialIdentityLifecycleIT.lifecycleUsesLocalUuidUniqueIssuerSubjectAndCoordinatedThreeYearPurge`, `displayNamesChangeOnlyByTheirOwnerOrTheChiefStayUniqueAndSurviveLogins` |
| Reviewer sees audit metadata but not the identity tuple | After `provision-audit-reviewer.sql`, `set role torg_editorial_audit_reviewer` reads exactly the 6 metadata columns of `torg_editorial_audit_review` and has no `SELECT` on `torg_editorial_identity` or `torg_editorial_audit` and no write on the view (lifecycle IT); `EditorialCatalogIT` and `EditorialApiContractIT` read the review view under the same role |
| Editors cannot query the audit | No audit route exists: `/admin/audit` and `/api/admin/audit` answer `404` even to the chief editor (`EditorialCatalogIT.chiefSaveCommitsChangeRevisionAndMetadataOnlyAudit`); editors have no database access |
| Closure blocks use immediately, regardless of valid claims | `editorial-account-close` exits `0` and the identity no longer resolves (lifecycle IT); `EditorialSecurityIT.closingAnAccountDeniesExistingCredentials` denies an existing browser session and API token |
| Retention, hold and purge | Purge one second before the three-year deadline keeps everything; a hold at the deadline keeps the identity and its audit; after release the purge deletes the identity and its audit together, a later login gets a new UUID, and catalog content is unchanged (lifecycle IT) |
| Wrong invocations fail | Unknown job and `editorial-account-close` without account exit nonzero (lifecycle IT) |

Recorded in `data-protection.adoc`: who decides and who performs IdP deprovisioning (Keycloak realm administrator,
first), closure, hold and release (platform operator on the data protection contact's decision), the daily purge
CronJob `torg-codex-editorial-account-purge` (`17 3 * * *`, `concurrencyPolicy: Forbid`,
`--torg.codex.job=editorial-account-purge`) and audit review; and that the chief editor's rename audit rows of a
purged editor intentionally keep the then unresolvable target UUID (documented, not covered by a test).

Blocked or not verifiable here, so **operational readiness is not claimed**:

* No production persons are assigned to the data protection contact, realm administrator, platform operator and
  reviewer roles; the assignments are to be recorded per deployment outside the repository.
* The CronJob, its `torg-codex-database` secret and the reviewer role grant were not applied to a real cluster or
  production database; IdP deprovisioning was not rehearsed against a live Keycloak realm (WireMock only).

### Full reactor (T053, 2026-12-02) — green

Final `./mvnw clean verify` from the root: **BUILD SUCCESS**, 946 tests, 0 failures, 0 errors, 1 skipped
(`CharacterizationFixtureCaptureTest`, which only runs with `-Dcharacterization.capture=true`). All four modules
passed, including the `torg-codex` Failsafe suites, the migration guards (`LiquibaseChangelogGuardTest`,
`EditorialSchemaIT`, `LiquibaseImportIT`) and all architecture tests. Checkstyle reported 0 violations; it runs only
in domain, application and data, because `torg-codex` inherits from `spring-boot-starter-parent` instead of the
reactor parent that defines the Checkstyle profile (pre-existing). The regenerated
`docs/modules/arc42/images/uml/classes/torg-codex.puml` matches the code.

Failures found in the first two runs and how they were resolved:

| Failure | Cause | Resolution |
|---|---|---|
| Session ID not rotated on reader login in `CsrfCorsProtectionTest`, `CodexAuthControllerTest` and one `ApiKeySessionAuthenticationTest` case | Spring Framework 7.0.10 (Boot 4.1.3): `MockHttpServletRequest.isRequestedSessionIdValid()` is now only `true` when a requested session ID is set. Spring Security's session-fixation protection only rotates sessions the client requested, so MockMvc requests carrying a bare session object skipped the rotation. Real servlet containers set the requested ID from the session cookie; production rotation is unchanged (`ChangeSessionIdAuthenticationStrategy`). | Test helper `BrowserSessionCookie` sets the requested session ID like a browser cookie in the three test classes. |
| `ApiKeySessionAuthenticationTest` context (all 13 tests) | `TorgCodexSecurityConfig` imports the editorial chains (as in production); the slim test context lacked their outbound ports. | Mock `EditorialIdentityPort` and `EditorialPublicationResources` in the test context; without an identity provider the editorial chains deny every admin request. |
| `WebPageMetricsTest` expected `204` from anonymous `/admin/notifications/stream` | Unauthenticated `/admin` is now refused without an editorial login (FR-001/FR-013). | Expect `403`; the request is still excluded from page metrics. |
| `CatalogBrowseServiceTest.groupDetailListsOnlyAccessibleMembersSortedByNameWithCanonicalLinks` (run 1 only) | Pre-existing flaky test: two perks named `Alpha` get random UUIDs and the canonical slug suffix goes to the larger UUID. | Not changed (unrelated to this feature); passed in the final run. |

## End-to-end scenario

Use the [behavior contract](contracts/editorial-behavior.md) and [REST contract](contracts/admin-catalog.openapi.yaml). Configure a local Keycloak realm using test-only credentials, a separate admin browser client and API audience, and short-lived roles-bearing credentials. Create two synthetic publications `fixture-a`/`fixture-b` and identities for chief (`ROLE_CHIEF_EDITOR`), A-only (`ROLE_EDITOR_fixture-a`), A+B (both publication roles), and non-editor (neither role form). Provide a free-tier record with both positive and negative B conditions, a paid-only A record, shared A+B records with and without DRM markers, and one example of each collection type. Provision both role-backed publication permissions needed to edit the free-tier example; include a role without its corresponding UMA scope in the denial fixtures.

| Action | Expected outcome |
|---|---|
| Open `/admin` and a normal Codex page without admin sign-in | Only `/admin` prompts for OIDC. Reader anonymous access and DriveThruRPG sign-in still work. |
| Call admin operations with no token, a reader credential, a wrong-audience or expired token, or an ID token. Then exercise the plain access-token UMA challenge and retry with an RPT | Invalid credentials get programmatic denials. A scoped role alone does not grant source or write access. A valid RPT with the same permissions as the browser session produces the same authorized results. Challenges do not reveal hidden records or required marker publications. |
| As A-only and A+B editors, search for, read, validate, and try to save A+B records with and without DRM markers, and an A record with a B marker | A-only sees no editorial result on either surface, including browser preview. A+B sees all source, regardless of reader ownership. A-only can still edit a marker-free A-only record. |
| POST a permitted draft to the API, then submit it with an invalid condition and with a browser-only ownership parameter | Valid input returns `{"valid":true}` without saving or rendering. Invalid changes return safe errors; browser-only parameters are rejected. |
| In US5, insert positive and negative B markers, then toggle the separate browser preview between non-owner and owner | Both passages stay unchanged in the Markdown source. Each preview displays only the applicable passage, matching its ordinary reader view of the saved record. Simulation cannot access related records or alter a reader session. A B marker submitted by an A-only editor is denied on either surface. |
| Change unrelated Markdown, refresh the preview, and save and reopen | Untouched Codex markup survives exactly. Preview on its own does not write or replace the draft, and there is no client-rendered or locally stored preview fallback. |
| Create a publication as chief, add a paid entry, edit one record of every category, and update the four collection types | Data and audit survive reopening. Membership changes never delete catalog entries or expose reader-inaccessible members. Rename a target and confirm existing links and slug-backed references still work. |
| Open the same record twice; save one copy and submit the old revision | No overwrite or partial change. The still-authorized editor can reconcile the stale draft. |
| Remove an OIDC role while a browser session and API credential are valid; exercise expiry and renew without that role | The old role need not disappear immediately. Expired credentials cannot authorize access; activity alone cannot extend the browser's role snapshot. Renewed credentials without the role cannot read, validate, preview, or save the restricted draft, and denial does not echo protected source. Reader state is unchanged. |
| Inspect audit and account lifecycle using the documented operational access with a test clock | Authorized reviewers see actor UUID, target, time, action and revision; editors cannot read the audit via either surface. Verify one unique identity row per `(issuer, subject)`. Run the account jobs with `--torg.codex.job=<name>`. Closing the synthetic account blocks editorial use, and the mapping and audit remain until the three-year deadline. Verify deletion together at the deadline unless retention is on hold, with no change to catalog records. |

For SC-001, give five representative editors the same kind of pre-seeded correction without coaching. Record first-attempt completion and elapsed time per editor; at least four must locate, format with the toolbar, preview, save, and reopen the entry within three minutes.

Status 2026-12-02: T050 is pending. The usability study has not been performed, so SC-001 is not claimed.
