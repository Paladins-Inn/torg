# Changelog: Delphi Council Information System (`dcis-root`)

All notable changes of the DCIS modules. Each version has the subsections Breaking Features, Features, Bugfixes and
Chores (constitution, section 7); commits follow Conventional Commits.

## Work in Progress

### Features

* Log field `sessionId` from the core module `torg-observability` (ADR-022): every log line of
  a request carries the correlation id of the session (the `traceId` of its first request) or, without a session, the
  `traceId` of the request. Support finds all log lines of one user session; the HTTP session id is never logged.

### Chores

* Integration tests run against PostgreSQL 19 (`postgres:19-alpine`) instead of 17.
* The JaCoCo coverage gate comes from the shared parent `spring-boot-starter-parent` (ADR-039); `dcis` no longer
  declares its own.

## Version 1.4.0 (2026-12-15)

### Chores

* The container starts the JVM with `-Dio.netty.transport.noNative=true`: Netty (Lettuce, Reactor Netty) uses its Java
  transport and loads no native library, so Java 25 no longer warns about restricted `System::loadLibrary` calls.
* Redis session store switched off (ADR-027): `application.yaml` excludes the Spring Session and Spring Data Redis
  auto-configurations that the shared parent now brings; sessions stay in the servlet container.
* Messaging switched off: `application.yaml` also excludes the RabbitMQ and Spring Cloud Stream auto-configurations
  of the shared parent (Spring Cloud 2026.0.0); DCIS opens no broker connection.
* The source repository moved to https://github.com/Paladins-Inn/torg: the `org.opencontainers.image.source` label of
  the `dcis` image points there.
