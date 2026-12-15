# Changelog: Delphi Council Information System (`dcis-root`)

All notable changes of the DCIS modules. Each version has the subsections Breaking Features, Features, Bugfixes and
Chores (constitution, section 7); commits follow Conventional Commits.

## Work in Progress

### Chores

* Redis session store switched off (ADR-027): `application.yaml` excludes the Spring Session and Spring Data Redis
  auto-configurations that the shared parent now brings; sessions stay in the servlet container.
