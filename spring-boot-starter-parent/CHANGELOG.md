# Changelog: Shared Spring Boot Parent (`spring-boot-starter-parent`)

All notable changes of the shared parent of the Spring Boot applications (ADR-039). release-please writes the entries
of each release from the Conventional Commits (ADR-048). Each release names the Spring Boot version that the parent
uses: a change of the Spring Boot version is a commit of type `deps` that names the new version. The entries up to the
first automated release were written by hand.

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
