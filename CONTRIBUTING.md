# Contributing to TORG-CODEX

You want to contribute to TORG-CODEX? Welcome! Please read this document to understand what you can do:
 * [Help Others](#help-others)
 * [Analyze Issues](#analyze-issues)
 * [Report an Issue](#report-an-issue)
 * [Contribute Code](#contribute-code)

## Help Others

You can help TORG-CODEX by helping others who use it and need support.

## Analyze Issues

Analyzing issue reports can be a lot of effort. Any help is welcome!
Go to [the GitHub issue tracker](https://github.com/paladins-inn/pandurart/issues?state=open) and find an open issue which needs additional work or a bugfix (e.g. issues labeled with "help wanted" or "bug").

Additional work could include any further information, or a gist, or it might be a hint that helps understanding the issue. Maybe you can even find and [contribute](#contribute-code) a bugfix?

## Report an Issue

If you find a bug - behavior of TORG-CODEX code contradicting your expectation - you are welcome to report it.
We can only handle well-reported, actual bugs, so please follow the guidelines below.

Once you have familiarized with the guidelines, you can go to the [GitHub issue tracker for TORG-CODEX](https://github.com/paladins-inn/pandurart/issues/new) to report the issue.

### Quick Checklist for Bug Reports

Issue report checklist:
 * Real, current bug
 * No duplicate
 * Reproducible
 * Good summary
 * Well-documented
 * Minimal example
 * Use the bug issue type and fill the template


### Issue handling process

When an issue is reported, a committer will look at it and either confirm it as a real issue, close it if it is not an issue, or ask for more details.

An issue that is about a real bug is closed as soon as the fix is committed.


### Reporting Security Issues

If you find a security issue, please act responsibly and report it not in the public issue tracker, but directly to us, so we can fix it before it can be exploited.
Please send the related information to [Kaiserpfalz EDV-Service Support](mailto:support@kaiserpfalz-edv.de) using [PGP for e-mail encryption](https://global.sap.com/pc/security/keyblock.txt).
If we don't react within 2 business days, we accept public reporting without complaining about it.

### Usage of Labels

GitHub offers labels to categorize issues. We defined the following labels so far:

Labels for issue categories:
 * bug: this issue is a bug in the code
 * enhancement: this issue is a request for a new functionality or an enhancement request

Status of open issues:
 * help wanted: the feature request is approved and you are invited to contribute

Status/resolution of closed issues:
 * wontfix: while acknowledged to be an issue, a fix cannot or will not be provided

The labels can only be set and modified by committers.


### Issue Reporting Disclaimer

We want to improve the quality of TORG-CODEX and good bug reports are welcome! But our capacity is limited, thus we reserve the right to close or to not process insufficient bug reports in favor of those which are very cleanly documented and easy to reproduce. Even though we would like to solve each well-documented issue, there is always the chance that it will not happen - remember: TORG-CODEX is Open Source and comes without warranty.

Bug report analysis support is very welcome! (e.g. pre-analysis or proposing solutions)


## Contribute Code

You are welcome to contribute code to TORG-CODEX in order to fix bugs or to implement new features.

There are three important things to know:

1.  You must be aware of the GNU AGPL 3.0 or later (which describes contributions) and **agree to the Contributors License Agreement**. This is common practice in all major Open Source projects.
 For company contributors special rules apply. See the respective section below for details.
2.  There are **several requirements regarding code style, quality, and product standards** which need to be met (we also have to follow them). The respective section below gives more details on the coding guidelines.
3.  **Not all proposed contributions can be accepted**. Some features may e.g. just fit a third-party add-on better. The code must fit the overall direction of TORG-CODEX and really improve it. The more effort you invest, the better you should clarify in advance whether the contribution fits: the best way would be to just open an issue to discuss the feature you plan to implement (make it clear you intend to contribute).

### Contributor License Agreement

When you contribute (code, documentation, or anything else), you have to be aware that your contribution is covered by the 
same [GNU AGPL 3.0 or later](https://www.gnu.org/licenses/agpl-3.0.txt) that is applied to TORG-CODEX itself, including
the additional permission for libraries under the Eclipse Public License in [LICENSE-EXCEPTION.md](LICENSE-EXCEPTION.md).
If you want to contribute to parts not licensed under the AGPL then you need to agree to the license given for that part of the 
software. Please contact [Support](support@kaiserpfalz-edv.de) for this.
In particular you need to agree to the Individual Contributor License Agreement,
which can be [found here](https://gist.github.com/klenkes74/b76f623edb7830b4344ef2d5e373075e).
(This applies to all contributors, including those contributing on behalf of a company). If you agree to its content, you 
simply have to use the sign-off function of git as during the commit.

#### Company Contributors

If employees of a company contribute code, in **addition** to the individual agreement above, there needs to be one company 
agreement submitted. This is mainly for the protection of the contributing employees.

A company representative authorized to do so needs to download, fill, and print the
[Corporate Contributor License Agreement](https://github.com/paladins-inn/pandurart/blob/master/KES%20Corporate%20Contributor%20License%20Agreement%20(2019-12-31).pdf)
form. Then either:

- Scan it and e-mail it to [support@kaiserpfalz-edv.de](mailto:support@kaiserpfalz-edv.de)
- Send it by traditional letter to: *Kaiserpfalz EDV-Service, Roland T. Lichti, Darmstädter Str. 12, 64625 Bensheim, 
  GERMANY*


### Contribution Content Guidelines

These are some of the rules we try to follow:

- Apply a clean coding style adapted to the surrounding code, even though we are aware the existing code is not fully 
  clean
- Use (4)spaces for indentation (except if the modified file consistently uses tabs)
- Use variable naming conventions like in the other files you are seeing (camelcase)
- use slf4j for logging
- Comment your code where it gets non-trivial
- Keep an eye on performance and memory consumption, properly destroy objects when not used anymore
- Write a unit test
- Do not do any incompatible changes, especially do not modify the name or behavior of public API methods or properties

### Released Dependencies from GitHub Packages

A component references the releases of the components it uses, not their snapshots (ADR-048). The reactor may hold
the next snapshot of a dependency while a consumer needs its release, so Maven resolves the release from GitHub
Packages: `.mvn/maven.config` loads `.mvn/settings.xml` as global settings with the repository `github-torg`
(`https://maven.pkg.github.com/Paladins-Inn/torg`, releases only). Your own `~/.m2/settings.xml` still applies.
GitHub Packages needs a login even for public packages. Either export `GITHUB_ACTOR` (your GitHub login) and
`GITHUB_TOKEN` (a token with `read:packages`), or add a server `github-torg` with these credentials to your own
settings. Without them, a build works only while your local repository holds the needed releases.

`.mvn/maven.config` also limits the wait for an answer of a repository to 60 seconds
(`aether.transport.http.requestTimeout`). The default of Maven is 30 minutes, so one lost connection could stop a
build for a quarter of an hour. For a slow connection, set a higher value in milliseconds on the command line.

### Scoped and Cached Builds

The repository is one Maven reactor with four aggregators: `core-root` (shared Torg core modules), `codex-root`
(Torg Codex), `dcis-root` (Delphi Council Information System, DCIS), and `torg-data` (the schema, test data, and open
data modules of both systems, each with a version of its own) (ADR-036, ADR-047). While you work on one system,
build only that system and the modules it uses. The same rules apply to developers and to AI agents.

The following table lists the scoped build of each system:

| Change in | Command |
| :-- | :-- |
| Torg Codex (`codex-root/`) | `./mvnw clean verify -pl :torg-codex -am` |
| DCIS (`dcis-root/`) | `./mvnw clean verify -pl :dcis -am` |
| One module, for example `codex-data` | `./mvnw clean verify -pl :codex-data -am` |
| One core module, for example `torg-images` | `./mvnw clean verify -pl :torg-content -am` |
| Data modules of the Torg Codex (`torg-data/codex-data-*`) | `./mvnw clean verify -pl :codex-data-schema,:codex-data-test,:codex-data-open -am` |
| Data modules of DCIS (`torg-data/dcis-data-*`) | `./mvnw clean verify -pl :dcis-data-schema,:dcis-data-test,:dcis-data-open -am` |
| Core Earth News (`cen-root/`) | `./mvnw clean verify -pl :cen -am` |
| Data modules of Core Earth News (`torg-data/cen-data-*`) | `./mvnw clean verify -pl :cen-data-schema,:cen-data-test,:cen-data-open -am` |

The option `-am` (`--also-make`) adds the modules that the selected module depends on. The module `torg-codex` uses
all other Torg Codex modules, and `dcis` uses all other DCIS modules and `codex-domain`. A module that the
application does not use needs its own entry in `-pl`.

Run the full build `./mvnw clean verify` in these cases:

- before you merge a change, to show that no other system breaks (constitution, Principle VIII);
- after a change below `core-root/`, because all systems use the core modules;
- after a change of the root `pom.xml`, of `.mvn/`, or of `mvnw`;
- after a change of `codex-domain`, because the DCIS uses it too.

#### Build Cache

The [Maven Build Cache Extension](https://maven.apache.org/extensions/maven-build-cache-extension/) is active in
every local build (`.mvn/extensions.xml`). Its rules are in `.mvn/maven-build-cache-config.xml`. The extension
works as follows:

- It computes a key for each module from the effective POM, all files below `src/`, the plugin and dependency
  versions, and the keys of the reactor modules that the module depends on.
- It stores the outputs of a module in `~/.m2/build-cache` only after a build that ran `clean`.
- If a later build finds an entry with the same key, it restores the JAR files and `target/classes` of the module
  and skips all plugins of the module, including Surefire, Failsafe, and the JaCoCo gate.
- The goals `install:install` and `deploy:deploy` always run, also for a restored module. So `./mvnw clean install`
  writes every module of the build to `~/.m2/repository`, and a build outside the reactor, such as the private
  repository `torg-data-closed`, gets the current artefacts.
- If you change a module, the module and every module that depends on it get a new key and build again.
- It never reuses an entry from a build that skipped or filtered tests, ignored test failures, or skipped the JaCoCo
  gate, Checkstyle, or the compiler. For example, an entry from `-DskipTests` does not replace a build with tests.

`-DskipTests` also sets `jacoco.skip` and `checkstyle.skip` (the profile `skip-tests-skips-checks` of `torg-parent` and
`spring-boot-starter-parent`), because a build without tests has no coverage to check. To run Checkstyle anyway, add
`-Dcheckstyle.skip=false`; a value on the command line wins over the profile.

Build with `clean` before you install modules for another repository, for example
`./mvnw -pl :codex-data -am clean install`. Without `clean`, the JAR file of a module can contain files of deleted
sources. Maven never removes such files from `target/classes`, and the cache restores `target/classes` over them.
If the cache entry ends before `package`, for example after `./mvnw clean test`, Maven then packages them into the
JAR file and installs it.

Use these options to control the cache:

- `-Dmaven.build.cache.enabled=false` switches the cache off for one build.
- `-Dmaven.build.cache.skipCache=true` builds all modules again and stores the new result.
- `rm -rf ~/.m2/build-cache` deletes all entries.

The cache stays on your machine. It has no remote storage, and you MUST NOT share or upload it: in a checkout with
the git-ignored protected data, its entries contain that data.

#### Builds in CI

The GitHub workflows build only what a change affects:

- `torg-codex-container.yml`, `dcis-container.yml`, and `cen-container.yml` start for changes of their system, of `core-root/`, of the
  shared parent `spring-boot-starter-parent/`, of the root `pom.xml`, of `.mvn/`, of `mvnw`, or of the workflow
  itself. The DCIS workflow also starts for changes of
  `codex-domain`. Each builds only its application with `-pl :<module> -am`.
- `codex-data-images.yml`, `dcis-data-images.yml`, and `cen-data-images.yml` build the schema image and the open data image of their system
  (ADR-047) for changes of their inputs below `torg-data/`. The combined database updater image `torg-codex-db-update` is no longer built in CI.
- `maven-packages.yml` starts for changes of the reactor on `main`. It publishes the Maven artifacts that
  `torg-data-closed` builds against to GitHub Packages. `tools/versions/packages.py` builds and publishes only changed
  snapshots and missing modules of a release, with all tests. To see its plan, run
  `python3 tools/versions/packages.py --dry-run` with a token (see `GITHUB_ACTOR` and `GITHUB_TOKEN` above). If a run
  fails, start it again.
- `sonarqube-cloud.yml` builds the full reactor with all tests for every pull request, by hand, and every night if
  `main` changed. A push to `main` does not start it (ADR-057).
- `codeql.yml` checks the workflows and the Python tools for security problems when they change, and once a week
  (ADR-057).
- `release-please.yml` starts for every push to `main` and keeps the release pull requests of release-please up to
  date (ADR-048). It runs once for each changed system (`codex`, `dcis`, `cen`, and `shared`), each with its own
  configuration and manifest in `.github/release-please/`. A run by hand looks at every system. If a run fails, for
  example because the API quota of the GitHub App is used up, start it again. After a release, it builds the release images and calls `versions.yml`
  (command `follow`).
- `versions.yml` starts for every push to `main` and moves a component with a release-relevant change to its next
  `-SNAPSHOT` version (command `snapshot`); it opens and merges a pull request for that. It runs the tests of
  `tools/versions/` in every pull request and fails a release pull request that references a `-SNAPSHOT` version of
  another component or lacks the labels `autorelease: pending` and `system: <system>`. By hand, it offers `use-snapshot <consumer> <dependency>` (a consumer uses the snapshot of a
  dependency on purpose) and `reconcile` (ADR-048). Never change a version by hand.

CI switches the build cache off. Every workflow sets the environment variable
`MAVEN_ARGS: -Dmaven.build.cache.enabled=false`, which Maven reads in every call. A runner starts with an empty cache,
so the cache would only cost time there. A release and an image MUST come from a full build without cache entries.

#### Releases

release-please releases the components of this repository from the Conventional Commits on `main` (ADR-048):
`torg-parent`, `spring-boot-starter-parent`, `core-root`, `codex-root`, and `dcis-root`. Each has its own SemVer
version, changelog, and tags such as `codex/v1.5.0`. Between releases, the versions end with `-SNAPSHOT`.

1. Write every commit as a Conventional Commit. `fix` raises the patch version, `feat` the minor version, and `!` or a
   `BREAKING CHANGE:` footer the major version. The commit counts for the components whose directories it changes.
2. Write the commit message for the reader of the changelog: release-please copies the description of each `feat`,
   `fix`, `perf`, `deps`, and `revert` commit into the changelog of the component. Other types, `chore` included,
   start no release.
3. Name the new Spring Boot version in a commit of type `deps` when the shared parent changes it, so its changelog
   names the Spring Boot version of each release.
4. To release a component, review and merge its release pull request `chore(main): release <component> <version>`.
5. After the release, the component keeps its release version. `versions.yml` moves its consumers to the new release
   at once; their release pull requests wait until you want to release them.
6. Release a component after the components it depends on: the check `guard` of a release pull request fails while
   it references a `-SNAPSHOT` version of another component. The Torg Codex, the DCIS, and Core Earth News do not
   depend on each other, so you can merge their release pull requests at the same time.

Change a shared build setting (test setup, coverage gate, Checkstyle, versions of third-party libraries) in both
`torg-parent` and `spring-boot-starter-parent`. Do not change versions or the module changelogs by hand. This includes
the changelog articles `articles/changelog.md` of `torg-codex` and `dcis`: release-please writes the changelogs
(constitution, section 7).

### How to contribute - the Process

1. Make sure the change would be welcome (e.g. a bugfix or a useful feature); best do so by proposing it in a GitHub issue
2. Create a branch forking the cla-assistant repository and do your change
3. Commit and push your changes on that branch
4. In the commit message
 - Describe the problem you fix with this change.
 - Describe the effect that this change has from a user's point of view. App crashes and lockups are pretty convincing for 
   example, but not all bugs are that obvious and should be mentioned in the text.
 - Describe the technical details of what you changed. It is important to describe the change in a most understandable way 
   so the reviewer is able to verify that the code is behaving as you intend it to.
5. If your change fixes an issue reported at GitHub, add the following line to the commit message:
  - ```Fixes #(issueNumber)```
  - Do NOT add a colon after "Fixes" - this prevents automatic closing.
6. Create a Pull Request
7. Follow the link posted by the TORG-CODEX to your pull request and accept it, as described in detail above.
8. Wait for our code review and approval, possibly enhancing your change on request
  - Note that the TORG-CODEX developers also have their regular duties, so depending on the required effort for reviewing, 
    testing and clarification this may take a while

9. Once the change has been approved we will inform you in a comment
10. We will close the pull request, feel free to delete the now obsolete branch
