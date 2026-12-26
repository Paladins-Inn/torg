# Independent Releases Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Snapshots only on change; consumers depend on releases; releases become independent.

**Architecture:** release-please keeps releases (`skip-snapshot`, no cross-component `extra-files`); a stdlib Python
tool `tools/versions/versions.py` with the component graph `tools/versions/components.json` moves versions; the
workflow `versions.yml` runs it and merges its pull requests with the GitHub App.

**Tech Stack:** Python 3 (stdlib, `unittest`), GitHub Actions, release-please, Maven 3.10.

**Spec:** `docs/superpowers/specs/2026-12-26-independent-releases-design.md`

## Global Constraints

* Nobody edits a version by hand; only release-please and the tool.
* The Keycloak theme is outside: its configuration and version file stay untouched.
* No Maven version ranges; schema consumers pin releases (rule 5).
* Commit types: `build`/`ci`/`docs` for this change (no release).

## Review Focus

* A component with only `docs`/`test` commits since its tag stays on its release version.
* A consumer whose reference differs from the value at its release tag counts as changed.
* A reference set by `use-snapshot` survives `follow` while the dependency is unreleased.
* A schema release inside the compatibility range changes no consumer; outside, consumers move and the range moves.
* Release-please merge commits and the tool's own commits never start a snapshot.

---

### Task 1: Component Graph and Tool Core

**Files:** create `tools/versions/components.json`, `tools/versions/versions.py`, `tools/versions/test_versions.py`.

* `components.json`: per component (key = release-please package path): `tag` (component name of the tags), `paths`
  (package path plus `torg-data/<system>-data-test` for codex/dcis), `exclude` (`core-root/torg-keycloak-theme`),
  `poms` (all POMs whose project version or same-component parent version the component owns), `versionFiles`
  (`key=value` files of the component), `references` (consumer file, kind `parent`|`property`, artifact or property
  name), `schema` (true for the two schema components), `range` (the `torg.data.schema-versions` file of the schema).
* Functions: `read_version`, `set_project_version`, `set_parent_version`, `set_property`, `set_version_file`
  (formatting preserved, text substitution limited to the located element), `next_snapshot`, `release_of` (from
  `.release-please-manifest.json`), `relevant_commits` (`git log <tag>..HEAD -- <paths>` minus excludes, Conventional
  Commit types `feat|fix|perf|deps|revert` or `!`/`BREAKING CHANGE`, ignoring release-please and tool commits),
  `references_changed_since_tag`, `compatible(schema_ref, release)`, `schema_range(version)`.
* Commands: `snapshot`, `follow`, `use-snapshot <consumer> <dependency>`, `reconcile`, `guard <component>`; each
  prints its plan and changes files only without `--dry-run`; exit code 0, or 1 for a failed guard.
* Tests (`python3 -m unittest tools/versions/test_versions.py`) against a temporary Git fixture repository with
  two components and a schema: every command, the Review Focus cases, formatting preserved, dry run unchanged.

### Task 2: release-please

**Files:** `release-please-config.json`, `.github/workflows/release-please.yml`.

* `skip-snapshot: true` for every Maven package; remove `extra-files` into other components (keep own files, the
  `codex-data-test`/`dcis-data-test` entries of codex/dcis, and the theme package unchanged).
* Remove the step "Merge the snapshot pull requests" and every use of `RELEASE_TRAIN`; add the output
  `releases_created` and a job that calls `versions.yml` with `command: follow` after a release.

### Task 3: Version Workflow and Guard

**Files:** `.github/workflows/versions.yml`.

* Triggers: `push` to `main` (command `snapshot`, skipped for merges of release-please and of the tool's own pull
  requests), `workflow_call` (`follow`), `workflow_dispatch` (`use-snapshot`, `reconcile`), `pull_request` (unit tests
  of the tool when `tools/versions/**` changes; `guard` for branches `release-please--branches--main--components--*`).
* With changes: branch `versions/<command>-<sha>`, commit with the Conventional Commit message of the command,
  pull request by the GitHub App, `gh pr merge --merge` at once.

### Task 4: GitHub Packages for Released Dependencies

**Files:** `.mvn/settings.xml`, `.mvn/maven.config`, the Maven steps of all workflows (`packages: read`,
`GITHUB_TOKEN`), `CONTRIBUTING.md`.

* Repository `github-torg` (`https://maven.pkg.github.com/Paladins-Inn/torg`), server credentials from
  `GITHUB_ACTOR`/`GITHUB_TOKEN`, used as global settings so that user settings still apply.

### Task 5: Documentation

**Files:** ADR-048, ADR-047, `release-workflow.adoc`, `db-migrations.adoc`, `CLAUDE.md` section 7 and version,
`CONTRIBUTING.md`, memory notes after the merge.

### Task 6: Verification and Switch-Over

* Unit tests of the tool; `versions.py reconcile --dry-run` on the branch lists the expected result (unchanged
  components back to their releases, `dcis-root` stays a snapshot); build of the reactor after a local `reconcile`
  in a scratch copy (`./mvnw -o -q validate` plus a resolution check of the released parents).
* Merge as one squash commit `ci: release components independently with snapshots only on change`; then run
  `reconcile` from the workflow and review its pull request with the user.
