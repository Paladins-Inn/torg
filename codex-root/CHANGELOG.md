# Changelog: Torg Codex (`codex-root`)

All notable changes of the Torg Codex modules. Each version has the subsections Breaking Features, Features,
Bugfixes and Chores (constitution, section 7); commits follow Conventional Commits.

## Work in Progress

### Chores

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
