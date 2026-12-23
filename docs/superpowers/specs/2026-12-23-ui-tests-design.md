# Automated UI Tests (Design)

Status: approved by the user, 2026-12-23. To-do #4 of the user.

## Intent

The applications have many MockMvc tests, but no test looks at a page in a real browser with a real login. Two kinds
of error stay invisible today:

* a role sees data that it must not see, or misses data that it must see, after the real OIDC login, the session, and
  the htmx requests have run;
* a list, a tile, or a form breaks on a phone or a tablet: it overflows to the side, hides a control, or stacks wrongly.

UI tests close this gap. They start with the Delphi Council Information System (DCIS), because its role model is the
richest. The Torg Codex and Torgen use the same tooling later. The tests also produce screenshots for the user
documentation as a by-product. The UI tests are the safety net for the later upgrade from htmx 2 to htmx 4 (to-do #5,
which depends on #4).

## Goals

1. **Role matrix of the DCIS.** Tests prove, after a real login, what each role sees:
   * a **handler** sees and edits their own operatives, and does not get edit controls for operatives of others;
   * a **commander** sees their own reports, briefings, and debriefs;
   * an **anonymous** visitor sees only public information;
   * history entries are visible by their type (`HistoryType`): `public` for everyone, `private` for `ADMIN`, `JUDGE`,
     `ORGA`, the creator, and the user who controls the data object, `secret` for `ADMIN`, `JUDGE`, and `ORGA` only.
2. **Display on devices.** Lists, tiles, and forms are checked on a phone, a tablet, and a desktop viewport.
3. **DOM rules, no image comparison.** Every check is a rule on the rendered page (approach A of the conversation):
   an element is visible or absent, the page does not scroll sideways, tiles stack or sit side by side as the
   breakpoint demands, and form fields lie inside the viewport and can be used.
4. **Screenshots for the user documentation.** A dedicated Maven profile writes screenshots into the Antora module
   `ROOT`, below `docs/modules/ROOT/images/<app>/`, in a hierarchy that user pages can include directly.
5. **Shared tooling.** The browser fixture, the device list, the screenshot writer, and the OIDC stand-in live in
   `torg-test-support`, so that DCIS, the Torg Codex, and Torgen use the same base.
6. **Documentation.** A new ADR (draft: ADR-058), a new kind of test "UI test" in the concept `testing.adoc`, and the
   module table of the constitution for `torg-test-support`.

## Non-goals

* No screenshot comparison (visual regression). Screenshots are never asserted.
* No executable Gherkin. The feature files under `docs/modules/arc42/attachments/bdd/` stay the reference for the
  scenarios; the UI tests name the feature that they cover in their Javadoc.
* No UI tests for the Torg Codex and Torgen in this increment. Torgen has no UI yet.
* No WebKit or Firefox in this increment. Chromium with device emulation covers layout and breakpoints; a real Safari
  engine is a later option.
* No change of the existing CDP-based browser tests of the Torg Codex (`CdpBrowser` and the `*BrowserTest` classes).
  A migration to the new tooling is a later decision of the user.
* No tests against a deployed system. Smoke tests stay as they are.

## Anti-goals

* Flaky tests. A UI test that fails without a code change is a defect of the test.
* Tests that skip silently. The existing browser tests skip when no Chrome is installed
  (`Assumptions.assumeTrue(chrome != null, ...)`). A UI test MUST fail when its browser is missing, so that a CI run
  without a browser is red, not green.
* A normal build that changes files in the Git tree. Screenshots are written only in their own profile.
* A second security path for tests. The application runs its normal security chains; only the identity provider is a
  stand-in.

## Constraints

* Constitution: synthetic data only, deterministic tests, 100 % line, branch, and method coverage, JUnit 5, AssertJ,
  Mockito; functions of a core module are tested only in that module (ADR-022); tests of `torg-test-support` stay in
  `torg-test-support`.
* `torg-test-support` is used in test scope only and depends on no `codex*` or `dcis-*` module (ADR-033).
* ADR-050: few Spring test contexts. All UI tests of an application share one context through one abstract base class.
* ADR-012 and the concept `wiremock.adoc`: external HTTP services are mocked. The Keycloak Admin REST API of the DCIS
  (ADR-056) stays off in the UI tests (no `SSO_ADMIN_CLIENT_ID`) or is mocked with WireMock.
* The DCIS reads roles from the group claim (`dcis.security.group-claim`, default `groups`) through
  `KeycloakGroupAuthoritiesMapper` and syncs user profiles through `UserProfileSyncAuthoritiesMapper` (ADR-056). The
  profile takes the roles of the token at every login, so the roles of a persona come only from its `groups` claim.
  The profile is found by issuer and subject of the ID token.
* The synthetic data of `dcis-data-test` is guarded (`ChangelogGuardTest`, manifest and identity files), and its
  applied changesets are immutable. The Testcontainers PostgreSQL is one static container for all test contexts of
  the module (`TestcontainersConfiguration`), so rows that a test changes are seen by every later test.
* The faction (tenant, ADR-043) of a session lives in the session (`FactionSelection`) and defaults to
  `delphi-council`. The page `POST /faction` changes it.
* `DcisSecurityConfig.PUBLIC_PAGES` makes operatives, factions, missions, user profiles, their history fragments, and
  the articles public. Briefings, debriefs, reports, notes, and the pages of commanders need a login.

## Approaches

1. **Playwright for Java with its pinned Chromium (chosen).** Built-in device profiles (viewport, pixel ratio, touch),
   auto-waiting locators that suit htmx swaps, ready assertions (`assertThat(locator).isVisible()`), and screenshots.
   The browser version is bound to the Playwright version and therefore the same on every machine. The browser runs on
   the host, so the application, the browser, and the OIDC stand-in all use `localhost`, and the issuer URL is the
   same for the browser and the application.
2. **Selenium with the browser in a Testcontainer.** Identical pixels on every machine, which only matters for image
   comparison, a non-goal. The browser in the container reaches the OIDC stand-in under another host name than the
   application, so the issuer no longer matches. More boilerplate and explicit waits. Rejected.
3. **Extend the own CDP client `CdpBrowser` into `torg-test-support`.** No new dependency, but waiting, device
   emulation, and locators would be built and maintained by hand, and the browser is whatever Chrome a machine has
   installed. Rejected.

## Design

### Test Stack

* **Application:** `@SpringBootTest(webEnvironment = RANDOM_PORT)` with the Testcontainers PostgreSQL of the
  application and the synthetic data of `dcis-data-test`.
* **Identity provider:** `no.nav.security:mock-oauth2-server` as a library inside the test JVM, on a free local port.
  The application gets the issuer `http://localhost:<port>/<issuer-id>` through the normal properties of
  `application-sso.yaml` (`SSO_ISSUER`, `SSO_CLIENT_ID`, `SSO_CLIENT_SECRET`, `SSO_API_AUDIENCE`). A test signs in as a
  persona: the stand-in issues tokens with the subject, `preferred_username`, and `groups` claim of that persona.
* **Browser:** Playwright for Java, Chromium, headless. One browser per test JVM, one browser context per test, so
  cookies and sessions never leak between tests.
* **Devices:** a fixed list in `torg-test-support`: `phone` (Playwright profile of a current Pixel phone), `tablet`
  (an iPad profile, portrait), and `desktop` (1366 × 768). The concrete profiles are the builder's call; the three
  names are fixed, because the screenshot paths use them.

### Shared Module `torg-test-support`

New package `de.paladinsinn.torg.core.test.ui` with, as a sketch:

| Part | Purpose |
| :--- | :--- |
| `UiBrowser` | Starts Playwright and Chromium once per JVM and closes them at the end; fails with a clear message when the browser cannot start. |
| `UiDevice` | The device list (`phone`, `tablet`, `desktop`) with the Playwright options of each. |
| `OidcStandIn` | Wraps `mock-oauth2-server`: start, stop, issuer URL, and the login of a persona (subject, user name, groups). |
| `Persona` | A synthetic user: subject, user name, display name, groups. |
| `LayoutRules` | Reusable DOM rules: no horizontal overflow, element inside the viewport, number of tile columns, control visible or absent. |
| `UiScreenshots` | Writes a screenshot only when the profile is active, to `<app>/<area>/<page>-<role>-<device>.png`. |

The module gets its own tests for these parts, with a small static page or an embedded HTTP server, and reaches
100 % coverage there. The applications do not test these parts again.

### DCIS UI Tests

* One abstract base class `DcisUiTestSupport` holds the shared configuration (one Spring context, the OIDC stand-in,
  the browser). The test classes are Failsafe tests named `*UiIT`.
* **Personas:** anonymous, handler A, handler B, commander, orga, judge, and admin. Each persona except anonymous
  signs in with its own subject, user name, and `groups` claim (`handler`, `commander`, `orga`, `judge`, `admin`);
  `dcis.security.role-group-parent` stays empty in the UI tests.
* **UI data of their own (my call).** The existing profiles of `dcis-data-test` cannot be used. They carry the issuer
  `https://sso.example.test/realms/synthetic`, while the stand-in issues `http://localhost:<random port>/<id>`, so a
  login would not find them and would create a new profile or fail on the taken user name. A fixed port would make
  parallel builds on one machine collide. Rewriting the existing rows would leak into every other test of the shared
  container. The UI tests therefore insert data of their own when the shared base class starts, using the issuer of
  the running stand-in, and remove it when the test JVM ends. This is the pattern "own rows for a special case" of
  `testing.adoc`. `dcis-data-test` and its count assertions stay unchanged.
* **Content of the UI data:** one profile per persona; operatives of handler A and handler B, one of them with a
  profile that is not publicly visible (`HiddenProfiles`); a mission with a briefing, a debrief, and a report of the
  commander with participations of handler A; history entries of the types `public`, `private`, and `secret` on one
  operative and on one report; and enough entries with long names to fill a list page on a phone. All UI data lives
  in one faction of its own, and every persona selects it with `POST /faction` after the login, as a user does.
* **Source of the expected results (my call).** The tests check the current rules of the code, the ADRs, and the
  data object pages of `04_solution_strategy/dcis/`. Where a feature file under `attachments/bdd/dcis/` says
  something else, the builder lists the difference for the user and does not test the feature file.
* **Matrix tests:** parameterised tests, one row per cell of role × page × expected visibility. Each gated element is
  checked in at least two states, one that shows it and one that hides it (censoring proof of the constitution,
  applied to visibility).
* **Device tests:** for each list, tile, and form page of operatives, reports, briefings, and debriefs, the device
  tests apply `LayoutRules` on `phone`, `tablet`, and `desktop`.

### First Increment

| Area | Pages | Roles | Devices |
| :--- | :--- | :--- | :--- |
| Operatives | list with tiles, detail, form | anonymous, handler A, handler B, admin | phone, tablet, desktop |
| Reports | list with tiles, detail, form | anonymous, commander, handler A, admin | phone, tablet, desktop |
| Briefings | list with tiles, detail, form | anonymous, commander, handler A | phone, tablet, desktop |
| Debriefs | list with tiles, detail, form | anonymous, commander, handler A | phone, tablet, desktop |
| History | history fragment on a detail page | anonymous, creator, controlling user, orga, judge, admin | desktop |

Notes on the pages (my calls):

* A **tile** is a tile on a list page (`*Tile.jte` inside the results fragment). There is no tile page of its own.
  The htmx fragments `/note-tile` and `/mission-tile` inside the report and briefing forms count as part of the form.
* The **debrief form** is `/briefings/{id}/debrief/new` and the edit page of a debrief. Where an area has no list
  page of its own, the builder uses the page that lists it, for example the debriefs on the briefing detail page.
* **Anonymous on pages with a login:** for briefings, debriefs, and reports, the anonymous row asserts the redirect
  to the login of the stand-in. These rows write no screenshot.

### Screenshots

* Maven profile `ui-screenshots`. Without it, `UiScreenshots` writes nothing.
* Target directory: `docs/modules/ROOT/images/<app>/<area>/<page>-<role>-<device>.png`, for example
  `docs/modules/ROOT/images/dcis/operatives/list-handler-phone.png`. The profile passes the directory as a system
  property, resolved from the root of the reactor.
* User pages include them with `image::dcis/operatives/list-handler-phone.png[...]`. The pages
  `for-gamers/dcis-*.adoc` are the first users.
* A screenshot shows synthetic data only.

### Build and CI

* The UI tests run in the normal `./mvnw clean verify` (Failsafe). So do the tests of the UI tooling in
  `torg-test-support`, so every build of `core-root` needs the browser too.
* **Opt-out property (user decision).** The property `torg.ui-tests.skip` skips the UI tests and the browser-based
  tests of `torg-test-support`. Its default is the value of `skipTests`, so `-DskipTests` skips them as before, and
  `-Dtorg.ui-tests.skip=true` skips only them in a quick local build. Without the property, a missing browser fails the
  build (no silent skip, ADR-058). The parents give `skipTests` the default `false`, so that the expression
  `${skipTests}` always resolves.
* Playwright downloads Chromium on first use into its cache directory. Every workflow that runs tests
  (`maven-packages.yml`, the container workflows of the applications, and `sonarqube-cloud.yml`) installs the browser
  in a step of its own and caches the directory. No workflow sets `torg.ui-tests.skip`.
* Dependabot updates Playwright like any other dependency; a new Playwright version brings a new Chromium.

### Documentation

* **ADR-058** "Automated UI Tests with Playwright" in `docs/modules/arc42/pages/09_architecture_decisions/`, with the
  link attribute in `_include.adoc`, the entry in `_nav.adoc`, and the ADR index of the constitution.
* **Concept `testing.adoc`:** new row "UI test" in the table "Kinds of Tests", a section on personas, devices, and
  screenshots, and a short example.
* **Constitution:** the module table names Playwright and `mock-oauth2-server` among the allowed dependencies of
  `torg-test-support`; version bump of the constitution.
* **User documentation:** the DCIS pages in `for-gamers/` include the first screenshots.
* **arc42:** a quality scenario in `10_quality_requirements.adoc` ("a role sees exactly its data on phone, tablet,
  and desktop") and a risk in `11_technical_risks.adoc` (browser download in CI, runtime of the UI tests).

## Left to the Builder

* The concrete Playwright device profiles and the Playwright and `mock-oauth2-server` versions.
* The DOM rules in detail, for example how the number of tile columns is measured.
* Where the synthetic data for the matrix lives, within the rule of `testing.adoc`.
* How the screenshot directory is passed from Maven to the test.
* The order of the work packages, as long as each commit leaves the reactor buildable.
