---
title: "Changelog"
id: 29b91164-0abb-4551-b007-539e84b80b56
---

All notable changes of the Delphi Council Information System. release-please writes the entries of each release from
the Conventional Commits (ADR-048). The entries up to the first automated release were written by hand.

## [2.1.0](https://github.com/Paladins-Inn/torg/compare/dcis/v2.0.0...dcis/v2.1.0) (2026-12-22)


### Features

* **codex:** switch the language of the articles in the Torg Codex and add a German imprint ([64168c6](https://github.com/Paladins-Inn/torg/commit/64168c69379eba6b8b88182c6e4f8b075127e54b))
* **core:** share file-based articles in torg-content with language variants ([01e8eae](https://github.com/Paladins-Inn/torg/commit/01e8eae135bc3ef805832e8a7e00bf13eef627da))
* **core:** share the legal texts of the Torg Platform and offer articles in several languages ([fc330c1](https://github.com/Paladins-Inn/torg/commit/fc330c190349735b746d142ec1141dff047ec288))
* **core:** show the note of an article in the accent colour of the theme ([a5a7ccd](https://github.com/Paladins-Inn/torg/commit/a5a7ccda93751c20cba6feee43f5500d7344e3b3))
* **dcis:** add factions with a slug ([a8a57d5](https://github.com/Paladins-Inn/torg/commit/a8a57d55e27c6ed7b17b5a0fb49b687afbfd56ac))
* **dcis:** add lists with create buttons, the shared pager and tiles, role self-service, selectable missions by date, and title images ([f0c59de](https://github.com/Paladins-Inn/torg/commit/f0c59de6893668becac2e1e0efa96b5c473801b8))
* **dcis:** add missions, briefings, reports, user profiles, and cosm factions ([734a2d9](https://github.com/Paladins-Inn/torg/commit/734a2d915cbb0a9df0db9c0d8936a6172151d616))
* **dcis:** add the Commander and Handler tabs and the commander factions to the user profile ([89df9a9](https://github.com/Paladins-Inn/torg/commit/89df9a91d3ea9eef43906dbe548f70aad2fe884d))
* **dcis:** add the history of operatives and take the faction out of the URLs ([6485b3c](https://github.com/Paladins-Inn/torg/commit/6485b3c5b9cf87ef4c9a8bf1b504df764a26a59e))
* **dcis:** add the observability of the Torg Codex to the DCIS and drop the OTLP tracing key ([e4e22bc](https://github.com/Paladins-Inn/torg/commit/e4e22bcc1e059886b30093eb01d33e692a76190f))
* **dcis:** align the design with the Torg Codex and rework operative pages ([34166de](https://github.com/Paladins-Inn/torg/commit/34166deff0aa6cf6f6cdefa4486ff5ea793b58c2))
* **dcis:** colour the theme with the cosm of the selected faction ([4a71298](https://github.com/Paladins-Inn/torg/commit/4a712981b6cb832f8d15c57df8768132bb2025cc))
* **dcis:** keep title images safe, send the faction switch to the list, and share the Codex pager ([bca425a](https://github.com/Paladins-Inn/torg/commit/bca425a7555b38501f68c868ded216a8cc43da26))
* **dcis:** label operative and faction IDs "ID" and show the faction ID next to the title ([ae2c2ea](https://github.com/Paladins-Inn/torg/commit/ae2c2eaadb08ce76d49c5fb9e6afb123df11afef))
* **dcis:** link the changelog in the footer of the DCIS and the Torg Codex ([911da02](https://github.com/Paladins-Inn/torg/commit/911da02fde6dd0d89dac928c90cda798aa9bafb4))
* **dcis:** log the profile ID instead of the user name and settle the deletion rules in the legal texts ([74a4b03](https://github.com/Paladins-Inn/torg/commit/74a4b03b0b3b81ee64c7d5bf60b65808173db51c))
* **dcis:** publish the privacy policy and the terms of service as articles of the DCIS and the Torg Codex ([48fa466](https://github.com/Paladins-Inn/torg/commit/48fa466c91f0e88522aa2fbe3a7b34fb5a50062f))
* **dcis:** share the cosm badge colours between the Torg Codex and the DCIS and hide slugs in the faction list ([2ef33ab](https://github.com/Paladins-Inn/torg/commit/2ef33ab32ba641a5e0be66ade7788a4d50445d12))
* **dcis:** show the changelog written by release-please in the Torg Codex and the DCIS ([2867a59](https://github.com/Paladins-Inn/torg/commit/2867a5921c7d0a05d3cba66dca302720ad3ae6ea))


### Bugfixes

* **dcis:** follow the cosm colour in links, buttons, and pager, and fix contrast and footer wrapping ([d8c0db4](https://github.com/Paladins-Inn/torg/commit/d8c0db4c45a957faf418209d35b94079620e3ead))
* **dcis:** treat every spelling of an uploaded image URL as the same image ([aab28db](https://github.com/Paladins-Inn/torg/commit/aab28db1eef29b5bea8b82ae746fa91cbd6a164f))
* make the full build pass: utility class constructors, line length, and tests that pin old text ([d54b082](https://github.com/Paladins-Inn/torg/commit/d54b0829af0287b9f3b3a02f02ec7ba728bbfbb5))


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
