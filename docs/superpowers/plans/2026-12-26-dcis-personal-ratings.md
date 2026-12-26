# Personal Ratings of Operatives Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or
> superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Show the personal rating (success level and short text) of an operative on the briefing page, the debrief
page, the report page, and the personnel file, visible only by one rule, plus the button **Request arbitration** on the
tiles of the personnel file.

**Architecture:** One rule in the application layer (`canReadRating`: may edit the briefing/report, or owns the
operative). `DebriefService` filters the debrief entries it returns for reading; `BriefingService` and `ReportService`
fill the personal rating of `OperativeBriefing`/`OperativeReport` only under the rule. The web layer only displays
what the ports return and asks `ArbitrationQuery.mayStart` for each tile.

**Tech Stack:** Java 25, Spring Boot, JTE, Lombok, JUnit 5, AssertJ, Mockito.

**Spec:** `docs/superpowers/specs/2026-12-26-dcis-personal-ratings-design.md`

## Global Constraints

* Constitution `CLAUDE.md`: hexagonal layers, no framework types in `application.port`/`application.service`.
* No schema change, no REST contract change.
* 100 % line, branch, and method coverage; synthetic data only; existing tests change only where the new rule changes
  the expected result (user approval of 2026-12-26 covers these).
* Integration tests (`*IT`, `*UiIT`) and coverage check run ONCE at the end (Task 6). During Tasks 1–5 run
  `./mvnw -o -pl <module> test -Djacoco.skip=true`.
* Branch `feat/dcis-personal-ratings`, based on the `OutcomeLevel` fix; rebase onto `main` after the fix is merged.
  Squash commit `feat(dcis): show the personal ratings of operatives to their handlers and start arbitrations from the
  personnel file`.

## Review Focus

* A handler with operatives in the same briefing as another handler: must see only the own entries (Task 1, Task 2).
* A briefing without a debrief, or with a deleted debrief: tile shows no rating and no button (Task 2, Task 3).
* An operative in the briefing whose entry has no success yet (`null`): no label, no crash (Task 3, Task 4).
* A commander who is also the handler of an operative of the briefing: sees all entries once, no duplicates (Task 1).
* The debrief edit form of the commander still lists all entries after the filter (Task 1).

---

### Task 1: Rule and Filter of Debrief Entries

**Files:**
- Modify: `dcis-root/dcis-application/src/main/java/de/paladinsinn/torg/dcis/application/port/in/BriefingVisibility.java`
- Modify: `dcis-root/dcis-application/src/main/java/de/paladinsinn/torg/dcis/application/port/in/ReportVisibility.java`
- Modify: `dcis-root/dcis-application/src/main/java/de/paladinsinn/torg/dcis/application/service/DebriefService.java`
- Test: `BriefingVisibilityTest`, `ReportVisibilityTest` (create if missing), `DebriefServiceTest`

**Interfaces:**
- Produces: `static boolean BriefingVisibility.canReadRating(Briefing briefing, boolean ownsOperative, OperativeCaller caller)`
  = `canEdit(briefing, caller) || (!caller.isAnonymous() && ownsOperative)`.
- Produces: `static boolean ReportVisibility.canReadRating(Report report, boolean ownsOperative, OperativeCaller caller)`
  = `canEdit(report, caller) || (!caller.isAnonymous() && ownsOperative)`.
- Produces: `DebriefService.findByIdForRequest` and `findByBriefing` return the debrief with `team` reduced to the
  entries whose operative the caller owns, unless `canEdit(briefing, caller)`. `search` stays unchanged (lists show no
  team entries). Javadoc of `BriefingVisibility` gets the bullet: "A personal rating in a debrief or report is seen by
  the commander, the managers, and the handler of the operative."

- [ ] **Step 1: Failing tests**
  * `canReadRatingForCommanderManagersAndOwnerOnly`: commander → true; `ORGA`/`JUDGE`/`ADMIN` → true; other signed-in
    handler with `ownsOperative=false` → false; with `true` → true; anonymous with `true` → false. Same for reports.
  * `DebriefServiceTest.aHandlerReadsOnlyTheEntriesOfTheOwnOperatives`: debrief with entries of operatives A (owner
    caller) and B (other owner); caller is a handler with a confirmed operative A → `findByIdForRequest(...).getTeam()`
    contains exactly A; `findByBriefing` likewise.
  * `DebriefServiceTest.theCommanderReadsAllEntries`: commander of the briefing → both entries.
  * `DebriefServiceTest.aCommanderWhoAlsoHandlesAnOperativeReadsEveryEntryOnce`: → exactly A and B.
- [ ] **Step 2: Run** `./mvnw -o -pl dcis-root/dcis-application test -Djacoco.skip=true` → the new tests fail.
- [ ] **Step 3: Implement** the two rules and the filter (operative owners via the existing operative persistence
  port of `DebriefService`; one `findByIds` for the team, no query per entry).
- [ ] **Step 4: Run** the module tests → PASS. Adapt existing `DebriefServiceTest` expectations only where a non-editor
  read all entries before; list them in the commit body.
- [ ] **Step 5: Commit** `feat(dcis): show debrief entries only to the commander, managers, and the handler`.

### Task 2: Personal Rating in the Ports of the Personnel File

**Files:**
- Modify: `.../application/port/in/OperativeBriefing.java`, `OperativeReport.java`, `Activity.java`
- Modify: `.../application/service/BriefingService.java` (`briefingsOfOperative`), `ReportService.java`
  (`reportsOfOperative`), `ActivityService.java`
- Test: `BriefingServiceTest`, `ReportServiceTest`, `ActivityServiceTest`

**Interfaces:**
- Consumes: Task 1 rules.
- Produces: `OperativeBriefing(UUID briefing, UUID mission, String missionName, String faction, OffsetDateTime date,
  String location, ParticipationStatus status, boolean crossFaction, OutcomeLevel success, String successText,
  UUID debrief, OffsetDateTime deleted)`; `success`/`successText` only if `BriefingVisibility.canReadRating(briefing,
  caller.owns(owner.getOwner()), caller)` and the debrief is readable (existing check); `debrief` = id of the active
  debrief readable by the caller, else `null`.
- Produces: `OperativeReport(..., OutcomeLevel success, String successText, OffsetDateTime deleted)`; `success` and
  `successText` only if `ReportVisibility.canReadRating(report, caller.owns(owner.getOwner()), caller)`.
- Produces: `Activity(..., String success, String successText, ArbitrationSubject subject, OffsetDateTime deleted)`;
  `subject` = `ArbitrationSubject.debrief(debrief)` for a briefing with a debrief, `ArbitrationSubject.report(id)` for a
  report, `null` otherwise and on the commander pages.

- [ ] **Step 1: Failing tests**
  * `briefingsOfOperativeHideTheRatingFromOtherHandlers`: caller handles another operative of the same briefing →
    `success` and `successText` are `null`, `debrief` is set.
  * `briefingsOfOperativeShowTheRatingToTheOwnerAndTheCommander`: owner → `success=GOOD`, `successText="Synthetic
    note."`; commander → same.
  * `reportsOfOperativeHideTheRatingFromOtherHandlers` / `...ShowTheRatingToTheOwnerAndTheCommander` analogous.
  * `ActivityServiceTest.activitiesCarryTheTextAndTheSubject`: briefing with debrief → `subject` is
    `ArbitrationSubject.debrief(<id>)`; briefing without debrief → `null`; report → `ArbitrationSubject.report(<id>)`.
- [ ] **Step 2: Run** module tests → fail.
- [ ] **Step 3: Implement**; adapt every constructor call of the three records (compile errors guide).
- [ ] **Step 4: Run** `./mvnw -o -pl dcis-root/dcis-application,dcis-root/dcis test -Djacoco.skip=true` → PASS.
- [ ] **Step 5: Commit** `feat(dcis): carry the personal rating and the arbitration subject into the personnel file`.

### Task 3: Personnel File Tiles

**Files:**
- Modify: `dcis-root/dcis/src/main/java/de/paladinsinn/torg/dcis/web/ActivityPagesController.java` (`ofOperative`)
- Modify: `.../web/TileViewMapper.java` (`activity`), `.../web/BriefingViewMapper.java` (`activities`),
  `.../web/model/ActivityView.java`
- Modify: `dcis-root/dcis/src/main/jte/dcis/fragments/activityTile.jte`
- Modify: `dcis-root/dcis/src/main/resources/i18n/messages*.properties` only if a new label is needed (reuse the label
  of the existing button **Request arbitration**)
- Test: `ActivityPagesControllerTest`, `TileViewMapperTest`, template test of the tile

**Interfaces:**
- Consumes: `Activity.successText()`, `Activity.subject()`; `ArbitrationQuery.mayStart(ArbitrationSubject, OperativeCaller)`.
- Produces: `ActivityView` gains `String successText` and `String arbitrationUrl`
  (`ctx + ArbitrationPagesController.NEW + "?type=" + subject.type().name() + "&id=" + subject.id()`, else `null`).
  `TileViewMapper.activity(Frame frame, Activity activity, boolean mayStartArbitration)`; the commander pages pass
  `false`.

- [ ] **Step 1: Failing tests**: controller calls `mayStart` only for activities with a subject and passes the result;
  mapper builds the URL exactly as above and `null` without a subject or without permission; template renders text and
  button only when set (button `href` equals the URL).
- [ ] **Step 2–4:** run → fail, implement, run → PASS.
- [ ] **Step 5: Commit** `feat(dcis): show the personal rating and the arbitration button on the personnel file`.

### Task 4: Briefing Page Lists the Personal Ratings

**Files:**
- Modify: `.../web/model/BriefingDetailView.java` (`TeamMember` gains `String success`, `String successText`)
- Modify: `.../web/BriefingViewMapper.java` (`briefingDetail`)
- Modify: `dcis-root/dcis/src/main/jte/dcis/pages/briefingDetail.jte`
- Test: `BriefingViewMapperTest`, `BriefingsTemplatesTest` (or the existing template test of the page)

**Interfaces:**
- Consumes: the debrief from `DebriefQuery.findByBriefing`, already filtered by Task 1.
- Produces: `TeamMember(..., String success, String successText)`: label of `entry.getSuccess()` and the description
  of the entry of the same operative in the debrief; both `null` if the debrief has no entry for the operative.

- [ ] **Step 1: Failing tests**: team member with an entry → label `t.label("success", "failed")` and the text; team
  member without an entry → both `null`; template shows them only when set.
- [ ] **Step 2–4:** run → fail, implement, run → PASS.
- [ ] **Step 5: Commit** `feat(dcis): list the personal ratings on the briefing page`.

### Task 5: Documentation

**Files:**
- Modify: `docs/modules/arc42/pages/04_solution_strategy/dcis/roles.adoc` (who sees personal ratings)
- Modify: `docs/modules/arc42/pages/05_building_block_view/dcis/level3/debrief.adoc`, `report.adoc`, `briefing.adoc`
- Modify: BDD features below `docs/modules/arc42/attachments/bdd/dcis/` (debrief view, personnel file) and the include
  line ranges that point into changed feature files
- Modify: ADR-060 (`060_dcis-arbitrations-and-judge-assignment.adoc`): the button also on the personnel file; changelog
  row 2026-12-26. Read ADR-041 and ADR-007 first; add a changelog row only where a decision changes.
- Modify: user docs `docs/modules/ROOT/pages/dcis/players/missions-briefings.adoc` (Personnel File), `game-masters/briefings.adoc`,
  `players/reports.adoc`
- Move: spec and this plan into `docs/superpowers/specs/` and `docs/superpowers/plans/`

- [ ] **Step 1:** write the changes (British English, constitution section 8, no blank line around
  `include::partial$config.adoc[]`).
- [ ] **Step 2: Commit** `docs(dcis): describe the personal ratings and the arbitration button of the personnel file`.

### Task 6: Final Verification (once)

- [ ] **Step 1:** rebase onto `main`.
- [ ] **Step 2:** `./mvnw -o -pl dcis-root/dcis-domain,dcis-root/dcis-application,dcis-root/dcis-data,dcis-root/dcis -amd verify`
  → BUILD SUCCESS, no JaCoCo rule violated.
- [ ] **Step 3:** leak check of `torg-data-closed` (`leak_check.py`) → no finding.
- [ ] **Step 4:** squash merge into `main` after the user's go.
