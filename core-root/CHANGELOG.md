# Changelog: Torg core (`core-root`)

All notable changes of the shared Torg core modules. release-please writes the entries of each release
from the Conventional Commits (ADR-048). The entries up to the first automated release were written by hand.

## [1.0.1](https://github.com/Paladins-Inn/torg/compare/core/v1.0.0...core/v1.0.1) (2026-12-19)


### Dependencies

* bump the maven-minor-and-patch group with 15 updates ([#13](https://github.com/Paladins-Inn/torg/issues/13)) ([18eec88](https://github.com/Paladins-Inn/torg/commit/18eec88af8bbc9a88f0d23233057cb006c4162bc))

## [1.0.0](https://github.com/Paladins-Inn/torg/compare/core/v1.0.0-SNAPSHOT...core/v1.0.0) (2026-12-17)


### ⚠ BREAKING CHANGES

* modules and consumers build on torg-parent and import the BOMs; torg-root is no parent any more.
* the shared parent lives in spring-boot-starter-parent/ and no longer imports torg-root; modules that inherit it import the BOM themselves. Versions and module changelogs are no longer changed by hand.
* **core:** modules that inherit the shared parent reference version 5.0.0-SNAPSHOT instead of 4.2.0.

### Features

* **core:** the shared parent has a SemVer version of its own ([547aa3d](https://github.com/Paladins-Inn/torg/commit/547aa3d5e855f7e3b8041d84d601ca5f3ad08a97))
* **core:** version label for the changeset of torg-images ([bd4598f](https://github.com/Paladins-Inn/torg/commit/bd4598fa29679d4f32e3ddea5ff88b7a4b6bcd0c))


### Bugfixes

* **build:** always run install and deploy for modules restored from the build cache ([6b1adbf](https://github.com/Paladins-Inn/torg/commit/6b1adbf5bd7abdecd5fc76575a13130323ef684f))


### Build

* build parent torg-parent and BOMs for the release components ([4707b2b](https://github.com/Paladins-Inn/torg/commit/4707b2ba189a9e5bbc8b64634e22669892854496))
* release-please manages the versions of the release components ([138d138](https://github.com/Paladins-Inn/torg/commit/138d138c4de89ef3ce52312dff2f2c6f4557670b))

## 1.0.0 (Changes Recorded by Hand Before the Release Automation)

### Breaking Features

* `core-root` has the parent `torg-parent` instead of `torg-root` and a version of its own (ADR-048). The versions of
  its modules come from the new BOM `torg-core-bom`. Modules with Java sources run Checkstyle and the JaCoCo coverage
  gate as before; the plugin versions are now the ones of Spring Boot 4.2.

### Features

* New module `torg-observability` (ADR-022): the auto-configuration
  `TorgObservabilityAutoConfiguration` registers `SessionCorrelationFilter` (servlet filter order `-110`) in servlet
  applications with a Micrometer `Tracer`. It writes the log field `sessionId` to the MDC: the correlation id of the
  session (the `traceId` of its first request, stored in the session) or, without a session, the `traceId` of the
  request. A request without a trace gets a new trace with the span `http-request`. `SessionIdThreadLocalAccessor`
  hands `sessionId` over to worker threads through context propagation. The HTTP session id is never logged. The
  module has no dependency on a logging backend.
* `spring-boot-starter-parent` carries `spring-boot-starter-session-data-redis` (and its test starter) for an
  optional Redis session store (ADR-027). Applications exclude its auto-configuration in `application.yaml` and opt
  in per application.
* `spring-boot-starter-parent` carries Spring Cloud Stream with the RabbitMQ binder
  (`spring-cloud-starter-stream-rabbit`, tests: `spring-cloud-stream-test-binder`, Testcontainers RabbitMQ) for
  asynchronous messaging between the replicas of an application (ADR-003). Applications exclude the RabbitMQ and binder
  auto-configurations in `application.yaml` and opt in with a profile.

### Bugfixes

* Builds with an empty local repository, such as on a fresh CI runner, no longer fail with a `ClassCastException`
  (`BasicAuthCache` to `AuthCache`, Maven issue #1919). `spring-boot-starter-parent` loaded
  `spring-cloud-contract-maven-plugin` as a build extension, which brought its own Apache HttpClient into the class
  realms of Maven. The parent now binds the goals `generateTests`, `convert`, and `generateStubs` through an
  execution. The goals keep their phases, and the generated stubs do not change. This fault blocked the container
  workflows of `torg-codex` and `dcis` together with their version step (see `codex-root/CHANGELOG.md` and
  `dcis-root/CHANGELOG.md`).
* `./mvnw clean install` now writes every module to `~/.m2/repository`, also a module that the build cache restores
  (ADR-036). Before, a restored module skipped `install:install` like all its other plugins. `~/.m2/repository`
  then kept an older JAR file or POM, and a build outside the reactor, such as the private repository `torg-data-closed`,
  used it. The cache entry itself was correct: after a resource file was deleted, the build restored the matching
  entry without the file, but `~/.m2/repository` still held the file. `.mvn/maven-build-cache-config.xml` now always
  runs `maven-install-plugin:install` and `maven-deploy-plugin:deploy` (`executionControl/runAlways`).

### Chores

* Local builds use the Maven Build Cache Extension 1.3.0 (`.mvn/extensions.xml`, ADR-036). A module with unchanged
  inputs is restored from `~/.m2/build-cache`; a change rebuilds the module and every module that depends on it. The
  cache stores only builds that ran `clean` and reuses no build that skipped tests, the JaCoCo gate, or Checkstyle.
  CI switches it off with `MAVEN_ARGS: -Dmaven.build.cache.enabled=false`. `CONTRIBUTING.md` describes the scoped
  build of each system and when the full build is required.
* Spring Cloud 2025.1.1 → 2026.0.0 (Spring Cloud Stream 5.1.0). The release train no longer contains Spring Cloud
  Contract: the parent imports `spring-cloud-contract-dependencies` 5.0.3 separately, and the contract plugin uses the
  same version (5.0.2 → 5.0.3) (ADR-039).
* The parent adds Jackson's Kotlin module (`tools.jackson.module:jackson-module-kotlin`, version from Spring Boot's
  Jackson BOM). Kotlin reaches the applications through the OTLP exporter of `spring-boot-starter-opentelemetry`
  (OkHttp is written in Kotlin); without the module Spring Cloud Function warned at every start. It adds
  `kotlin-reflect` and only affects Kotlin classes.
* The integration test of `torg-images` runs against PostgreSQL 19 (`postgres:19-alpine`) instead of 17.
* `spring-boot-starter-parent` carries the JaCoCo coverage gate: 100 % line, branch, and method coverage of unit and
  integration tests together, without precompiled JTE templates and MapStruct implementations (ADR-039).
