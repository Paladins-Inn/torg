# Changelog: Delphi Council Information System (`dcis-root`)

All notable changes of the DCIS modules. Each version has the subsections Breaking Features, Features, Bugfixes and
Chores (constitution, section 7); commits follow Conventional Commits.

## Work in Progress

### Features

* Log field `sessionId` from the core module `torg-observability` (ADR-022): every log line of
  a request carries the correlation id of the session (the `traceId` of its first request) or, without a session, the
  `traceId` of the request. Support finds all log lines of one user session; the HTTP session id is never logged.

### Bugfixes

* The GitHub workflow `dcis-container.yml` has failed since 2026-12-15 before its build. The following faults are
  fixed:
  * The version step evaluated `dcis-root/dcis/pom.xml` outside the Maven reactor, where Maven cannot resolve the
    imported bill of materials (BOM) `torg-root`. The step now evaluates the version inside the reactor.
  * On a runner with an empty local repository, Maven failed with a `ClassCastException`, because
    `spring-cloud-contract-maven-plugin` was a build extension. The shared parent now binds its goals without the
    extension (see `core-root/CHANGELOG.md`).
  * The build job uploaded `dcis.jar`, but the build produces `app.jar`. The job now uploads `app.jar`.
  * The former `Dockerfile` fitted no build context: it copied the legal files from the repository root and
    `target/app.jar` from the module. The `Dockerfile` and the `.dockerignore` are now copies of those of
    `torg-codex` with the labels of `dcis`, and the workflow uses `dcis-root/dcis` as build context. The image
    contains only `/app.jar`. It no longer contains `LICENSE`, `CODE_OF_CONDUCT.md`, `CONTRIBUTING.md`, and
    `SECURITY.md`; the licence stays in the label `org.opencontainers.image.licenses`.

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
