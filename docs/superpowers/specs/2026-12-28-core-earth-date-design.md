# Core Earth Date, Campaign, Factions of the Codex, and Change Log (Design)

Status: approved, 2026-12-28.

## Intent

The DCIS and Core Earth News (CEN) know only real points in time, but the game world has a time of its own: the
Possibility Wars start on 2017-04-02. Game objects therefore get a Core Earth Date (CED), and one campaign object leads
the current CED. The Codex leads the factions and the cosms, and the DCIS takes them over by event. The history shows
what a change did to an object, with the values before and after.

## Decisions of the Project Owner

| Topic | Decision |
| :--- | :--- |
| Campaign | Exactly one: slug, name, short description, current CED, hero factions, villain factions. `ORGA` and `ADMIN` change it. No creation and no deletion in the UI or the API. |
| Start value of the campaign CED | `2017-04-02`, also for the existing installation |
| Existing data | CED in March 2018; the current decision point has `2018-03-31` |
| Calendars | The briefing calendars of the DCIS use the real date of play. All other calendars use the CED, and the calendar page follows the campaign CED. |
| Assignment to decision points | Stays by the real date. The CED is only for display and sorting. |
| Display | The CED stands first and prominent; the real date is secondary and labelled. |
| Roles | `/dcis/orga/<campaign-slug>` and `/dcis/judge/<campaign-slug>` exist, and grant nothing for now |
| Factions | The Codex leads, with events for create, change, and delete. XP stays only in the DCIS. |
| Publications of factions | Bound to products, default `core-rulebook`, usual editorial permissions; `aysle-light`, `aysle-darkness`, and `aysle-balance` belong to `sourcebook-aysle`; new faction `aysle` (around Uthorion) in `core-rulebook` |
| Cosms | By event from the Codex into the DCIS; initial stock by data load |
| Operatives | Always have a cosm and a faction; the default faction is `delphi-council` |
| Change log | Hibernate Envers in all applications, one generic view before and after |
| Module of the change log | `torg-persistence` leads: revisions, comparison, `HistoryWriter`, and the shared history display, modelled on that of the DCIS. `torg-security` tells who changed something. |
| Liquibase overview | JTE fragment in `torg-persistence` with order, date, changeset, version, and tag. The read access by JDBC is an exception that the ADRs MUST document. |
| Consent | One joint consent for the website and Discord |
| SonarQube Cloud | Solve the open issues; close false positives with a comment |

## Constraints

* All rules of `CLAUDE.md`, the ADRs, and the concepts. ADRs change in place with a row in their changelog.
* Codex, DCIS, and CEN are productive: applied changesets are immutable. Before 1.0.0, CEN has the exceptions of ADR-065.
* New event fields are optional, so that running versions of CEN keep working.
* CEN has no REST API and no API keys (ADR-065): the drill-down in CEN is on the web pages only.
* No protected text in this repository. The text of the faction `aysle` is written for this purpose, never quoted.

## Fixed Contracts between the Packages

### Core Earth Date

* Java type `java.time.LocalDate`, field and column `ced` (`date`), JSON `ced` as `YYYY-MM-DD`. Never a conversion of the
  time zone.
* On `Mission`, `Briefing`, `Debrief`, `Report`, `NoteToOperatives`, and `DecisionPoint`. Preset with the campaign CED; a
  debrief takes the CED of its briefing.
* The columns are nullable in this release. `NOT NULL` follows in a later release (ADR-011).

### Campaign

* Slug `delphi-council`, name `Delphi Council`, CED `2017-04-02`. Hero faction: `delphi-council`. Villain factions:
  `living-land`, `aysle`, `tharkold`, `orrorsh`, `pan-pacifica`, `cyberpapacy`, `nile-empire`. `aysle-light`,
  `aysle-darkness`, and `aysle-balance` stand in no list. A faction stands in at most one of the lists. The slug is
  immutable.
* Routing keys `dcis.campaign.created`, `dcis.campaign.updated`, and `dcis.campaign.deleted`; the CloudEvent types follow
  the pattern of the event catalogue, version 1.
* Data: `CampaignData(UUID id, Integer version, OffsetDateTime created, OffsetDateTime modified, OffsetDateTime deleted,
  String slug, String name, String shortDescription, LocalDate ced, List<String> heroFactions,
  List<String> villainFactions)`.
* The DCIS sends the current state again on request of an administrator: the campaign and all objects with a CED, as
  `updated`, without a history entry.

### Factions and Cosms of the Codex

* Routing keys `torg-codex.faction.created|updated|deleted` and `torg-codex.cosm.created|updated|deleted`, version 1.
* A faction event carries only what an anonymous reader sees, with the slugs of the publications and the image URLs. If the
  description is censored, the field is `null`, and the DCIS keeps its own text.
* A cosm event carries only id, slug, name, and revision, because the other fields are bound to products (ADR-019).
* The initial stock of the Codex has eleven factions: the ten of `dcis-data-open` with the same UUIDs and slugs, and
  `aysle`, which `dcis-data-open` gets with the same UUID.

### Change Log

* Package `de.paladinsinn.torg.core.persistence.history` in `torg-persistence` for `HistoryWriter`, `HistoryTask`,
  `HistoryBoundary` (moved from `torg-security`), the revision entity, and the comparison; `history.web` for the view model.
  Fragments: `torg/history/history.jte` and `torg/database/changelog.jte`.
* `torg-security` depends on `torg-persistence`, never the other way round. An SPI of `torg-persistence` asks for the UUID of
  the acting user profile; it is empty for jobs and events.
* Audited: the user profiles, the DCIS objects with a history, the editable catalogue entries of the Codex, and the
  articles of CEN. Not audited: contact data, keys, link codes, evidence, history tables, and the source copies in CEN.
* A purge and a pseudonymisation remove the personal data from the audit rows in the same transaction. The withdrawal of a
  consent removes nothing (ADR-041).
* A reader sees in the comparison at most what the reader may see on the object. Audit rows of the Codex hold protected
  text: only within `EditorialScope`.
* A data load bypasses Envers. The changed fields therefore come from the modified flags of Envers.

## Details per Package

| Package | Content |
| :--- | :--- |
| P0 | Issues of SonarQube Cloud |
| P1a | Trial of Envers with Hibernate 7.4, `ddl-auto=validate`, and a schema of its own; result in the new ADR-066 |
| P1b | Change log in `torg-persistence`, `torg-security`, and the DCIS |
| P1c | Shared history display and drill-down |
| P1d | Change log in the Codex |
| P1e | Change log in CEN |
| P1f | Liquibase overview |
| P2a | Campaign object, page, REST, roles, and event of the DCIS |
| P2b | CED in the DCIS with migration, UI, REST, events, and the repeated sending |
| P3 | CED and campaign in CEN |
| P4a, P4b | Factions in the Codex; faction and cosm events |
| P5 | Factions and cosms from the Codex in the DCIS |
| P6 | GitOps for DEV, commit only |
| P7 | New version of the declaration of consent |

### Migration of the Existing DCIS Data

Order all objects by their real date and spread them evenly from 2018-03-01 to 2018-03-30. A briefing is never before its
mission, and a debrief takes the CED of its briefing. The open decision point with the earliest target gets 2018-03-31, rated
ones lie before it, and later open ones get 2018-03-31.

### CEN

The local copy of the campaign starts with `2017-04-02`. A source event that only fills an empty CED creates no notice
`SOURCE_CHANGED`. Without a CED, an object gets the campaign CED at its receipt; existing operatives get `2018-03-01`.
Publication, expiry of drafts, and retention stay real times. CEN gets no debrief articles.

### Deletion of a Faction

The Codex deletes softly. The DCIS marks a faction with active operatives as withdrawn and offers it no longer; otherwise it
deletes it softly. XP and references stay.

### Writing Faction Endpoints of the DCIS

The pages to create, change, and delete a faction are removed. The writing REST endpoints stay for six months, marked as
deprecated (ADR-008).

## Approaches

* **Change log:** Envers, a snapshot column in the history, or a comparison written by hand. Chosen: Envers, because it
  needs the least code and tests; more tables are acceptable.
* **Lead of the change log:** `torg-security` or `torg-persistence`. Chosen: `torg-persistence`, because the data is about
  persistence, and `torg-security` only knows the actor.

## Verification

* Integration tests of the migration on existing data; the assignments to decision points stay identical.
* Events: older and repeated events change nothing; a changed campaign CED turns the page of the calendars in CEN.
* No value remains after a purge or a pseudonymisation. The output differs between anonymous readers and owners of
  `sourcebook-aysle`.
* UI tests (ADR-058) for the campaign page, the CED fields, the CEN calendars in two time zones, and the drill-down.
