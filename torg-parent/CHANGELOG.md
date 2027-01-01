# Changelog: Build Parent (`torg-parent`)

All notable changes of the build parent of `core-root`, `codex-root`, `dcis-root`, and the private repository
`torg-data-closed` (ADR-048). release-please writes the entries of each release from the Conventional Commits. The
entries up to the first automated release were written by hand.

## [2.1.0](https://github.com/Paladins-Inn/torg/compare/torg-parent/v2.0.2...torg-parent/v2.1.0) (2027-01-01)


### Features

* **core:** add torg-ai for text generation with Anthropic through Spring AI ([e69db70](https://github.com/Paladins-Inn/torg/commit/e69db7011dc9176b48cbdd60e65f5791ee89c084))

## [2.0.2](https://github.com/Paladins-Inn/torg/compare/torg-parent/v2.0.1...torg-parent/v2.0.2) (2026-12-29)


### Dependencies

* Bump the maven-minor-and-patch group with 4 updates ([d84a33c](https://github.com/Paladins-Inn/torg/commit/d84a33c138237b6569956b2e5a8725efcaae0ab6))
* merge the Dependabot pull request [#116](https://github.com/Paladins-Inn/torg/issues/116) ([6cb7a30](https://github.com/Paladins-Inn/torg/commit/6cb7a3035976af40b90e3aec678eee6940a504b4))

## [2.0.1](https://github.com/Paladins-Inn/torg/compare/torg-parent/v2.0.0...torg-parent/v2.0.1) (2026-12-26)


### Build

* **parent:** name the data modules in the description of torg-parent ([42285ae](https://github.com/Paladins-Inn/torg/commit/42285aeea84aab61994f29ccb3cdac5e05fd629e))

## [2.0.0](https://github.com/Paladins-Inn/torg/compare/torg-parent/v1.0.3...torg-parent/v2.0.0) (2026-12-26)


### ⚠ BREAKING CHANGES

* **codex,dcis:** deployments need the sso option of the microservice chart 4.0.0, Keycloak groups with full group paths in ID and access tokens, and an audience mapper of the client to itself (access token only). EDITORIAL_* variables, the config trees /etc/torg-codex/* and /etc/dcis/sso, the profile discord (now discord-bot), the API audience client, and UMA permissions are gone; groups outside the closed lists grant no role.

### Features

* **codex,dcis:** editorial access with Keycloak groups and the SSO configuration of the Helm chart ([eeccb58](https://github.com/Paladins-Inn/torg/commit/eeccb58f7e21bc4318419913636398527733e49f))

## [1.0.3](https://github.com/Paladins-Inn/torg/compare/torg-parent/v1.0.2...torg-parent/v1.0.3) (2026-12-24)


### Bugfixes

* **codex:** measure the coverage of codex-data and guard the gate in every module ([1207744](https://github.com/Paladins-Inn/torg/commit/1207744e3b0c3c6587a5af59ec7100c618981820))


### Dependencies

* Bump the maven-minor-and-patch group with 3 updates ([#64](https://github.com/Paladins-Inn/torg/issues/64)) ([08596de](https://github.com/Paladins-Inn/torg/commit/08596de95308d81107f38e53109ed9cc88214455))
* update Spring Boot to 4.2.1 (Tomcat 11.0.30) ([f7b8925](https://github.com/Paladins-Inn/torg/commit/f7b8925d8581d58e0f40342e838ceaf698aed2a6))

## [1.0.2](https://github.com/Paladins-Inn/torg/compare/torg-parent/v1.0.1...torg-parent/v1.0.2) (2026-12-22)


### Performance

* **codex:** lazy database connections through spring.datasource.connection-fetch ([b870c06](https://github.com/Paladins-Inn/torg/commit/b870c06c2c19be527a214d8cdff3830df1af960d))


### Dependencies

* bump the maven-minor-and-patch group with 15 updates ([#13](https://github.com/Paladins-Inn/torg/issues/13)) ([18eec88](https://github.com/Paladins-Inn/torg/commit/18eec88af8bbc9a88f0d23233057cb006c4162bc))

## [1.0.1](https://github.com/Paladins-Inn/torg/compare/torg-parent/v1.0.0...torg-parent/v1.0.1) (2026-12-17)


### Bugfixes

* **deps:** jsoup 1.24.1 instead of 1.15.4 from flexmark-html2md-converter ([f158282](https://github.com/Paladins-Inn/torg/commit/f1582826a11c3587b4d7b81b3f0d3ac5a56c4a81))

## [1.0.0](https://github.com/Paladins-Inn/torg/compare/torg-parent/v1.0.0-SNAPSHOT...torg-parent/v1.0.0) (2026-12-16)


### ⚠ BREAKING CHANGES

* modules and consumers build on torg-parent and import the BOMs; torg-root is no parent any more.

### Build

* build parent torg-parent and BOMs for the release components ([4707b2b](https://github.com/Paladins-Inn/torg/commit/4707b2ba189a9e5bbc8b64634e22669892854496))

## 1.0.0 (Changes Recorded by Hand Before the Release Automation)

### Features

* New build parent with the build configuration that `torg-root` had: the versions of third-party libraries (Spring
  Boot, Spring Cloud, Spring Cloud Contract, Spring Modulith, datasource-micrometer, ArchUnit), the test setup without
  the application environment variables, and Checkstyle. It knows no versions of the components of this repository.
* It builds like the shared parent `spring-boot-starter-parent` without the Spring Boot parts: the same compiler and
  encoding defaults, the plugin versions of Spring Boot 4.2, the JaCoCo coverage gate of 100 % line, branch, and
  method coverage in every module, Failsafe for the integration tests, and Checkstyle and a class diagram
  (`docs/modules/arc42/images/uml/classes/<groupId>-<artifactId>.puml`) for modules with Java sources.
