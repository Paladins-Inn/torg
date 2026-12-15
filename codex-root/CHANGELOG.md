# Changelog: Torg Codex (`codex-root`)

All notable changes of the Torg Codex modules. Each version has the subsections Breaking Features, Features,
Bugfixes and Chores (constitution, section 7); commits follow Conventional Commits.

## Work in Progress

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

### Chores

* Version 1.4.0-SNAPSHOT.
* Spring Cloud 2026.0.0 with Spring Cloud Stream; the RabbitMQ and binder auto-configurations are excluded by
  default, profile-expression documents in `application.yaml` select the exclusions for `redis`, `messaging` and
  both.

* Redis session store prepared but switched off (ADR-027): `application.yaml` excludes the Spring Session and
  Spring Data Redis auto-configurations that the shared parent now brings. The Torg Codex keeps its sessions in the
  servlet container until the background library sync (ADR-023) supports a shared session.
* Session classes `ApiKeyAuthenticationToken`, `DrivethruToken` and `DriveThruResource` declare a fixed
  `serialVersionUID`, so serialized sessions stay readable across releases.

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
