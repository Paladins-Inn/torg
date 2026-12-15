# Changelog: Delphi Council Information System (`dcis-root`)

All notable changes of the DCIS modules. Each version has the subsections Breaking Features, Features, Bugfixes and
Chores (constitution, section 7); commits follow Conventional Commits.

## Work in Progress

### Chores

* Redis session store switched off (ADR-027): `application.yaml` excludes the Spring Session and Spring Data Redis
  auto-configurations that the shared parent now brings; sessions stay in the servlet container.
* Messaging switched off: `application.yaml` also excludes the RabbitMQ and Spring Cloud Stream auto-configurations
  of the shared parent (Spring Cloud 2026.0.0); DCIS opens no broker connection.
