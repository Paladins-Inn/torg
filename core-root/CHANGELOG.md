# Changelog: Torg core (`core-root`)

All notable changes of the shared Torg core modules. Each version has the subsections Breaking Features, Features,
Bugfixes and Chores (constitution, section 7); commits follow Conventional Commits.

## Work in Progress

### Features

* `spring-boot-starter-parent` carries `spring-boot-starter-session-data-redis` (and its test starter) for an
  optional Redis session store (ADR-027). Applications exclude its auto-configuration in `application.yaml` and opt
  in per application.
