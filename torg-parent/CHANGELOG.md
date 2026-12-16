# Changelog: Build Parent (`torg-parent`)

All notable changes of the build parent of `core-root`, `codex-root`, `dcis-root`, and the private repository
`torg-data-closed` (ADR-048). release-please writes the entries of each release from the Conventional Commits. The
entries up to the first automated release were written by hand.

## 1.0.0 (Changes Recorded by Hand Before the Release Automation)

### Features

* New build parent with the build configuration that `torg-root` had: the versions of third-party libraries (Spring
  Boot, Spring Cloud, Spring Cloud Contract, Spring Modulith, datasource-micrometer, ArchUnit), the test setup without
  the application environment variables, and Checkstyle. It knows no versions of the components of this repository.
* It builds like the shared parent `spring-boot-starter-parent` without the Spring Boot parts: the same compiler and
  encoding defaults, the plugin versions of Spring Boot 4.2, the JaCoCo coverage gate of 100 % line, branch, and
  method coverage in every module, Failsafe for the integration tests, and Checkstyle and a class diagram
  (`docs/modules/arc42/images/uml/classes/<groupId>-<artifactId>.puml`) for modules with Java sources.
