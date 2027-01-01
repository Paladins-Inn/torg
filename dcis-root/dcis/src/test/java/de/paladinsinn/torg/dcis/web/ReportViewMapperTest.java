/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.TileImageQuery;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.ProfileName;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.application.port.in.ReportFilter;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportDebrief;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Option;
import de.paladinsinn.torg.dcis.web.model.ReportFormInput;
import de.paladinsinn.torg.dcis.web.model.ReportRegistrationView;
import de.paladinsinn.torg.dcis.web.model.TeamMemberView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.COMMANDER;
import static org.assertj.core.groups.Tuple.tuple;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.COMMANDER_ID;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.ORGA_ID;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.FOREIGN_ID;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.HANDLER;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.HOME;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.NOTE_ID;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.NOW;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.ORGA;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.OTHER;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.OWN_ID;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.REPORT_ID;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.member;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.operative;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.report;
import static de.paladinsinn.torg.dcis.web.ReportsWebFixtures.tile;
import static org.assertj.core.api.Assertions.assertThat;

/** The view models of the report pages: tiles, paging, team actions by role, and the form values. */
class ReportViewMapperTest {
    private final MessageLocalizer t = ReportsWebFixtures.localizer();
    private final Frame frame = ReportsWebFixtures.frame(t, true);
    private ReportViewMapper mapper;

    private final TileImageQuery images = mock(TileImageQuery.class);
    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        NoteViewMapper notes = new NoteViewMapper(t, ReportsWebFixtures.factions(), ReportsWebFixtures.properties(),
                ReportsWebFixtures.history());
        mapper = new ReportViewMapper(t, ReportsWebFixtures.factions(), ReportsWebFixtures.properties(),
                ReportsWebFixtures.history(), notes, new TileViewMapper(t), images);
    }

    @Test
    void aReportTileHasNoImageAndNamesTheReportType() {
        var tile = mapper.tile(frame, report());

        assertThat(tile.type()).isEqualTo("report");
        assertThat(tile.url()).isEqualTo("/ctx/reports/" + REPORT_ID);
        assertThat(tile.successLabel()).isEqualTo("Good success");
        assertThat(tile.deleted()).isFalse();
    }

    @Test
    void aMiddlePageOfAFilteredListLinksBothNeighboursAndKeepsTheFilter() {
        ReportFilter filter = new ReportFilter(COMMANDER_ID, NOW, NOW.plusDays(1), true);
        Page<Report> page = new Page<>(List.of(report()), 1, 12, 30);
        List<Option> commanders = List.of(new Option("", "All", false),
                new Option(COMMANDER_ID.toString(), "commander", true));

        var view = mapper.list(frame, filter, commanders, ORGA, page);

        assertThat(view.paging().page()).isEqualTo(2);
        assertThat(view.paging().pages()).isEqualTo(3);
        // The commander filter is the id of the user profile (ADR-056).
        assertThat(view.paging().previousUrl()).isEqualTo("/ctx/reports?commander=" + COMMANDER_ID
                + "&from=2026-12-01&to=2026-12-02&includeDeleted=true&page=1");
        assertThat(view.commanders()).isSameAs(commanders);
        assertThat(view.paging().nextUrl()).contains("page=3");
        assertThat(view.mayFilterCommander()).isTrue();
        assertThat(view.mayIncludeDeleted()).isTrue();
        assertThat(view.canCreate()).isTrue();
        assertThat(view.from()).isEqualTo("2026-12-01");
    }

    @Test
    void anUnfilteredSinglePageHasNoNeighboursAndAHandlerSeesNoManagerControls() {
        var view = mapper.list(frame, ReportFilter.all(), List.of(), HANDLER, new Page<>(List.of(), 0, 12, 0));

        assertThat(view.paging().pages()).isEqualTo(1);
        assertThat(view.paging().previousUrl()).isNull();
        assertThat(view.paging().nextUrl()).isNull();
        assertThat(view.mayFilterCommander()).isFalse();
        assertThat(view.mayIncludeDeleted()).isFalse();
        assertThat(view.canCreate()).isFalse();
        assertThat(view.from()).isNull();
    }

    @Test
    void theReportsOfANoteArePagedInTheFragment() {
        var view = mapper.noteReports(frame, "/ctx/notes-to-operatives/x/reports", false, ORGA,
                new Page<>(List.of(report()), 1, 12, 30));

        assertThat(view.paging().previousUrl()).isEqualTo("/ctx/notes-to-operatives/x/reports?page=1");
        assertThat(view.paging().nextUrl()).isEqualTo("/ctx/notes-to-operatives/x/reports?page=3");
        assertThat(view.tiles()).hasSize(1);
        assertThat(view.mayIncludeDeleted()).isTrue();
        assertThat(mapper.noteReports(frame, "/u", false, HANDLER, new Page<>(List.of(), 0, 12, 0)).paging()
                .previousUrl()).isNull();
        var deleted = report().delete(java.time.Clock.fixed(NOW.toInstant(), java.time.ZoneOffset.UTC));
        var withDeleted = mapper.noteReports(frame, "/u", true, COMMANDER,
                new Page<>(List.of(deleted, deleted.toBuilder().commander(ORGA_ID).build(), report()), 1, 12, 30));
        assertThat(withDeleted.includeDeleted()).isTrue();
        assertThat(withDeleted.paging().nextUrl()).isEqualTo("/u?page=3&includeDeleted=true");
        assertThat(withDeleted.tiles()).extracting(entry -> entry.canRestore()).containsExactly(true, false, false);
    }

    @Test
    void theCommanderConfirmsAndDebriefsAndTheHandlerOnlyUnregistersTheOwnOperative() {
        Report report = report(member(OWN_ID, ParticipationStatus.TENTATIVE),
                member(FOREIGN_ID, ParticipationStatus.CONFIRMED));
        List<ParticipantTile> tiles = List.of(tile(OWN_ID, ParticipationStatus.TENTATIVE, false),
                tile(FOREIGN_ID, ParticipationStatus.CONFIRMED, true));

        var asCommander = mapper.detail(frame, report, tiles, Optional.of(ReportsWebFixtures.note()), List.of(),
                COMMANDER, "team", List.of());
        var own = asCommander.team().get(0);
        var foreign = asCommander.team().get(1);

        assertThat(asCommander.canEdit()).isTrue();
        assertThat(asCommander.note().name()).isEqualTo("Rumour <b>");
        assertThat(own.canConfirm()).isTrue();
        assertThat(own.canDecline()).isTrue();
        assertThat(own.canDebrief()).isFalse();
        assertThat(own.mismatchNote()).isNull();
        assertThat(foreign.canConfirm()).isFalse();
        assertThat(foreign.canDebrief()).isTrue();
        assertThat(foreign.mismatchNote()).contains("Tpi").contains("Delphi Council");

        Operative handled = operative(OWN_ID, "Own", false);
        var asHandler = mapper.detail(frame, report, tiles, Optional.empty(), List.of(handled), HANDLER, "details",
                List.of());

        assertThat(asHandler.canEdit()).isFalse();
        assertThat(asHandler.note()).isNull();
        assertThat(asHandler.team().get(0).canUnregister()).isTrue();
        assertThat(asHandler.team().get(0).canConfirm()).isFalse();
        assertThat(asHandler.team().get(1).canUnregister()).isFalse();
        assertThat(asHandler.team().get(1).debriefVisible()).isFalse();
    }

    @Test
    void aDeclinedOperativeCanNotBeRemovedByItsHandlerAndNeedsNoFurtherDecline() {
        Report report = report(member(OWN_ID, ParticipationStatus.DECLINED));
        var view = mapper.detail(frame, report, List.of(tile(OWN_ID, ParticipationStatus.DECLINED, false)),
                Optional.empty(), List.of(operative(OWN_ID, "Own", false)), HANDLER, "details", List.of());

        assertThat(view.team().get(0).canUnregister()).isFalse();
        assertThat(view.team().get(0).canDecline()).isFalse();
        assertThat(view.registerable()).isEmpty();
    }

    @Test
    void aConfirmedOperativeShowsItsDebriefToItsHandler() {
        Report report = report(member(OWN_ID, ParticipationStatus.CONFIRMED).withDebrief("Held the line.",
                OutcomeLevel.OUTSTANDING));
        var view = mapper.detail(frame, report, List.of(tile(OWN_ID, ParticipationStatus.CONFIRMED, false)),
                Optional.empty(), List.of(operative(OWN_ID, "Own", false)), HANDLER, "details", List.of());

        assertThat(view.team().get(0).debriefVisible()).isTrue();
        assertThat(view.team().get(0).description()).isEqualTo("Held the line.");
        assertThat(view.team().get(0).success()).isEqualTo("Outstanding success");
        assertThat(view.team().get(0).canDebrief()).isFalse();
    }

    @Test
    void onlyActiveOperativesThatAreNotRegisteredYetCanBeRegistered() {
        UUID retired = UUID.fromString("55555555-5555-4555-8555-555555555555");
        Report report = report(member(FOREIGN_ID, ParticipationStatus.TENTATIVE));
        var view = mapper.detail(frame, report, List.of(), Optional.empty(), List.of(
                operative(OWN_ID, "Own", false), operative(retired, "Gone", true),
                operative(FOREIGN_ID, "Taken", false)), HANDLER, "details", List.of());

        assertThat(view.registerable()).extracting(Option::label).containsExactly("Own");
    }

    @Test
    void aDeletedReportOffersNoTeamActionsAndShowsTheDeletionTime() {
        Report deleted = report(member(OWN_ID, ParticipationStatus.TENTATIVE)).delete(java.time.Clock.fixed(
                NOW.toInstant(), java.time.ZoneOffset.UTC));
        var view = mapper.detail(frame, deleted, List.of(tile(OWN_ID, ParticipationStatus.TENTATIVE, false)),
                Optional.empty(), List.of(operative(FOREIGN_ID, "Free", false)), ORGA, "details", List.of());

        assertThat(view.deleted()).isNotNull();
        assertThat(view.canEdit()).isTrue();
        assertThat(view.registerable()).isEmpty();
        assertThat(view.team().get(0).canConfirm()).isFalse();
        assertThat(view.team().get(0).canDecline()).isFalse();
        assertThat(view.team().get(0).canUnregister()).isFalse();
    }

    @Test
    void everySuccessStateHasItsOwnBadge() {
        for (OutcomeLevel success : OutcomeLevel.values()) {
            var view = mapper.detail(frame, report().toBuilder().success(success).build(), List.of(),
                    Optional.empty(), List.of(), ORGA, "details", List.of());
            assertThat(view.successClass()).startsWith("text-bg-");
        }
        assertThat(mapper.detail(frame, report().toBuilder().success(OutcomeLevel.FAILED).build(), List.of(),
                Optional.empty(), List.of(), ORGA, "details", List.of()).successClass()).isEqualTo("text-bg-danger");
    }

    @Test
    void theCreateFormStartsWithTheDefaultsOfTheFactionOfTheSession() {
        NoteToOperatives note = ReportsWebFixtures.note();
        var view = mapper.form(frame, null, null, List.of(note), COMMANDER, "Cora Commander", List.of());

        assertThat(view.create()).isTrue();
        assertThat(view.action()).isEqualTo("/ctx/reports/new");
        assertThat(view.commander()).isEqualTo("Cora Commander");
        assertThat(view.commanderUrl()).isEqualTo("/ctx/user-profile/" + COMMANDER_ID + "?tab=briefings");
        // A new report belongs to the faction of the session; the form shows it as text (ADR-043).
        assertThat(view.faction()).isEqualTo(ReportsWebFixtures.factions().labels(t).apply(HOME));
        assertThat(view.notes()).extracting(Option::value).containsExactly("", NOTE_ID.toString());
        assertThat(view.notes().get(0).selected()).isTrue();
        assertThat(view.successes()).filteredOn(Option::selected).extracting(Option::value).containsExactly("SUCCESS");
        assertThat(view.historyEntry()).isEqualTo("Created entry");
        assertThat(view.historyUrl()).isNull();
    }

    @Test
    void theEditFormShowsTheStoredReportAndTheSubmittedValuesWinAfterAnError() {
        NoteToOperatives note = ReportsWebFixtures.note();
        Report stored = report();

        var fresh = mapper.form(frame, stored, null, List.of(note), ORGA, null, List.of());
        assertThat(fresh.create()).isFalse();
        assertThat(fresh.notes().get(1).selected()).isTrue();
        assertThat(fresh.successes()).filteredOn(Option::selected).extracting(Option::value).containsExactly("GOOD");
        assertThat(fresh.historyEntry()).isEqualTo("Modified entry");
        assertThat(fresh.historyUrl()).isEqualTo("/ctx/reports/" + REPORT_ID + "/history");
        assertThat(fresh.commander()).isEqualTo("commander");
        assertThat(fresh.commanderUrl()).isEqualTo("/ctx/user-profile/" + COMMANDER_ID + "?tab=briefings");
        // A stored report of the organisation has no commander; one whose profile has no name shows a dash.
        var organisation = mapper.form(frame, stored.toBuilder().commander(null).commanderName(null).build(), null,
                List.of(note), ORGA, null, List.of());
        assertThat(organisation.commander()).isNull();
        assertThat(organisation.commanderUrl()).isNull();
        assertThat(mapper.form(frame, stored.toBuilder().commanderName(null).build(), null, List.of(note), ORGA,
                null, List.of()).commander()).isEqualTo(t.text("operative.none"));

        var again = mapper.form(frame, stored.toBuilder().version(null).note(null).build(),
                new ReportFormInput("Typed", OTHER, " ", "2026-12-02T10:00", "FAILED", "My entry", null),
                List.of(note), ORGA, null, List.of("Oops"));
        assertThat(again.name()).isEqualTo("Typed");
        assertThat(again.historyEntry()).isEqualTo("My entry");
        // The faction of a stored report never changes, so a submitted faction is not shown again.
        assertThat(again.faction()).isEqualTo(ReportsWebFixtures.factions().labels(t).apply(HOME));
        assertThat(again.notes().get(0).selected()).isTrue();
        assertThat(again.errors()).containsExactly("Oops");

        var noNote = mapper.form(frame, stored.toBuilder().note(null).build(), null, List.of(), ORGA, null, List.of());
        assertThat(noNote.notes()).hasSize(1);
        assertThat(mapper.form(frame, null, new ReportFormInput("x", HOME, null, "", "SUCCESS", null, null),
                List.of(), ORGA, "Orga", List.of()).notes().get(0).selected()).isTrue();
    }

    @Test
    void successStatesAreReadByName() {
        assertThat(ReportViewMapper.successOf("GOOD")).isEqualTo(OutcomeLevel.GOOD);
        assertThat(ReportViewMapper.successOf("great")).isNull();
        assertThat(ReportViewMapper.successOf(null)).isNull();
        assertThat(mapper.defaults(HOME).success()).isEqualTo("SUCCESS");
        assertThat(OffsetDateTime.now()).isNotNull();
    }

    @Test
    void aMaskedCommanderHasNoLinkAndNoName() {
        var view = mapper.detail(frame, report().toBuilder().commander(null).build(), List.of(), Optional.empty(),
                List.of(), ORGA, "details", List.of());

        assertThat(view.commander()).isNull();
        assertThat(view.commanderUrl()).isNull();
        assertThat(ReportViewMapper.commanderUrl(frame, null)).isNull();
        assertThat(ReportViewMapper.commanderUrl(frame, COMMANDER_ID)).isEqualTo("/ctx/user-profile/" + COMMANDER_ID + "?tab=briefings");
    }

    @Test
    void theRegistrationPageSplitsTheOwnOperativesByWhetherTheyCanBeRegistered() {
        var found = new de.paladinsinn.torg.dcis.application.port.in.RegistrationView(
                de.paladinsinn.torg.dcis.application.port.in.ActivityType.REPORT, REPORT_ID, "Raid", HOME, NOW, null,
                null, null);

        var view = mapper.registration(frame, found, List.of(operative(OWN_ID, "Own", false),
                operative(FOREIGN_ID, "Taken", false)), java.util.Set.of(OWN_ID), java.util.Set.of(), List.of("Oops"));

        assertThat(view.registerable()).extracting(Option::label).containsExactly("Own");
        assertThat(view.other()).extracting(Option::label).containsExactly("Taken");
        assertThat(view.teamUrl()).isEqualTo("/ctx/reports/" + REPORT_ID + "/team");
        assertThat(view.errors()).containsExactly("Oops");
        assertThat(view.faction()).isEqualTo("Delphi Council");
        assertThat(view.commander()).isNull();
        assertThat(view.commanderUrl()).isNull();
        assertThat(view.awaiting()).isEmpty();
    }

    @Test
    void theRegistrationPageOffersTheConsentForTheRegistrationsThatWaitForTheOwner() {
        var found = new de.paladinsinn.torg.dcis.application.port.in.RegistrationView(
                de.paladinsinn.torg.dcis.application.port.in.ActivityType.REPORT, REPORT_ID, "Raid", HOME, NOW, null,
                null, null);
        Operative home = operative(OWN_ID, "Own", false);
        Operative other = operative(FOREIGN_ID, "Foreign", false).toBuilder().faction(OTHER).build();

        var view = mapper.registration(frame, found, List.of(home, other), java.util.Set.of(),
                java.util.Set.of(OWN_ID, FOREIGN_ID), List.of());

        assertThat(view.awaiting()).extracting(ReportRegistrationView.Awaiting::value,
                        ReportRegistrationView.Awaiting::label, ReportRegistrationView.Awaiting::needsAcknowledgement)
                .containsExactly(tuple(OWN_ID.toString(), "Own", false), tuple(FOREIGN_ID.toString(), "Foreign", true));
    }

    @Test
    void theRegistrationPageNamesAVisibleCommanderByTheProfile() {
        var named = new de.paladinsinn.torg.dcis.application.port.in.RegistrationView(
                de.paladinsinn.torg.dcis.application.port.in.ActivityType.REPORT, REPORT_ID, "Raid", HOME, NOW, null,
                new ProfileName(COMMANDER_ID, "Test Commander"), null);
        var unnamed = new de.paladinsinn.torg.dcis.application.port.in.RegistrationView(
                de.paladinsinn.torg.dcis.application.port.in.ActivityType.REPORT, REPORT_ID, "Raid", HOME, NOW, null,
                new ProfileName(COMMANDER_ID, null), null);

        var view = mapper.registration(frame, named, List.of(), java.util.Set.of(), java.util.Set.of(), List.of());
        var dash = mapper.registration(frame, unnamed, List.of(), java.util.Set.of(), java.util.Set.of(), List.of());

        assertThat(view.commander()).isEqualTo("Test Commander");
        assertThat(view.commanderUrl()).isEqualTo("/ctx/user-profile/" + COMMANDER_ID + "?tab=briefings");
        assertThat(dash.commander()).isEqualTo(t.text("operative.none"));
        assertThat(dash.commanderUrl()).isEqualTo("/ctx/user-profile/" + COMMANDER_ID + "?tab=briefings");
    }

    @Test
    void aCommanderListsDeletedReportsAndRestoresOnlyHisOwn() {
        Report mine = report().delete(java.time.Clock.fixed(NOW.toInstant(), java.time.ZoneOffset.UTC));
        Report foreign = mine.toBuilder().commander(ORGA_ID).build();

        var view = mapper.list(frame, new ReportFilter(null, null, null, true), List.of(), COMMANDER,
                new Page<>(List.of(mine, foreign, report()), 0, 12, 3));

        assertThat(view.mayIncludeDeleted()).isTrue();
        assertThat(view.mayFilterCommander()).isFalse();
        assertThat(view.tiles()).extracting(entry -> entry.canRestore()).containsExactly(true, false, false);
    }

    @Test
    void aMiddlePageWithoutFilterLinksPlainNeighbours() {
        var view = mapper.list(frame, ReportFilter.all(), List.of(), ORGA, new Page<>(List.of(report()), 1, 12, 30));
        var notes = new NoteViewMapper(t, ReportsWebFixtures.factions(), ReportsWebFixtures.properties(),
                ReportsWebFixtures.history());

        assertThat(view.paging().previousUrl()).isEqualTo("/ctx/reports?page=1");
        assertThat(view.paging().nextUrl()).isEqualTo("/ctx/reports?page=3");
        assertThat(notes.list(frame, de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesFilter.all(), ORGA,
                new Page<>(List.of(), 1, 12, 30)).paging().previousUrl()).isEqualTo("/ctx/notes-to-operatives?page=1");
    }

    @Test
    void anOrgaRemovesNoDeclinedReportRegistrationButTheCommanderDoes() {
        Report report = report(member(OWN_ID, ParticipationStatus.DECLINED),
                member(FOREIGN_ID, ParticipationStatus.TENTATIVE));
        List<ParticipantTile> tiles = List.of(tile(OWN_ID, ParticipationStatus.DECLINED, false),
                tile(FOREIGN_ID, ParticipationStatus.TENTATIVE, false));

        var byOrga = mapper.detail(frame, report, tiles, Optional.empty(), List.of(), ORGA, "team", List.of()).team();
        var byCommander = mapper.detail(frame, report, tiles, Optional.empty(), List.of(), COMMANDER, "team",
                List.of()).team();

        assertThat(byOrga).extracting(TeamMemberView::canUnregister).containsExactly(false, true);
        assertThat(byCommander).extracting(TeamMemberView::canUnregister).containsExactly(true, true);
    }

    @Test
    void theOtherSideOfAReportRegistrationSeesTheConfirmation() {
        Report byCommander = report(OperativeReportDebrief.registered(OWN_ID, false, true));
        Report byOwner = report(OperativeReportDebrief.registered(OWN_ID, true, false));
        List<ParticipantTile> tiles = List.of(tile(OWN_ID, ParticipationStatus.TENTATIVE, false));
        List<Operative> mine = List.of(operative(OWN_ID, "Own", false));

        var ownerOfCommanderRegistration = mapper.detail(frame, byCommander, tiles, Optional.empty(), mine, HANDLER,
                "details", List.of()).team().get(0);
        var commanderOfOwnRegistration = mapper.detail(frame, byCommander, tiles, Optional.empty(), List.of(),
                COMMANDER, "team", List.of()).team().get(0);
        var ownerOfOwnRegistration = mapper.detail(frame, byOwner, tiles, Optional.empty(), mine, HANDLER,
                "details", List.of()).team().get(0);
        var orga = mapper.detail(frame, byOwner, tiles, Optional.empty(), List.of(), ORGA, "team", List.of())
                .team().get(0);

        assertThat(ownerOfCommanderRegistration.canConfirm()).isTrue();
        assertThat(ownerOfCommanderRegistration.canDecline()).isTrue();
        assertThat(commanderOfOwnRegistration.canConfirm()).isFalse();
        assertThat(commanderOfOwnRegistration.canDecline()).isTrue();
        assertThat(ownerOfOwnRegistration.canConfirm()).isFalse();
        assertThat(ownerOfOwnRegistration.canDecline()).isFalse();
        assertThat(orga.canConfirm()).isFalse();
        assertThat(orga.canDecline()).isFalse();
    }

    @Test
    void aDeclinedRegistrationOfAnotherFactionCanBeConfirmedByTheCommanderOnly() {
        Report report = report(member(OWN_ID, ParticipationStatus.DECLINED));
        List<ParticipantTile> tiles = List.of(tile(OWN_ID, ParticipationStatus.DECLINED, true));

        assertThat(mapper.detail(frame, report, tiles, Optional.empty(), List.of(), COMMANDER, "team", List.of())
                .team().get(0).canConfirm()).isTrue();
        assertThat(mapper.detail(frame, report, tiles, Optional.empty(), List.of(), ORGA, "team", List.of())
                .team().get(0).canConfirm()).isFalse();
    }

    @Test
    void theReportTileAndTheFormsShowTheTitleImage() {
        var withImage = report().toBuilder().imageUrl("https://example.org/r.png").build();

        assertThat(mapper.tile(frame, withImage).imageSrc()).isEqualTo("https://example.org/r.png");
        assertThat(mapper.tile(frame, report()).imageSrc()).isNull();
        var form = mapper.form(frame, withImage, null, List.of(), ORGA, null, List.of());
        assertThat(form.imageUrl()).isEqualTo("https://example.org/r.png");
        assertThat(form.imageSrc()).isEqualTo("https://example.org/r.png");
        assertThat(mapper.form(frame, null, null, List.of(), COMMANDER, "Cora", List.of()).imageSrc()).isNull();
    }
    @Test
    void theReportListAndTheReportsOfANoteShowTheImageOfTheLookup() {
        Report report = report();
        when(images.reportImages(List.of(report.getId()))).thenReturn(Map.of(report.getId(), "/images/note"));
        var page = new Page<>(List.of(report), 0, 12, 1);

        assertThat(mapper.list(frame, ReportFilter.all(), List.of(), HANDLER, page).tiles())
                .extracting(entry -> entry.tile().imageSrc()).containsExactly("/ctx/images/note");
        assertThat(mapper.noteReports(frame, "/u", false, HANDLER, page).tiles())
                .extracting(entry -> entry.tile().imageSrc()).containsExactly("/ctx/images/note");
    }

}
