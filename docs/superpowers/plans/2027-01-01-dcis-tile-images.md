# DCIS Tile Images Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps
> use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Briefing tiles show the image of their mission; report tiles without an image show the image of their NTO.

**Architecture:** A new driving port resolves image URLs for the ids of the briefings and reports that a page already
shows. The web mappers put the image into the tile views.

**Tech Stack:** Java 25, Spring, Spring Data JPA, JTE, JUnit 5, AssertJ, Mockito.

**Spec:** `docs/superpowers/specs/2027-01-01-dcis-tile-images-design.md`

## Global Constraints

- Constitution (`CLAUDE.md`): `dcis-application` stays framework-free; adapters own JPA; no schema change.
- The image follows the visibility of the briefing or report, never that of the mission or NTO. Only ids of tiles that the
  reader already sees go into the lookup. Nothing but the image URL leaves the lookup.
- The calendar views stay without images. No change of REST API, MCP tools, or events.
- New code has full line and branch coverage. Existing tests change only where a constructor or a context needs the new
  collaborator; no assertion changes. Name every changed test file to the project owner before a push.

## Review Focus

- A mission or note that is deleted or unpublished: the tile still shows its image.
- A report with an empty or blank image URL: it counts as "no image".
- A report without a note, or a note without an image: no image, no error.
- More than 100 activities of an operative: the lookup gets only the ids of the shown page.
- An empty page: no repository call.

---

### Task 1: Image Lookup

**Files:**
- Create: `dcis-root/dcis-application/src/main/java/de/paladinsinn/torg/dcis/application/port/in/TileImageQuery.java`
- Create: `dcis-root/dcis-application/src/main/java/de/paladinsinn/torg/dcis/application/service/TileImageService.java`
- Modify: `BriefingPersistencePort`, `ReportPersistencePort`, `NoteToOperativesPersistencePort` (`.../port/out`), their
  adapters in `dcis-data`, and the use case configuration of `dcis`
- Test: `dcis-application/src/test/java/.../service/TileImageServiceTest.java`, new `findByIds` cases as new test
  methods for the three adapters in `dcis-data`

**Interfaces:**
- Produces: `Map<UUID, String> TileImageQuery.briefingImages(Collection<UUID> briefings)` and
  `Map<UUID, String> TileImageQuery.reportImages(Collection<UUID> reports)`; ids without an image are absent.
- Produces: `List<Briefing|Report|NoteToOperatives> findByIds(Collection<UUID> ids)` on the three ports, deleted
  entries included, like `MissionPersistencePort#findByIds`.

- [ ] **Step 1:** Write `TileImageServiceTest`: `briefingShowsTheImageOfItsMission`,
  `deletedOrUnpublishedMissionStillGivesItsImage`, `reportKeepsItsOwnImage`, `reportWithBlankImageTakesTheImageOfTheNote`,
  `reportWithoutNoteHasNoImage`, `emptyIdsReadNothing` (`verifyNoInteractions`).
- [ ] **Step 2:** Run `./mvnw -o test -pl dcis-root/dcis-application -am -Dtest=TileImageServiceTest
  -Dsurefire.failIfNoSpecifiedTests=false`; expected: compilation failure (`TileImageService` missing).
- [ ] **Step 3:** Add the ports, the service (one query per kind of object, no query per tile), the adapter methods, and
  the bean.
- [ ] **Step 4:** Run `./mvnw -o verify -pl dcis-root/dcis-data,torg-data/dcis-data-open -am`; expected: `BUILD SUCCESS`.
- [ ] **Step 5:** Commit `feat(dcis): look up the images of briefing and report tiles`.

### Task 2: Tiles

**Files:**
- Modify (below `dcis-root/dcis/src/main`): `web/model/BriefingTileView.java`, `web/TileViewMapper.java`,
  `web/ReportViewMapper.java`, `web/BriefingViewMapper.java`, `web/HomeViewMapper.java`, the page controllers that build
  these tiles (briefing, mission, report, note, activity, home), and `jte/dcis/fragments/briefingTile.jte`,
  `reportTile.jte`, `noteReports.jte` (comments)
- Test: new test methods in the tests of these mappers and controllers

**Interfaces:**
- Consumes: `TileImageQuery` of Task 1.
- Produces: `BriefingTileView` gets a last component `FramedImage image`; a constructor with the former components stays.
  The mapper methods get overloads with the image URL; `frame.image(url)` builds the `FramedImage`.

- [ ] **Step 1:** Write the tests: a briefing tile carries the mission image in the briefing list, on the home page, on
  the mission tab, and in the tabs of an operative and a commander; a report tile carries its own image or else that of
  the note in the report list, in those tabs, and on the Reports tab of a note; a tile without image renders no
  `dcis-tile-image`.
- [ ] **Step 2:** Run `./mvnw -o test -pl dcis-root/dcis,torg-data/dcis-data-open -am`; expected: the new tests fail.
- [ ] **Step 3:** Pass the images through the mappers; `briefingTile.jte` renders
  `@template.dcis.fragments.tileImage(image = tile.image())` like `reportTile.jte`. Controllers call the lookup once per
  page, with the ids of that page.
- [ ] **Step 4:** Run `./mvnw -o verify -pl dcis-root/dcis,torg-data/dcis-data-open -am`; expected: `BUILD SUCCESS`.
- [ ] **Step 5:** Commit `feat(dcis): show mission and note images on briefing and report tiles`.

### Task 3: Documentation

**Files:**
- Modify: `docs/modules/ROOT/pages/dcis/players/missions-briefings.adoc` (the sections about tiles, the mission page, the
  personnel file, and **Title Images**), and `reports.adoc` if it describes report tiles

- [ ] **Step 1:** Describe which image a briefing tile and a report tile show, and that it appears whenever the briefing
  or report is visible. Remove "without an image" for briefings and reports.
- [ ] **Step 2:** Run `git grep -n "without an image\|without image" docs/modules/ROOT/pages/dcis`; expected: no stale
  statement about briefing or report tiles.
- [ ] **Step 3:** Commit `docs(dcis): describe the images on briefing and report tiles`.
