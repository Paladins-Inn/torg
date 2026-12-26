# Independent Releases: Snapshots Only on Change (Design)

Status: draft for approval, 2026-12-26 (after the builder check; approved by the user).

## Intent

Today every release moves its component at once to the next `-SNAPSHOT` version, and release-please writes that
snapshot version into the POMs of every consumer (`extra-files`). So after any release, every consumer depends on
snapshots of its dependencies, even without a change. A release of `core` and `dcis` then depends on
`torg-parent 2.0.2-SNAPSHOT`, `spring-boot-starter-parent 6.0.2-SNAPSHOT`, and `dcis-data-schema 4.0.1-SNAPSHOT`,
which violates the rule that a release MUST NOT depend on a `-SNAPSHOT` version (ADR-048), or forces releases of
unchanged components. The release of 2026-12-26 showed both problems.

The releases shall become independent: a component is a snapshot only while it has unreleased changes, and consumers
depend on released versions.

## Rules (decided by the user)

1. After its release, a component keeps its release version as long as it does not change. There is no automatic
   snapshot bump after a release.
2. When a component changes, it moves to the next patch snapshot `x.y.<z+1>-SNAPSHOT`.
3. A new release of a dependency counts as a change of its consumers: the consumers are moved to the new **release**
   (never to a snapshot) and move themselves to `-SNAPSHOT`. They are not released automatically; they are released
   when someone merges their release pull request.
4. A consumer MAY depend on a snapshot of a dependency on purpose, when a fix or feature needs a change there. Then the
   dependency MUST be released before the consumer.
5. Data components: `torg.data.schema-versions` of `<system>-data-open` spans the current and the next minor version
   of the schema (for example `[4.0.0,4.2.0)` instead of `[4.0.0,4.1.0)`). This is a new decision: ADR-047 and
   `db-migrations.adoc` allow a single minor version today and are changed. The lower bound is the minor version of
   the schema that the component references. Every schema consumer (applications, `-data-open`, `-data-test`)
   references a fixed schema **release**; `follow` moves it only when a new schema release lies outside that range
   (a minor two steps ahead, or a major), and then writes the new range `[x.y.0,x.<y+2>.0)`. A schema release inside
   the range changes no consumer. Maven version ranges are not used: an experiment with Maven 3.10.3 showed that a
   range such as `[4.0.0,4.2.0)` resolves to `4.0.1-SNAPSHOT`, locally, in the reactor, and from GitHub Packages, and
   no option filters snapshots (decided by the user after the experiment).
6. Only commits that start a release start a snapshot: `feat`, `fix`, `perf`, `deps`, `revert`, and breaking changes
   (`!` or `BREAKING CHANGE:`). Commits of type `test`, `docs`, `chore`, `refactor`, `style`, `build`, and `ci` leave
   the version unchanged, so no component stays on `-SNAPSHOT` without a release pull request (decided by the user).
7. A consumer is set to a snapshot of a dependency on purpose (rule 4) only by the command `use-snapshot`, started by
   hand with `workflow_dispatch` (decided by the user); nobody edits the reference.

## Goals

* No release depends on a `-SNAPSHOT` version unless rule 4 applies, and then the release is blocked until the
  dependency is released.
* No component is released only because a dependency was released (rule 3 creates a release pull request, nobody has
  to merge it).
* All version changes are done by automation; nobody edits a version by hand (constitution, section 7).

## Non-goals and anti-goals

* No change of the release types, tags, changelogs, BOMs, or image tags.
* No automatic release of consumers (anti-goal: a dependency release that releases its consumers by itself, as the
  release-please `maven-workspace` plugin would do).
* No change in `torg-data-closed` beyond what its Dependabot already does for the public artefacts.

## Approaches

1. **release-please plus an own version workflow (chosen).** release-please keeps releases and changelogs, with
   `skip-snapshot` and without `extra-files` into other components. A new workflow moves changed components to
   snapshots and moves consumers to new releases. Exactly the rules; fully automatic; costs an own script with tests.
2. **release-please `maven-workspace` plugin.** It moves consumers on a release, but puts them into the same release,
   so consumers are released automatically. Rejected (anti-goal).
3. **Dependabot for the internal artefacts.** Proposes the consumer updates only on a schedule, does not move consumers
   to snapshots, and still needs the workflow of approach 1. Rejected.

## Decided Parts of the How

### Components and Dependencies

The components are the packages of `release-please-config.json`. The tool derives the dependency graph from the
`extra-files` entries that point into other components today (and keeps it in one place, see the builder's choice
below):

| Dependency | Consumers (reference) |
| :--- | :--- |
| `torg-parent` | parent version of `core-root`, `codex-root`, `dcis-root`, `torg-data`, and the six data modules |
| `spring-boot-starter-parent` | parent version of `codex-root/torg-codex` and `dcis-root/dcis` |
| `core-root` | `core.version` in `codex-root`, `codex-root/torg-codex`, `dcis-root`, `dcis-root/dcis` |
| `codex-data-schema` | `codex-data-schema.version` in `codex-root`, `torg-codex`, `codex-data-open`, `codex-data-test`, and the range `torg.data.schema-versions` in `codex-data-open` (rule 5) |
| `dcis-data-schema` | `dcis-data-schema.version` in `dcis-root`, `dcis`, `dcis-data-open`, `dcis-data-test`, and the range `torg.data.schema-versions` in `dcis-data-open` (rule 5) |
| `codex-root` | `codex.version` in `codex-data-open` and `codex-data-test` (data checks); `dcis-data-open` does not depend on `dcis-root` |

Entries of `extra-files` that write a component's own files (its version properties files, for example
`dcis-version.properties`) stay. `torg-data/<system>-data-test` carries the version of `<system>-root` and belongs to
that component: its changes count for `codex` or `dcis`, and every command rewrites its version and its version
properties file. The Keycloak theme stays outside (decided by the user): it versions itself only with its own changes, its
release-please configuration stays as it is, and the tool never touches `keycloak-theme-version.properties`. Its POM is
a module of `core-root` and carries the Maven version of `core-root`, which the tool rewrites like every other module
of `core`.

### release-please

* `skip-snapshot: true` for every Maven package (not for the Keycloak theme); no snapshot pull requests any more.
* `extra-files` entries into other components are removed. release-please then changes only the files of the released
  component.
* The step "Merge the snapshot pull requests" of `release-please.yml` and the repository variable `RELEASE_TRAIN` are
  removed (call of the agent: with no snapshot pull requests, a train needs no hold; the consumer updates of rule 3 must
  even be merged at once, so that a consumer release builds on the new release).

### The Version Workflow (`versions.yml`) and Its Tool

One tool (for example `tools/versions/versions.py`, Python with unit tests, or a small Java program; builder's choice)
with three commands, run by one workflow with the token of the GitHub App:

1. **`snapshot`** after every push to `main` that is not the merge of a release-please pull request (recognised as in
   `.github/actions/release-please-merge`): for every component with a release-relevant commit (rule 6) on its paths
   since its last release tag whose version is a release version, set the next patch snapshot in all POMs and version
   files of the component. Paths of a component: its package path plus `torg-data/<system>-data-test` for `codex` and
   `dcis`; nested packages (`core-root/torg-keycloak-theme`) belong only to the inner package. The detection ignores
   the commits of release-please (release and old snapshot commits) and of this tool. The repository merges pull
   requests with merge commits, so the commit types come from the commits inside, not from the merge commit. The
   result is a pull request of the GitHub App, `build(<component>): start <version>`, merged at once by the workflow
   (call of the agent: a pull request instead of a direct push, so every version change is traceable as a pull
   request; `main` has no branch protection today; commits of type `build` start no release).
2. **`follow`** after every release (called from `release-please.yml` with the released components): for every
   consumer of a released component, set the reference to the new release version (parent version or version property)
   and, if the consumer has a release version, move it to the next patch snapshot. The result is one pull request per
   release, `deps(<consumer>): use <dependency> <version>`, merged at once by the workflow. Commits of type `deps`
   start a release pull request of the consumer, which a person merges when the consumer shall be released.
   A consumer that depends on a snapshot of the dependency on purpose (rule 4) is moved to the release too.
3. **`use-snapshot <consumer> <dependency>`** by hand (`workflow_dispatch`, rule 7): moves the dependency to
   `-SNAPSHOT` if it has a release version, sets the reference of the consumer to that snapshot, and moves the consumer
   to `-SNAPSHOT`; one pull request `build(<consumer>): use the snapshot of <dependency>`.
4. **`reconcile`** once for the switch-over, and on demand: every component without changes since its last release tag
   gets its release version back; every reference points to the latest release of its dependency, except references to
   a snapshot of a dependency that itself has unreleased changes (rule 4).

Schema references (rule 5): `follow` touches a schema consumer only when the new schema release lies outside the
compatibility range of the schema release it references.

### Guard

A check in the release pull requests (job in `release-please.yml` or a check workflow on `pull_request` of the
release-please branches) fails if the POMs of the released component reference a `-SNAPSHOT` version of another
component. This enforces rule 4: the dependency is released first, `follow` moves the consumer to the release, and
release-please updates the consumer's release pull request.

### Builds and Publishing

* The reactor build from the root resolves released dependencies from GitHub Packages instead of the reactor. Today
  only `maven-packages.yml` authenticates (for the deploy), and no POM names the repository. The repository and its
  credentials go into `.mvn/settings.xml` with `.mvn/maven.config` (token from the environment), used by every
  workflow and by local builds (call of the agent: not in `torg-parent`, which cannot resolve itself and whose
  settings `torg-data-closed` and every published POM would inherit). Local builds need a token with `read:packages`
  (documented in `CONTRIBUTING.md`).
* Image workflows: a push still builds and checks (UI tests included) whatever the version, as today; it pushes an
  image only for a `-SNAPSHOT` version. The first push of a change, while the component still has its release version,
  therefore runs all checks and pushes no image; the snapshot pull request that follows pushes the snapshot image.
* `maven-packages.yml`: unchanged; it skips release versions that are published already.

### Documentation

* ADR-048: decisions changed in place with a row in its changelog (no amendment section, ADR-001).
* Concept `release-workflow.adoc`: development push, release and next development phase, rules, release train
  (without `RELEASE_TRAIN`), and the diagrams.
* ADR-047 and `db-migrations.adoc`: the range of `torg.data.schema-versions`.
* Constitution section 7 (versioning) and its version number; `CONTRIBUTING.md` for local builds.
* Memory notes about the release train are updated after the change.

## Switch-Over

1. Merge the change (type `ci`/`build`, no release).
2. Run `reconcile` once; its pull request sets unchanged components back to their releases (as of 2026-12-26:
   `torg-parent 2.0.1`, `spring-boot-starter-parent 6.0.1`, `core-root 3.1.1`, `dcis-data-schema 4.0.0`, and the
   others without changes) and keeps `dcis-root` (with the personal ratings) and every other changed component on
   `-SNAPSHOT`.
3. The next release of `dcis` (4.1.0) then depends only on releases.

## Left to the Builder

* Language of the tool (Python with pytest, or Java with JUnit in a build-only module that is never published).
* `torgen-root` stays outside: it is no release component and not in the reactor.
* Where the dependency graph lives: derived from the POMs, or one explicit file next to `release-please-config.json`.
* How `snapshot` decides "changed since the last release": `git log <component>/v<version>..HEAD -- <path>`, excluding
  release and snapshot commits.
* Tests of the tool against a fixture repository; a dry-run mode that prints the planned changes.
