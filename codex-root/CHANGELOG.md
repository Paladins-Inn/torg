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
