# Personal Ratings of Operatives on Briefings, Debriefs, Reports, and the Personnel File (Design)

Status: approved, 2026-12-26.

## Intent

A debrief and a report rate every confirmed operative with a success level (`OutcomeLevel`) and a short text. The
player who controls an operative wants to see this rating wherever the briefing or the report appears, and wants to
challenge it with an arbitration. Other handlers must not read the ratings of operatives that they do not control.

## Goals

* The briefing page lists the personal rating (success level and short text) of every confirmed team member.
* The debrief page and the report page show the personal ratings by the same rule.
* Every tile of the personnel file shows the personal rating of the operative and the button **Request arbitration**.
* One visibility rule everywhere: the rating of an operative is visible to the handler who controls the operative and
  to the users who may edit the debrief or the report (commander, managers), as the report page does today
  (`ReportViewMapper.member`, `debriefVisible`).

## Non-goals and anti-goals

* An arbitration about a single operative entry. An arbitration always challenges the whole debrief or report; the
  starter describes the point in the free text of the arbitration form (ADR-060).
* No new rights to start an arbitration: `ArbitrationQuery.mayStart` decides as today.
* Anti-goal: a handler reads the rating of an operative of another handler on any page or in any API answer that this
  change touches.

## Constraints

* Hexagonal layers; no schema change; no change of the REST contracts.
* The debrief page shows all personal entries to every reader today. The new rule restricts it; this is intended.
* Tests: JUnit 5, AssertJ, Mockito; 100 % coverage; synthetic data. Integration tests and the full build run once at
  the end.

## Approaches

1. **One rule after the model of the report page (chosen).** Briefing, debrief, report, and personnel file use the same
   rule. Consistent; the report page stays as it is.
2. **Rules per page.** For example, all readers on the debrief page and owners only on the personnel file. Rejected:
   inconsistent, and it leaks ratings to other handlers.

## Decided Parts of the How

* **Briefing page:** the team list shows success level and short text per confirmed member if the rule allows it.
* **Debrief page:** the entries are filtered by the rule; a handler sees only the entries of the own operatives.
* **Personnel file:** each tile shows the personal success level and the short text by the same rule: the handler of
  the operative, the commander, and the managers (`ORGA`, `JUDGE`, `ADMIN`). Call of the agent: the services load the
  briefing or report of each tile anyway, so the commander costs no extra query. Today the success level on a tile is
  also visible to other handlers who may read the debrief; this change removes that.
* **The rule lives in the application layer:** `BriefingVisibility.canReadRating` and `ReportVisibility.canReadRating`.
  `DebriefService` drops the entries that the caller may not read from every debrief it returns for reading, so the
  briefing page and the debrief page cannot leak them.
* **Button Request arbitration on a tile:** the subject is the debrief of the briefing, or the report. The button links
  to the start form of the arbitration (`ArbitrationPagesController.NEW?type=…&id=…`) and appears only if
  `ArbitrationQuery.mayStart` allows it for the caller.
* Documentation: ADR-041 and ADR-060 (changelog rows where the decisions change), the building block view of debrief,
  report, and briefing, and the user documentation of the personnel file, briefings, and reports.
* Conventional Commit type `feat(dcis)`, on a branch of its own after the patch release of `OutcomeLevel`.

## Left to the Builder

* Where the short text of the operative enters the ports `OperativeBriefing` and `OperativeReport` (new fields or a
  separate query), and how the personnel file avoids one `mayStart` call per tile if that becomes slow.
* The layout of rating and button inside the tile, in the style of the existing tiles.
