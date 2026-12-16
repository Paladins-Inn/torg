# Changelog: Torg Codex (`codex-root`)

All notable changes of the Torg Codex modules. Each version has the subsections Breaking Features, Features,
Bugfixes and Chores (constitution, section 7); commits follow Conventional Commits.

## Work in Progress

### Features

* Log field `sessionId` from the core module `torg-observability` (ADR-022): every log line of
  a request carries the correlation id of the session (the `traceId` of its first request) or, without a session, the
  `traceId` of the request. Support finds all log lines of one user session; the HTTP session id is never logged.
* SLO buckets `1500ms`, `2s`, `3s`, and `5s` for `http.server.requests` (previously `2s` and `3s`): the share of
  requests within the response time limits of US02 (1.5 s, 2 s, and 5 s) is now measurable.
* Grafana dashboard for administrators (`docs/modules/ROOT/attachments/grafana-dashboard.json`): CPU, memory, the
  Hikari pool, active sessions by sign-in, HTTP requests by status, catalog retrievals by category, and the response
  time SLAs for web, API, and Discord.
* Reader views of the file-based articles are counted per article as `torg.codex.article.views{slug}` (ADR-045).
  Only existing articles are counted, so the tag values stay bounded by the article files.
* The facets of the reader filter panel collapse into a native `<details>` disclosure (ADR-020). The search field,
  the loading indicator, and **Reset** stay visible; the summary **Filters** shows the number of active facet and tag
  values, and htmx result updates refresh it with an out-of-band swap. The panel is open when a value is active.
  Clearance and cosm stand side by side from the `md` breakpoint.
* `CatalogBrowseQuery.browseMembers` returns the members of a spell list, miracle list, power list, or perk group as
  a table of the member area (`CatalogArea.memberArea()`). The table contains only granted members of a readable
  list (ADR-019), and its facet options come only from these members. The method records no usage.
* Discord: `/codex list` has the optional option `subarea` with autocomplete (ADR-038). For spell lists, miracle
  lists, power lists, and perk groups, it lists the readable members of one list through
  `CatalogBrowseQuery.browseMembers`; the title names the list and links to its detail page. The lookup of the list
  counts one view of the list. Other areas, and `cosm` for spells, miracles, or powers, get a private hint.
* Catalog tables and the publication tiles with more than `250` matching entries are paginated in the web adapter
  (ADR-021): URL parameters `page` and `size` (`50`, `100`, `250`, `500`, `1000`, `all`; default `100`), a bar with
  page links and an **Entries per page** selector, and htmx page updates with `hx-push-url`. A valid `size` is stored
  as session attribute `torg.codex.catalog.pageSize` and applies to all tables of the session (ADR-027); reading
  without a size choice creates no session.
* The detail pages of spell lists, miracle lists, power lists, and perk groups show their members in the category
  table of the member area below the description (ADR-021, ADR-040), with the shared filter panel and results
  fragments. Sorting, search, filters, and pages stay on the detail URL; htmx table updates get the results fragment
  with `Vary: HX-Request`. The list is a fixed, hidden filter, the members start sorted by name, and every request
  counts one view of the list. The former link list of the members is removed.

### Bugfixes

* With the Redis session store (profile `redis`), the end of a notification stream (`GET /notifications/stream`,
  `GET /admin/notifications/stream`) no longer fails with HTTP 500. The stream ends after sign-out or together with
  the session, and then the container dispatches the request again (`ASYNC`). Spring Session saved the deleted
  session again and failed with `IllegalStateException: Session was invalidated`. The request was recorded as
  `uri="/error"`, `status="500"` with a duration of up to 30 minutes, which broke the web SLA of the Grafana
  dashboard. `application-redis.yaml` now sets `spring.session.servlet.filter-dispatcher-types` to `request, error`
  (ADR-024, ADR-027).
* `SyncActionsBrowserTest` no longer fails at random: the cancel test waits until `notifications.js` is loaded before
  it clicks **Cancel sync**. Before, the click could come while the page was still loading its scripts and had no
  click handler.
* `DriveThruRPGServiceParallelLoadTest.ignoresFailuresOfSpeculativePagesBehindTheEnd` no longer fails at random: it
  waits until its executor has finished the speculative page requests before it checks the request for page 3.
  Before, the check could run while that request was still on its way, which happened in 42 of 300 runs.
* The GitHub workflows `torg-codex-container.yml` and `torg-codex-db-update.yml` have failed since 2026-12-15 before
  their build. The following faults are fixed:
  * The version step evaluated `codex-root/torg-codex/pom.xml` outside the Maven reactor, where Maven cannot resolve
    the imported bill of materials (BOM) `torg-root`. The step now evaluates the version inside the reactor (both
    workflows).
  * On a runner with an empty local repository, Maven failed with a `ClassCastException`, because
    `spring-cloud-contract-maven-plugin` was a build extension. The shared parent now binds its goals without the
    extension (see `core-root/CHANGELOG.md`; both workflows).
  * `torg-codex-container.yml` built the image with the repository root as build context, but the `Dockerfile`
    copies `target/app.jar` relative to the module. The build context is now `codex-root/torg-codex`.

### Chores

* The workflows `torg-codex-container.yml` and `torg-codex-db-update.yml` also start for changes of the root
  `pom.xml`, of `.mvn/`, of `mvnw`, and of themselves, and they build without the build cache (ADR-036). The database
  updater workflow also starts for changes of the POMs on the path from its modules to the root.
* `codex-root/torg-codex/build-and-push-images.sh` builds a release locally in one run: `./mvnw install -DskipTests`
  for `torg-codex` and its modules, the application image `quay.io/klenkes74/torg-codex-ng:<version>`, and the full
  database updater `quay.io/klenkes74/torg-codex-db-update:<version>` with `build-full-image.sh`. It pushes both
  images only after both builds succeeded, so the registry never holds only one of them.
* Request completion logs of `UserRequestLoggingFilter` follow the status (logging concept, ADR-022): successful
  requests at `DEBUG` (their volume is in `http.server.requests`), the domain outcomes `4xx` at `INFO`, and `5xx` and
  escaping exceptions at `WARN`. Production `INFO` logs no longer list every successful request.
* Integration tests run against PostgreSQL 19 (`postgres:19-alpine`) instead of 17, like the production database
  since 2026-12-15. `TestcontainersConfiguration` no longer takes the floating `postgres:latest`, and the CI check of
  the `torg-codex-db-update` image uses the same image.
* `torg-codex` has the JaCoCo coverage gate of the shared parent (ADR-039): 100 % line, branch, and method
  coverage, which the build did not check before.
* New tests cover the code of `torg-codex` that no test reached before. Unreachable branches are removed:
  `FilterFacetDescriptor` requires a dimension for a grouping facet, `CodexAuthController` rejects a referer with a
  backslash or a control character before it parses the referer, and `TorgCodexApplication.main` hands the exit code
  of a job to `launch(args, exit)`. The unused `EntitySummaryDto`, `EntityDetailDto`, two overloads of
  `TorgMappingSupport`, and convenience constructors of `NavContextViewModel`, `TableViewModel`, and
  `AuthPageViewModel` are removed.

## 1.4.0 (2026-12-15)

### Features

* Cluster events between replicas (ADR-003, ADR-023 amendment): the port `ClusterEventPort` delivers events to every
  replica. Without the profile `messaging` they stay in-process; with it they travel as JSON over Spring Cloud Stream
  (RabbitMQ binder) through the exchange `<prefix>.events` and the stream queue `<prefix>.cluster-events`. The
  application provisions nothing on the broker; a starting replica reads only the replay window (default 4 ×
  heartbeat). The prefix comes from `TORG_CODEX_MESSAGING_PREFIX` (default `torg-codex`).
* Replicated library sync registry (`LibrarySyncRegistry`): every replica keeps the state of all running library
  syncs from the cluster events (heartbeat interval `DRIVETHRU_LIBRARY_SYNC_HEARTBEAT`, default 10 s; stale timeout
  3 ×; replica id from `POD_NAME`).
* Session gauges `torg.codex.sessions.active` and `torg.codex.sessions.active.auth{auth=free-tier|api-key|oidc}`;
  with the profile `redis` they count the sessions in the shared session store.
* Notifications across replicas (ADR-024, amendment 2026-12-15): queued toasts, acknowledgements, authenticated-channel
  registrations and sign-outs travel as cluster events; every replica keeps an idempotent copy of the pending toasts
  and pushes new ones to its own SSE streams. Pending toasts expire `torg.codex.notifications.ttl`
  (`TORG_CODEX_NOTIFICATION_TTL`, default `1h`) after their creation; idle channels and authenticated-channel
  registrations expire after the same time instead of relying on `HttpSessionListener#sessionDestroyed`.
* The live library sync indicator follows the status changes of the library sync runs (`LibrarySyncRunChanged`)
  instead of an `HttpSessionAttributeListener`, which Spring Session does not call.
* `INFO` toasts use the gold of the separator line between sidebar and content with dark text (WCAG AA) instead of
  blue.
* Distributed library sync (ADR-023, amendment 2026-12-15): the background worker no longer writes the
  `HttpSession` and runs with an empty `SecurityContext`. It publishes its run as cluster state: at the start, as a
  heartbeat every `drivethru.library.sync.heartbeat-interval` (default 10 s) with every publication found so far and
  the customer id, and at once on every status change (completed, failed, sign-in required, cancelled). The filter
  `LibrarySyncMergeFilter` in the reader security chain merges newer run state into the session in the request
  thread.
* Watchdog and restart: a run without heartbeat for the stale timeout is marked interrupted on every replica; the
  reader's next request (or the browser's single automatic `POST /library/sync/resume`) restarts it with a newer
  epoch and keeps the publications found so far. Sign-out, a new sign-in with the same key (which attaches to the
  running sync) and a change of replica no longer end a run; a manual reload while a sync runs only reports that it
  runs.
* Cancel button for a running or interrupted library sync in the sidebar (`POST /library/sync/cancel`): the session
  loses the publication roles of the run at once, the worker confirms with its next heartbeat; cancelled runs never
  fill the library cache.
* Sync metrics `torg.codex.library.sync.active` (workers on this replica), `torg.codex.library.sync.ended{reason}`
  (`success`, `incomplete`, `failed`, `reauth-required`, `rejected`, `cancelled`, `stale`) and
  `torg.codex.library.sync.restarted`.
* Retried and skipped library pages (ADR-023, amendment 2026-12-15): `@Retryable` on
  `DriveThruRPGClient#getOrderProducts` (Spring Framework, `@EnableResilientMethods`) repeats a page after a timeout,
  a connection error, `5xx` or `429` after `drivethru.library.load.page-retry-delay` (default 20 s,
  `DRIVETHRU_LIBRARY_PAGE_RETRY_DELAY`), at most `drivethru.library.load.page-retries` times (default 2,
  `DRIVETHRU_LIBRARY_PAGE_RETRIES`). A page that still fails counts as empty: the run completes with the publications
  it found, warns the reader that some permissions may be missing and to sign in again in a few minutes, and the
  incomplete snapshot is not cached. A response that cannot be used and three undelivered pages in a row still fail
  the run.
* `application-redis.yaml`: with the profile `redis` the Torg Codex keeps its sessions in the Redis session store
  (`save-mode: on-set-attribute`, `flush-mode: on-save`, `repository-type: default`).

### Bugfixes

* A browser that closes a page with an open notification stream no longer causes `ERROR` logs:
  `CodexExceptionAdvice` handles `AsyncRequestNotUsableException` at `DEBUG` and renders no error page into the
  unusable response.

### Chores

* Version 1.4.0.
* The container starts the JVM with `-Dio.netty.transport.noNative=true`: Netty (Lettuce, Reactor Netty) uses its Java
  transport and loads no native library, so Java 25 no longer warns about restricted `System::loadLibrary` calls.
* Spring Cloud 2026.0.0 with Spring Cloud Stream; the RabbitMQ and binder auto-configurations are excluded by
  default, profile-expression documents in `application.yaml` select the exclusions for `redis`, `messaging` and
  both.

* Redis session store prepared and opt-in (ADR-027): `application.yaml` excludes the Spring Session and Spring Data
  Redis auto-configurations that the shared parent now brings; the profile `redis` lifts the exclusion. Without it
  the Torg Codex keeps its sessions in the servlet container.
* Session classes `ApiKeyAuthenticationToken`, `DrivethruToken` and `DriveThruResource` declare a fixed
  `serialVersionUID`, so serialized sessions stay readable across releases.
* The source repository moved to https://github.com/Paladins-Inn/torg: the `org.opencontainers.image.source` labels
  of the `torg-codex` and `torg-codex-db-update` images and the accessibility concept point there.

## 1.3.1 (2026-12-15)

### Features

#### Catalog: new publications and publication supplements

New catalog entries per publication and type (proprietary data loads, ADR-037).

| Publication | Threats | Perks | Items | Vehicles | Shards | Races | Power lists |
|---|---:|---:|---:|---:|---:|---:|---:|
| Free RPG Day Special | 8 | – | 6 | – | – | – | – |
| Nile Empire Digital Only Set (supplement) | – | – | – | – | – | – | – |
| Session Zero | – | – | – | – | – | – | – |
| Pan-Pacifica - Operation Soft Sell | 50 | 3 | – | 3 | – | 1 | 1 |
| Delphi Missions: Pan-Pacifica | 24 | – | 6 | 5 | 2 | – | – |
| Dr. Y and the Jiangshi & Kanawa Operations | 7 | – | – | 1 | – | – | – |
| GenCon Adventures | 15 | – | 1 | – | – | – | – |
| **Total** | **104** | **3** | **13** | **9** | **2** | **1** | **1** |
