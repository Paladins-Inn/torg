# Changelog: Delphi Council Information System (`dcis-root`)

All notable changes of the DCIS modules. release-please writes the entries of each release from the Conventional
Commits (ADR-048). The entries up to the first automated release were written by hand.

## [2.0.1](https://github.com/Paladins-Inn/torg/compare/dcis/v2.0.0...dcis/v2.0.1) (2026-12-19)


### Dependencies

* bump the maven-minor-and-patch group with 15 updates ([#13](https://github.com/Paladins-Inn/torg/issues/13)) ([18eec88](https://github.com/Paladins-Inn/torg/commit/18eec88af8bbc9a88f0d23233057cb006c4162bc))

## [2.0.0](https://github.com/Paladins-Inn/torg/compare/dcis/v2.0.0-SNAPSHOT...dcis/v2.0.0) (2026-12-17)


### ⚠ BREAKING CHANGES

* **dcis:** the database updater needs LIQUIBASE_DEFAULT_SCHEMA=dcis and an existing schema dcis; local databases with tables in public are set up anew.
* modules and consumers build on torg-parent and import the BOMs; torg-root is no parent any more.
* the shared parent lives in spring-boot-starter-parent/ and no longer imports torg-root; modules that inherit it import the BOM themselves. Versions and module changelogs are no longer changed by hand.
* **core:** modules that inherit the shared parent reference version 5.0.0-SNAPSHOT instead of 4.2.0.

### Features

* **core:** the shared parent has a SemVer version of its own ([547aa3d](https://github.com/Paladins-Inn/torg/commit/547aa3d5e855f7e3b8041d84d601ca5f3ad08a97))
* **dcis:** all database objects of DCIS live in the schema dcis ([5d5ce05](https://github.com/Paladins-Inn/torg/commit/5d5ce05d1c7465012d8f8431b225a780a869a576))


### Bugfixes

* **build:** always run install and deploy for modules restored from the build cache ([6b1adbf](https://github.com/Paladins-Inn/torg/commit/6b1adbf5bd7abdecd5fc76575a13130323ef684f))
* **dcis:** dcis uses the test data of its own version ([42b1d7c](https://github.com/Paladins-Inn/torg/commit/42b1d7c570bea2985963242e08bb44e1ba3336d1))


### Dependencies

* application images use eclipse-temurin:25-jre-alpine instead of Amazon Corretto ([2bcd41e](https://github.com/Paladins-Inn/torg/commit/2bcd41ebe262e95fa314a345878bd59aeabcd907))


### Build

* build parent torg-parent and BOMs for the release components ([4707b2b](https://github.com/Paladins-Inn/torg/commit/4707b2ba189a9e5bbc8b64634e22669892854496))
* release-please manages the versions of the release components ([138d138](https://github.com/Paladins-Inn/torg/commit/138d138c4de89ef3ce52312dff2f2c6f4557670b))

## 2.0.0 (Changes Recorded by Hand Before the Release Automation)

### Breaking Features

* `dcis-root` has the parent `torg-parent` instead of `torg-root` (ADR-048). The versions of its modules come from the
  new BOM `dcis-bom`, the versions of the core and Torg Codex modules from `torg-core-bom` and `codex-bom` in the
  versions `core.version` and `codex.version`. `dcis` imports the three BOMs instead of `torg-root`. Every module runs
  the JaCoCo coverage gate and Failsafe, as `dcis` does. `dcis` now runs Checkstyle too, and its findings are fixed.

* The application `dcis` no longer migrates the database at startup (ADR-047): `liquibase-core` left its runtime
  classpath, and `application.yaml` has no `spring.liquibase` properties. The database updater applies the schema
  before every rollout. The master `db/changelog/dcis-app.changelog-master.yaml` of the application is gone; its
  content (the DCIS changelogs plus the changelog of `torg-images`) is now the schema master
  `db/changelog/dcis-schema.changelog-master.yaml` in `dcis-data`. The file names of all changesets stay unchanged
  (`db/changelog/...`), so existing databases apply nothing again.

### Features

* New module `dcis-data-test` with synthetic test data (four invented operatives of two invented players) and the
  test master `db/changelog/dcis-test.changelog-master.yaml` (schema first, data at the end). Other modules use it
  in test scope only. It brings an order guard, a changelog guard, and a scope check.
* New module `dcis-data-open` for open data, which is empty for now: the open master
  `db/changelog/dcis-open.changelog-master.yaml`, an order guard, a changelog guard, a scope check, and the
  Dockerfile of the data image `dcis-data-open` (`FROM scratch`, `/data/db/...`, `/data/torg-data.yaml`, OCI label
  `de.paladins-inn.torg.schema-versions` from the Maven property `torg.data.schema-versions`).
* `dcis-data` has a Dockerfile for the schema image `dcis-data-schema` (`FROM scratch`, `/schema/db/...`,
  `/schema/lib/dcis-data.jar`). Maven assembles its build context in `target/image`.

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
* A local `./mvnw clean install` now installs the DCIS modules also when the build cache restores them. Before,
  `~/.m2/repository` could keep an older version of a module, and the private repository `torg-data-closed` built against
  it (see `core-root/CHANGELOG.md`).

### Chores

* `dcis-data` holds `liquibase-core` in scope `provided` and the Liquibase starter in test scope only. The tests of
  `dcis` build the schema with the test master of `dcis-data-test`
  (`dcis/src/test/resources/config/application.yaml`).
* The tests use invented account names (`tester42`, `test-player-a`) instead of a real account name.
* The workflow `dcis-container.yml` also starts for changes of `codex-domain` and `codex-root/pom.xml`, which the
  DCIS uses, of the root `pom.xml`, of `.mvn/`, of `mvnw`, and of itself. It builds without the build cache
  (ADR-036).
* Integration tests run against PostgreSQL 19 (`postgres:19-alpine`) instead of 17.
* The JaCoCo coverage gate comes from the shared parent `spring-boot-starter-parent` (ADR-039); `dcis` no longer
  declares its own.

## 1.4.0 (2026-12-15)

### Chores

* The container starts the JVM with `-Dio.netty.transport.noNative=true`: Netty (Lettuce, Reactor Netty) uses its Java
  transport and loads no native library, so Java 25 no longer warns about restricted `System::loadLibrary` calls.
* Redis session store switched off (ADR-027): `application.yaml` excludes the Spring Session and Spring Data Redis
  auto-configurations that the shared parent now brings; sessions stay in the servlet container.
* Messaging switched off: `application.yaml` also excludes the RabbitMQ and Spring Cloud Stream auto-configurations
  of the shared parent (Spring Cloud 2026.0.0); DCIS opens no broker connection.
* The source repository moved to https://github.com/Paladins-Inn/torg: the `org.opencontainers.image.source` label of
  the `dcis` image points there.
