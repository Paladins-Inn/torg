# Changelog: Shared Spring Boot Parent (`spring-boot-starter-parent`)

All notable changes of the shared parent of the Spring Boot applications (ADR-039). release-please writes the entries
of each release from the Conventional Commits (ADR-048). Each release names the Spring Boot version that the parent
uses: a change of the Spring Boot version is a commit of type `deps` that names the new version. The entries up to the
first automated release were written by hand.

## [6.1.0](https://github.com/Paladins-Inn/torg/compare/spring-boot-starter-parent/v6.0.3...spring-boot-starter-parent/v6.1.0) (2027-01-01)


### Features

* **core:** add torg-ai for text generation with Anthropic through Spring AI ([e69db70](https://github.com/Paladins-Inn/torg/commit/e69db7011dc9176b48cbdd60e65f5791ee89c084))


### Bugfixes

* **core:** ship the JSON Schema validator of the MCP server ([e73b22f](https://github.com/Paladins-Inn/torg/commit/e73b22f48f1cb2710bf88b959c9ae51919ff03c5))

## [6.0.3](https://github.com/Paladins-Inn/torg/compare/spring-boot-starter-parent/v6.0.2...spring-boot-starter-parent/v6.0.3) (2026-12-29)


### Dependencies

* merge the Dependabot pull request [#116](https://github.com/Paladins-Inn/torg/issues/116) ([6cb7a30](https://github.com/Paladins-Inn/torg/commit/6cb7a3035976af40b90e3aec678eee6940a504b4))

## [6.0.2](https://github.com/Paladins-Inn/torg/compare/spring-boot-starter-parent/v6.0.1...spring-boot-starter-parent/v6.0.2) (2026-12-28)


### Bugfixes

* drop the unused event publication registry of Spring Modulith ([c0405d0](https://github.com/Paladins-Inn/torg/commit/c0405d05aa2538a10780af452dd9368173ba33ff))

## [6.0.1](https://github.com/Paladins-Inn/torg/compare/spring-boot-starter-parent/v6.0.0...spring-boot-starter-parent/v6.0.1) (2026-12-26)


### Build

* **spring-boot-starter-parent:** describe the parent of the Spring Boot applications ([e2de412](https://github.com/Paladins-Inn/torg/commit/e2de412e10fbc74c1542cf2a927d961dcc99068c))

## [6.0.0](https://github.com/Paladins-Inn/torg/compare/spring-boot-starter-parent/v5.1.0...spring-boot-starter-parent/v6.0.0) (2026-12-26)


### ⚠ BREAKING CHANGES

* **codex,dcis:** deployments need the sso option of the microservice chart 4.0.0, Keycloak groups with full group paths in ID and access tokens, and an audience mapper of the client to itself (access token only). EDITORIAL_* variables, the config trees /etc/torg-codex/* and /etc/dcis/sso, the profile discord (now discord-bot), the API audience client, and UMA permissions are gone; groups outside the closed lists grant no role.

### Features

* **codex,dcis:** editorial access with Keycloak groups and the SSO configuration of the Helm chart ([eeccb58](https://github.com/Paladins-Inn/torg/commit/eeccb58f7e21bc4318419913636398527733e49f))

## [5.1.0](https://github.com/Paladins-Inn/torg/compare/spring-boot-starter-parent/v5.0.1...spring-boot-starter-parent/v5.1.0) (2026-12-24)


### Features

* **dcis:** make select boxes with more than 20 entries searchable ([e97ca25](https://github.com/Paladins-Inn/torg/commit/e97ca25672b721fbc89443b3a50be3eb7f63ccd4))


### Bugfixes

* **codex:** measure the coverage of codex-data and guard the gate in every module ([1207744](https://github.com/Paladins-Inn/torg/commit/1207744e3b0c3c6587a5af59ec7100c618981820))


### Dependencies

* Bump the maven-minor-and-patch group with 3 updates ([#64](https://github.com/Paladins-Inn/torg/issues/64)) ([08596de](https://github.com/Paladins-Inn/torg/commit/08596de95308d81107f38e53109ed9cc88214455))
* update htmx from 2.0.8 to 4.0.2 ([d0755db](https://github.com/Paladins-Inn/torg/commit/d0755dbda4e75c5fe11b83cf57e0bb0cd2d04d57))
* update Spring Boot to 4.2.1 (Tomcat 11.0.30) ([f7b8925](https://github.com/Paladins-Inn/torg/commit/f7b8925d8581d58e0f40342e838ceaf698aed2a6))

## [5.0.1](https://github.com/Paladins-Inn/torg/compare/spring-boot-starter-parent/v5.0.0...spring-boot-starter-parent/v5.0.1) (2026-12-22)


### Performance

* **codex:** lazy database connections through spring.datasource.connection-fetch ([b870c06](https://github.com/Paladins-Inn/torg/commit/b870c06c2c19be527a214d8cdff3830df1af960d))


### Dependencies

* bump the maven-minor-and-patch group with 15 updates ([#13](https://github.com/Paladins-Inn/torg/issues/13)) ([18eec88](https://github.com/Paladins-Inn/torg/commit/18eec88af8bbc9a88f0d23233057cb006c4162bc))

## [5.0.0](https://github.com/Paladins-Inn/torg/compare/spring-boot-starter-parent/v5.0.0-SNAPSHOT...spring-boot-starter-parent/v5.0.0) (2026-12-17)


### ⚠ BREAKING CHANGES

* modules and consumers build on torg-parent and import the BOMs; torg-root is no parent any more.
* the shared parent lives in spring-boot-starter-parent/ and no longer imports torg-root; modules that inherit it import the BOM themselves. Versions and module changelogs are no longer changed by hand.

### Bugfixes

* **deps:** jsoup 1.24.1 instead of 1.15.4 from flexmark-html2md-converter ([f158282](https://github.com/Paladins-Inn/torg/commit/f1582826a11c3587b4d7b81b3f0d3ac5a56c4a81))


### Build

* build parent torg-parent and BOMs for the release components ([4707b2b](https://github.com/Paladins-Inn/torg/commit/4707b2ba189a9e5bbc8b64634e22669892854496))
* release-please manages the versions of the release components ([138d138](https://github.com/Paladins-Inn/torg/commit/138d138c4de89ef3ce52312dff2f2c6f4557670b))

## 5.0.0 (Changes Recorded by Hand Before the Release Automation)

Uses Spring Boot 4.2.0.

### Breaking Features

* The shared parent has a SemVer version of its own, starting with `5.0.0`, instead of the Spring Boot version
  `4.2.0` (ADR-039). Modules that inherit it change their parent version.
* The shared parent moved from `core-root/spring-boot-starter-parent` to `spring-boot-starter-parent` at the top
  level of the repository. It is a release component of its own (ADR-048).
* The shared parent no longer imports the BOM `torg-root`. The applications `torg-codex` and `dcis` import it
  themselves, so the parent knows no versions of the components of this repository.
* Modules with Java sources run Checkstyle, as with `torg-parent` (ADR-048).
