/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.application.port.in.TileImageQuery;
import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.Activity;
import de.paladinsinn.torg.dcis.application.port.in.ActivityType;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.application.port.in.ProfileName;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeDebrief;
import de.paladinsinn.torg.dcis.domain.model.OperativeParticipant;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.ActivityListView;
import de.paladinsinn.torg.dcis.web.model.ActivityView;
import de.paladinsinn.torg.dcis.web.model.CalendarSectionView;
import de.paladinsinn.torg.dcis.web.model.MissionBriefingsView;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.BriefingDetailView;
import de.paladinsinn.torg.dcis.web.model.BriefingFormInput;
import de.paladinsinn.torg.dcis.web.model.BriefingFormView;
import de.paladinsinn.torg.dcis.web.model.BriefingListView;
import de.paladinsinn.torg.dcis.web.model.BriefingTileView;
import de.paladinsinn.torg.dcis.web.model.CalendarView;
import de.paladinsinn.torg.dcis.web.model.DebriefDetailView;
import de.paladinsinn.torg.dcis.web.model.DebriefFormInput;
import de.paladinsinn.torg.dcis.web.model.DebriefFormView;
import de.paladinsinn.torg.dcis.web.model.DebriefListView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.Link;
import de.paladinsinn.torg.dcis.web.model.MissionDetailView;
import de.paladinsinn.torg.dcis.web.model.MissionFormInput;
import de.paladinsinn.torg.dcis.web.model.MissionFormView;
import de.paladinsinn.torg.dcis.web.model.MissionListView;
import de.paladinsinn.torg.dcis.web.model.MissionTileView;
import de.paladinsinn.torg.dcis.web.model.Option;
import de.paladinsinn.torg.dcis.web.model.Paging;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The view models of the pages of missions, briefings, debriefs, and the activities: paging, visibility flags of the
 * reader, the forms with stored or submitted values, and the calendar.
 */
class BriefingViewMapperTest {
    private static final UUID MISSION_ID = UUID.fromString("a3f10000-0000-4000-8000-0000000000a1");
    private static final UUID BRIEFING_ID = UUID.fromString("a3f10000-0000-4000-8000-0000000000b1");
    private static final UUID DEBRIEF_ID = UUID.fromString("a3f10000-0000-4000-8000-0000000000c1");
    private static final UUID ALPHA = UUID.fromString("a3f10000-0000-4000-8000-0000000000d1");
    private static final UUID BRAVO = UUID.fromString("a3f10000-0000-4000-8000-0000000000d2");
    private static final UUID CHARLIE = UUID.fromString("a3f10000-0000-4000-8000-0000000000d3");
    private static final UUID DELTA = UUID.fromString("a3f10000-0000-4000-8000-0000000000d4");
    private static final UUID ECHO = UUID.fromString("a3f10000-0000-4000-8000-0000000000d5");
    /** The id of the user profile of the commander {@code cmd}. */
    private static final UUID CMD = UUID.fromString("90000000-0000-4000-8000-000000000003");
    private static final OffsetDateTime START = OffsetDateTime.of(2026, 3, 14, 18, 30, 0, 0, ZoneOffset.UTC);

    private static final OperativeCaller ANONYMOUS = OperativeCaller.anonymous();
    private static final OperativeCaller ORGA = new OperativeCaller("orga", Set.of("ORGA"));
    private static final OperativeCaller JUDGE = new OperativeCaller("judge", Set.of("JUDGE"));
    private static final OperativeCaller COMMANDER = new OperativeCaller("cmd", Set.of("COMMANDER"), CMD);
    private static final OperativeCaller PLAYER = new OperativeCaller("player", Set.of("PLAYER"));

    private final MessageLocalizer t = TestLocalizer.create();
    private final HistoryQuery history = mock(HistoryQuery.class);
    private final CatalogReferencePort catalog = new CatalogReferencePort() {
        @Override
        public List<String> factions() {
            return List.of("delphi-council", "invented-order");
        }

        @Override
        public List<String> cosms() {
            return List.of("core-earth");
        }

        @Override
        public Map<String, UUID> cosmIds() {
            return Map.of();
        }
    };
    private final TorgI18nProperties properties = new TorgI18nProperties();
    private BriefingViewMapper mapper;
    private Frame frame;

    /** A timestamp as the pages show a day: the date only, in the zone of the user (UTC here). */
    private static String day(final OffsetDateTime value) {
        return java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)
                .withLocale(Locale.UK).format(value.atZoneSameInstant(ZoneOffset.UTC));
    }

    private final TileImageQuery images = mock(TileImageQuery.class);
    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        when(history.defaultText(any(), any())).thenAnswer(call -> call.getArgument(0) + "/" + call.getArgument(1));
        mapper = new BriefingViewMapper(t, new Factions(catalog, "delphi-council"), history, new FormDates(properties),
                new TileViewMapper(t), images);
        frame = new Frame(t, "/ctx", "delphi-council", new Brand("DCIS", null), List.of(), List.of(), true, false,
                "user", null, "/ctx/briefings", List.of());
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    // ---- fixtures ----

    private static Mission.MissionBuilder mission() {
        return Mission.builder().id(MISSION_ID).version(3).name("Invented Mission").description("Invented text.")
                .faction("delphi-council").start(START).published(true).driveThruUrl("https://example.org/m")
                .successCriteria("S").goodSuccessCriteria("G").outstandingSuccessCriteria("O");
    }

    /** The detail page for a reader who owns exactly the given operatives that may still register. */
    private BriefingDetailView detail(final Frame frame, final Briefing briefing, final String missionName,
                                      final List<ParticipantTile> team, final List<Operative> mine,
                                      final List<Operative> addable, final Optional<Debrief> debrief,
                                      final OperativeCaller caller, final List<String> errors) {
        return mapper.briefingDetail(frame, briefing, missionName, team, mine,
                mine.stream().map(Operative::getId).collect(java.util.stream.Collectors.toSet()), addable, debrief,
                caller, errors);
    }

    private static Briefing.BriefingBuilder briefing() {
        return Briefing.builder().id(BRIEFING_ID).version(2).mission(MISSION_ID).faction("delphi-council")
                .commander(CMD).commanderName("cmd").date(START).location("Invented Place");
    }

    private static ParticipantTile tile(final UUID id, final String name, final ParticipationStatus status,
                                        final boolean cross) {
        return new ParticipantTile(id, name, "delphi-council", "core-earth", "Tester", null, ClearanceLevel.ALPHA,
                status, cross, false);
    }

    private static Operative operative(final UUID id, final String name, final boolean retired) {
        return Operative.builder().id(id).name(name).deleted(retired ? START : null).build();
    }

    private static <T> Page<T> page(final List<T> content, final int page, final long total) {
        return new Page<>(content, page, BriefingViewMapper.PAGE_SIZE, total);
    }

    // ---- shared ----

    @Test
    void thePagingLinksPreviousAndNextPages() {
        Paging first = mapper.paging(page(List.of(), 0, 60), number -> "p" + number);
        assertThat(first).isEqualTo(new Paging(1, 3, 60, null, null, "p2", "p3",
                Map.of(1, "p1", 2, "p2", 3, "p3")));

        Paging middle = mapper.paging(page(List.of(), 1, 60), number -> "p" + number);
        assertThat(middle).isEqualTo(new Paging(2, 3, 60, "p1", "p1", "p3", "p3",
                Map.of(1, "p1", 2, "p2", 3, "p3")));

        Paging last = mapper.paging(page(List.of(), 2, 60), number -> "p" + number);
        assertThat(last).isEqualTo(new Paging(3, 3, 60, "p1", "p2", null, null,
                Map.of(1, "p1", 2, "p2", 3, "p3")));

        Paging empty = mapper.paging(page(List.of(), 0, 0), number -> "p" + number);
        assertThat(empty).isEqualTo(new Paging(1, 1, 0, null, null, null, null, Map.of(1, "p1")));
    }

    @Test
    void thePageUrlKeepsExtraParametersAndTheDeletedFlag() {
        assertThat(BriefingViewMapper.pageUrl("/ctx/briefings", false, Map.of(), 2))
                .isEqualTo("/ctx/briefings?page=2");

        Map<String, String> extra = new LinkedHashMap<>();
        extra.put("q", "a b");
        extra.put("skipped", null);
        extra.put("mine", "true");
        assertThat(BriefingViewMapper.pageUrl("/ctx/briefings", true, extra, 3))
                .isEqualTo("/ctx/briefings?q=a%20b&mine=true&includeDeleted=true&page=3");
    }

    // ---- missions ----

    @Test
    void theMissionListShowsRowsAndPagesWithTheSearchText() {
        Mission deleted = mission().id(UUID.randomUUID()).deleted(START).published(false).build();
        Page<Mission> found = page(List.of(mission().build(), deleted), 0, 30);

        MissionListView view = mapper.missionList(frame, "inv", true, found, ORGA);

        assertThat(view.frame()).isSameAs(frame);
        assertThat(view.q()).isEqualTo("inv");
        assertThat(view.includeDeleted()).isTrue();
        assertThat(view.mayIncludeDeleted()).isTrue();
        assertThat(view.canCreate()).isTrue();
        assertThat(view.rows()).containsExactly(
                new MissionTileView("/ctx/missions/" + MISSION_ID, "Invented Mission", null, day(START), true,
                        t.label("faction", "delphi-council"), false, null),
                new MissionTileView("/ctx/missions/" + deleted.getId(), "Invented Mission", null, day(START), false,
                        t.label("faction", "delphi-council"), true, null));
        assertThat(view.paging().nextUrl()).isEqualTo("/ctx/missions?q=inv&includeDeleted=true&page=2");
        assertThat(view.paging().previousUrl()).isNull();
    }

    @Test
    void theMissionListWithoutSearchTextAndForAPlayer() {
        MissionListView view = mapper.missionList(frame, null, false, page(List.of(), 0, 30), PLAYER);

        assertThat(view.mayIncludeDeleted()).isFalse();
        assertThat(view.canCreate()).isFalse();
        assertThat(view.rows()).isEmpty();
        assertThat(view.paging().nextUrl()).isEqualTo("/ctx/missions?page=2");
    }

    @Test
    void theMissionDetailOffersAssignmentToPrivilegedCallers() {
        List<String> errors = List.of("error");
        MissionDetailView view = mapper.missionDetail(frame, mission().build(), ORGA, List.of(), List.of(), List.of(),
                errors);

        assertThat(view.frame()).isSameAs(frame);
        assertThat(view.id()).isEqualTo(MISSION_ID.toString());
        assertThat(view.name()).isEqualTo("Invented Mission");
        assertThat(view.description()).isEqualTo("Invented text.");
        assertThat(view.start()).isEqualTo(day(START));
        assertThat(view.end()).isEqualTo(day(START.plus(Mission.DEFAULT_PERIOD)));
        assertThat(view.period()).isEqualTo("P3M");
        assertThat(view.published()).isTrue();
        assertThat(view.driveThruUrl()).isEqualTo("https://example.org/m");
        assertThat(view.successCriteria()).isEqualTo("S");
        assertThat(view.goodSuccessCriteria()).isEqualTo("G");
        assertThat(view.outstandingSuccessCriteria()).isEqualTo("O");
        assertThat(view.factions()).isEqualTo(t.label("faction", "delphi-council"));
        assertThat(view.deleted()).isFalse();
        assertThat(view.canEdit()).isTrue();
        assertThat(view.canAssign()).isTrue();
        assertThat(view.canCreateBriefing()).isTrue();
        assertThat(view.signedIn()).isTrue();
        assertThat(view.assignableFactions()).containsExactly(
                new Option("invented-order", t.label("faction", "invented-order"), false));
        assertThat(view.errors()).isSameAs(errors);
        assertThat(view.url()).isEqualTo("/ctx/missions/" + MISSION_ID);
    }

    @Test
    void theMissionDetailHidesActionsFromPlayersAndAnonymousReaders() {
        Mission plain = mission().driveThruUrl("http://example.org/m").period(null).build();

        MissionDetailView player = mapper.missionDetail(frame, plain, PLAYER, List.of(), List.of(), List.of(),
                List.of());
        assertThat(player.driveThruUrl()).isNull();
        assertThat(player.period()).isNull();
        assertThat(player.end()).isEmpty();
        assertThat(player.canEdit()).isFalse();
        assertThat(player.canAssign()).isFalse();
        assertThat(player.assignableFactions()).isEmpty();
        assertThat(player.canCreateBriefing()).isFalse();
        assertThat(player.signedIn()).isTrue();

        MissionDetailView anonymous = mapper.missionDetail(frame, mission().driveThruUrl(null).build(), ANONYMOUS,
                List.of(), List.of(), List.of(), List.of());
        assertThat(anonymous.driveThruUrl()).isNull();
        assertThat(anonymous.signedIn()).isFalse();
    }

    @Test
    void aMissionWithoutFactionOrADeletedOneAllowsNoBriefingAndNoAssignment() {
        Mission without = mission().clearFactions().build();
        assertThat(mapper.missionDetail(frame, without, COMMANDER, List.of(), List.of(), List.of(), List.of())
                .canCreateBriefing()).isFalse();
        assertThat(mapper.missionDetail(frame, mission().build(), COMMANDER, List.of(), List.of(), List.of(),
                List.of()).canCreateBriefing()).isTrue();

        MissionDetailView deleted = mapper.missionDetail(frame, mission().deleted(START).build(), ORGA, List.of(),
                List.of(), List.of(), List.of());
        assertThat(deleted.deleted()).isTrue();
        assertThat(deleted.canAssign()).isFalse();
        assertThat(deleted.assignableFactions()).isEmpty();
        assertThat(deleted.canCreateBriefing()).isFalse();
    }

    @Test
    void theMissionCreateFormStartsWithTheDraftAndTheDefaultHistory() {
        Mission draft = Mission.builder().build();

        MissionFormView view = mapper.missionForm(frame, draft, true, null, ORGA, List.of());

        assertThat(view.create()).isTrue();
        assertThat(view.action()).isEqualTo("/ctx/missions/new");
        assertThat(view.cancelUrl()).isEqualTo("/ctx/missions");
        assertThat(view.id()).isNull();
        assertThat(view.name()).isNull();
        assertThat(view.start()).isEmpty();
        assertThat(view.period()).extracting(MissionFormView.PeriodPicker::months,
                MissionFormView.PeriodPicker::weeks, MissionFormView.PeriodPicker::days).containsExactly("3", "0", "0");
        assertThat(view.published()).isFalse();
        assertThat(view.canAssignFactions()).isTrue();
        assertThat(view.factions()).extracting(Option::value, Option::selected)
                .containsExactly(tuple("delphi-council", false), tuple("invented-order", false));
        assertThat(view.historyEntry()).isEqualTo("MISSION/CREATED");
        assertThat(view.historyUrl()).isNull();
        assertThat(view.errors()).isEmpty();
    }

    @Test
    void theMissionEditFormShowsTheStoredValues() {
        MissionFormView view = mapper.missionForm(frame, mission().period(null).build(), false, null, PLAYER,
                List.of("error"));

        assertThat(view.create()).isFalse();
        assertThat(view.action()).isEqualTo("/ctx/missions/" + MISSION_ID + "/edit");
        assertThat(view.cancelUrl()).isEqualTo("/ctx/missions/" + MISSION_ID);
        assertThat(view.id()).isEqualTo(MISSION_ID.toString());
        assertThat(view.name()).isEqualTo("Invented Mission");
        assertThat(view.description()).isEqualTo("Invented text.");
        assertThat(view.start()).isEqualTo("2026-03-14");
        assertThat(view.period()).extracting(MissionFormView.PeriodPicker::months,
                MissionFormView.PeriodPicker::weeks, MissionFormView.PeriodPicker::days).containsExactly("", "", "");
        assertThat(view.published()).isTrue();
        assertThat(view.driveThruUrl()).isEqualTo("https://example.org/m");
        assertThat(view.successCriteria()).isEqualTo("S");
        assertThat(view.goodSuccessCriteria()).isEqualTo("G");
        assertThat(view.outstandingSuccessCriteria()).isEqualTo("O");
        assertThat(view.canAssignFactions()).isFalse();
        assertThat(view.factions()).extracting(Option::value, Option::selected)
                .containsExactly(tuple("delphi-council", true), tuple("invented-order", false));
        assertThat(view.historyEntry()).isEqualTo("MISSION/MODIFIED");
        assertThat(view.historyUrl()).isEqualTo("/ctx/missions/" + MISSION_ID + "/history");
        assertThat(view.errors()).containsExactly("error");
    }

    @Test
    void theMissionFormShowsSubmittedValuesAgain() {
        MissionFormInput input = new MissionFormInput("Changed", "Text", "2026-04-01", null, false, null, "s",
                "g", "o", List.of("invented-order"), "My entry", null, null, null, null, null, "1", "0", "0", null);

        MissionFormView view = mapper.missionForm(frame, mission().build(), false, input, ORGA, List.of());

        assertThat(view.name()).isEqualTo("Changed");
        assertThat(view.shownPublished()).isFalse();
        assertThat(view.shownFactions()).isEmpty();
        MissionFormInput shown = new MissionFormInput("Changed", "Text", "2026-04-01", null, false, null, "s",
                "g", "o", List.of("invented-order"), "My entry", true, List.of("old"), null, null, null, "1", "0", "0",
                null);
        assertThat(mapper.missionForm(frame, mission().build(), false, shown, ORGA, List.of()).shownPublished()).isTrue();
        assertThat(mapper.missionForm(frame, mission().build(), false, shown, ORGA, List.of()).shownFactions())
                .containsExactly("old");
        assertThat(view.start()).isEqualTo("2026-04-01");
        assertThat(view.period()).extracting(MissionFormView.PeriodPicker::months,
                MissionFormView.PeriodPicker::weeks, MissionFormView.PeriodPicker::days).containsExactly("1", "0", "0");
        assertThat(view.published()).isFalse();
        assertThat(view.factions()).extracting(Option::value, Option::selected)
                .containsExactly(tuple("delphi-council", false), tuple("invented-order", true));
        assertThat(view.historyEntry()).isEqualTo("My entry");

        MissionFormInput withoutFactions = new MissionFormInput("Changed", null, null, null, false, null, null, null,
                null, null, null);
        assertThat(mapper.missionForm(frame, mission().build(), true, withoutFactions, ORGA, List.of()).factions())
                .extracting(Option::selected).containsExactly(false, false);
    }

    // ---- briefings ----

    @Test
    void theBriefingListShowsTilesAndPagesWithTheMineFilter() {
        Briefing known = briefing().build();
        Briefing unknown = briefing().id(UUID.randomUUID()).mission(UUID.randomUUID()).commander(null).build();

        BriefingListView mine = mapper.briefingList(frame, true, false, COMMANDER,
                page(List.of(known, unknown), 0, 30), Map.of(MISSION_ID, "Invented Mission"));

        assertThat(mine.mine()).isTrue();
        assertThat(mine.includeDeleted()).isFalse();
        assertThat(mine.mayIncludeDeleted()).isTrue();
        assertThat(mine.manager()).isFalse();
        assertThat(mine.canCreate()).isTrue();
        assertThat(mine.tiles()).extracting(BriefingTileView::name)
                .containsExactly("Invented Mission", t.text("briefing.mission.unknown"));
        assertThat(mine.paging().nextUrl()).isEqualTo("/ctx/briefings?mine=true&page=2");

        BriefingListView all = mapper.briefingList(frame, false, true, ORGA, page(List.of(), 1, 30), Map.of());
        assertThat(all.mine()).isFalse();
        assertThat(all.mayIncludeDeleted()).isTrue();
        assertThat(all.tiles()).isEmpty();
        assertThat(all.paging().previousUrl()).isEqualTo("/ctx/briefings?includeDeleted=true&page=1");

        assertThat(mapper.briefingList(frame, false, false, PLAYER, page(List.of(), 0, 0), Map.of()).canCreate())
                .isFalse();
    }

    @Test
    void theBriefingTilesKeepTheOrder() {
        Briefing second = briefing().id(UUID.randomUUID()).build();

        List<BriefingTileView> tiles = mapper.briefingTiles(frame, List.of(second, briefing().build()),
                Map.of(MISSION_ID, "Invented Mission"));

        assertThat(tiles).extracting(BriefingTileView::url)
                .containsExactly("/ctx/briefings/" + second.getId(), "/ctx/briefings/" + BRIEFING_ID);
    }

    @Test
    void theBriefingDetailLetsTheCommanderManageEveryone() {
        List<ParticipantTile> team = List.of(
                tile(CHARLIE, "Charlie", ParticipationStatus.CONFIRMED, false),
                tile(ALPHA, "Alpha", ParticipationStatus.TENTATIVE, false),
                tile(BRAVO, "Bravo", ParticipationStatus.DECLINED, true));
        Debrief debrief = Debrief.builder().id(DEBRIEF_ID).briefing(BRIEFING_ID).success(OutcomeLevel.GOOD).build();
        List<String> errors = List.of("error");

        BriefingDetailView view = detail(frame, briefing().build(), "Invented Mission", team,
                List.of(), List.of(), Optional.of(debrief), COMMANDER, errors);

        assertThat(view.frame()).isSameAs(frame);
        assertThat(view.id()).isEqualTo(BRIEFING_ID.toString());
        assertThat(view.missionName()).isEqualTo("Invented Mission");
        assertThat(view.missionUrl()).isEqualTo("/ctx/missions/" + MISSION_ID);
        assertThat(view.faction()).isEqualTo(t.label("faction", "delphi-council"));
        assertThat(view.date()).isEqualTo(t.date(START));
        assertThat(view.location()).isEqualTo("Invented Place");
        assertThat(view.commander()).isEqualTo("cmd");
        assertThat(view.commanderUrl()).isEqualTo("/ctx/user-profile/" + CMD + "?tab=briefings");
        assertThat(view.deleted()).isFalse();
        assertThat(view.canEdit()).isTrue();
        assertThat(view.url()).isEqualTo("/ctx/briefings/" + BRIEFING_ID);
        assertThat(view.errors()).isSameAs(errors);
        assertThat(view.maxOperatives()).isEqualTo(Briefing.DEFAULT_MAX_OPERATIVES);
        assertThat(view.reservedPlaces()).isZero();
        assertThat(view.openPlaces()).isEqualTo(Briefing.DEFAULT_MAX_OPERATIVES);
        assertThat(view.full()).isFalse();
        assertThat(view.addable()).isEmpty();
        assertThat(view.team().stream().map(member -> member.tile().name()).toList())
                .containsExactly("Alpha", "Bravo", "Charlie");
        assertThat(view.team()).extracting(BriefingDetailView.TeamMember::operativeId,
                        BriefingDetailView.TeamMember::canConfirm, BriefingDetailView.TeamMember::needsAcknowledgement,
                        BriefingDetailView.TeamMember::canDecline, BriefingDetailView.TeamMember::canUnregister)
                .containsExactly(
                        tuple(ALPHA.toString(), true, false, true, true),
                        tuple(BRAVO.toString(), true, true, false, true),
                        tuple(CHARLIE.toString(), false, false, true, true));
        assertThat(view.debrief()).isEqualTo(new BriefingDetailView.DebriefSummary("/ctx/debriefs/" + DEBRIEF_ID,
                t.label("success", "good"), false));
        assertThat(view.canDebrief()).isFalse();
    }

    @Test
    void theBriefingDetailShowsThePlacesAndOffersTheAddableOperativesOfALiveBriefingOnly() {
        Briefing full = briefing().maxOperatives(3).reservedPlaces(3).build();
        List<Operative> addable = List.of(operative(ALPHA, "Alpha", false));

        BriefingDetailView view = detail(frame, full, "M", List.of(), List.of(), addable,
                Optional.empty(), COMMANDER, List.of());
        BriefingDetailView deleted = detail(frame, full.toBuilder().deleted(START).build(), "M",
                List.of(), List.of(), addable, Optional.empty(), COMMANDER, List.of());

        assertThat(view.maxOperatives()).isEqualTo(3);
        assertThat(view.reservedPlaces()).isEqualTo(3);
        assertThat(view.openPlaces()).isZero();
        assertThat(view.full()).isTrue();
        assertThat(view.addable()).extracting(Option::value, Option::label)
                .containsExactly(tuple(ALPHA.toString(), "Alpha"));
        assertThat(deleted.addable()).isEmpty();
    }

    @Test
    void anOrgaWhoIsNoCommanderConfirmsNothingAndAJudgeConfirmsAlsoForeignOperatives() {
        List<ParticipantTile> team = List.of(
                tile(ALPHA, "Alpha", ParticipationStatus.TENTATIVE, false),
                tile(BRAVO, "Bravo", ParticipationStatus.TENTATIVE, true));

        BriefingDetailView view = detail(frame, briefing().build(), "Invented Mission", team,
                List.of(), List.of(), Optional.empty(), ORGA, List.of());
        BriefingDetailView byJudge = detail(frame, briefing().build(), "Invented Mission", team,
                List.of(), List.of(), Optional.empty(), JUDGE, List.of());

        assertThat(view.canEdit()).isTrue();
        assertThat(view.team()).extracting(BriefingDetailView.TeamMember::canConfirm,
                BriefingDetailView.TeamMember::canDecline).containsExactly(tuple(false, false), tuple(false, false));
        assertThat(view.debrief()).isNull();
        assertThat(view.canDebrief()).isTrue();
        assertThat(byJudge.team()).extracting(BriefingDetailView.TeamMember::canConfirm,
                        BriefingDetailView.TeamMember::needsAcknowledgement)
                .containsExactly(tuple(true, false), tuple(true, true));
    }

    @Test
    void theTeamShowsThePersonalRatingsThatTheDebriefCarries() {
        Briefing briefing = briefing().participant(OperativeParticipant.builder().operative(ALPHA)
                        .status(ParticipationStatus.CONFIRMED).build())
                .participant(OperativeParticipant.builder().operative(BRAVO).status(ParticipationStatus.CONFIRMED)
                        .build()).build();
        List<ParticipantTile> team = List.of(tile(ALPHA, "Alpha", ParticipationStatus.CONFIRMED, false),
                tile(BRAVO, "Bravo", ParticipationStatus.CONFIRMED, false));
        // The service returns only the entries that the reader may see: here the one of Alpha.
        Debrief debrief = Debrief.builder().id(DEBRIEF_ID).briefing(BRIEFING_ID).success(OutcomeLevel.SUCCESS)
                .operativeDebrief(OperativeDebrief.builder().operative(ALPHA).success(OutcomeLevel.FAILED)
                        .description("SYN rating").build())
                .build();

        BriefingDetailView view = detail(frame, briefing, "M", team, List.of(), List.of(), Optional.of(debrief),
                PLAYER, List.of());

        assertThat(view.team()).extracting(BriefingDetailView.TeamMember::success,
                        BriefingDetailView.TeamMember::successText)
                .containsExactly(tuple(t.label("success", "failed"), "SYN rating"), tuple(null, null));
        assertThat(detail(frame, briefing, "M", team, List.of(), List.of(), Optional.empty(), PLAYER, List.of())
                .team()).extracting(BriefingDetailView.TeamMember::successText).containsOnlyNulls();
    }

    @Test
    void theOwnerOfARegisteredOperativeIsTheOwnerSideEvenWithoutChoicesToRegister() {
        Briefing briefing = briefing().participant(OperativeParticipant.registered(ALPHA, false, true)).build();
        List<ParticipantTile> team = List.of(tile(ALPHA, "Alpha", ParticipationStatus.TENTATIVE, false));

        BriefingDetailView view = mapper.briefingDetail(frame, briefing, "M", team, List.of(), Set.of(ALPHA),
                List.of(), Optional.empty(), PLAYER, List.of());

        assertThat(view.team()).extracting(BriefingDetailView.TeamMember::canConfirm,
                        BriefingDetailView.TeamMember::canDecline, BriefingDetailView.TeamMember::canUnregister)
                .containsExactly(tuple(true, true, true));
        assertThat(view.myOperatives()).isEmpty();
    }

    @Test
    void thePickerShowsTheOwnFactionFirstAndTheOtherFactionsInGroups() {
        Operative own = operative(ALPHA, "Alpha", false).toBuilder().faction("delphi-council").build();
        Operative guest = operative(BRAVO, "Bravo", false).toBuilder().faction("tpi").build();
        Operative second = operative(CHARLIE, "Charlie", false).toBuilder().faction("tpi").build();

        BriefingDetailView view = detail(frame, briefing().build(), "M", List.of(), List.of(),
                List.of(own, guest, second), Optional.empty(), COMMANDER, List.of());
        BriefingDetailView deleted = detail(frame, briefing().deleted(START).build(), "M", List.of(), List.of(),
                List.of(own, guest), Optional.empty(), COMMANDER, List.of());

        assertThat(view.addable()).extracting(Option::label).containsExactly("Alpha");
        assertThat(view.addableOtherFactions()).singleElement().satisfies(group -> {
            assertThat(group.label()).isEqualTo(t.label("faction", "tpi"));
            assertThat(group.options()).extracting(Option::value, Option::label)
                    .containsExactly(tuple(BRAVO.toString(), "Bravo"), tuple(CHARLIE.toString(), "Charlie"));
        });
        assertThat(deleted.addableOtherFactions()).isEmpty();
    }

    @Test
    void anOrgaRemovesNoDeclinedRegistrationButTheCommanderAndAJudgeDo() {
        List<ParticipantTile> team = List.of(tile(BRAVO, "Bravo", ParticipationStatus.DECLINED, false),
                tile(ALPHA, "Alpha", ParticipationStatus.TENTATIVE, false));

        BriefingDetailView byOrga = detail(frame, briefing().build(), "M", team, List.of(), List.of(),
                Optional.empty(), ORGA, List.of());
        BriefingDetailView byJudge = detail(frame, briefing().build(), "M", team, List.of(), List.of(),
                Optional.empty(), JUDGE, List.of());

        // sorted by name: Alpha (tentative), Bravo (declined)
        assertThat(byOrga.team()).extracting(BriefingDetailView.TeamMember::canUnregister)
                .containsExactly(true, false);
        assertThat(byJudge.team()).extracting(BriefingDetailView.TeamMember::canUnregister)
                .containsExactly(true, true);
    }

    /** The confirmation of a declined registration sends back that the page showed it as declined (ADR-056). */
    @Test
    void aDeclinedRegistrationIsMarkedForItsConfirmation() {
        Briefing briefing = briefing().participant(OperativeParticipant.registered(ALPHA, true, true).declined())
                .participant(OperativeParticipant.registered(BRAVO, true, false)).build();
        List<ParticipantTile> team = List.of(tile(ALPHA, "Alpha", ParticipationStatus.DECLINED, false),
                tile(BRAVO, "Bravo", ParticipationStatus.TENTATIVE, false));

        assertThat(detail(frame, briefing, "M", team, List.of(), List.of(), Optional.empty(), COMMANDER, List.of())
                .team()).extracting(BriefingDetailView.TeamMember::declined).containsExactly(true, false);
    }

    @Test
    void theOtherSideOfARegistrationSeesTheConfirmation() {
        Briefing briefing = briefing()
                .participant(OperativeParticipant.registered(ALPHA, true, false))
                .participant(OperativeParticipant.registered(BRAVO, false, true))
                .participant(OperativeParticipant.registered(CHARLIE, false, false))
                .build();
        List<ParticipantTile> team = List.of(
                tile(ALPHA, "Alpha", ParticipationStatus.TENTATIVE, false),
                tile(BRAVO, "Bravo", ParticipationStatus.TENTATIVE, false),
                tile(CHARLIE, "Charlie", ParticipationStatus.TENTATIVE, false));
        List<Operative> mine = List.of(operative(ALPHA, "Alpha", false), operative(BRAVO, "Bravo", false),
                operative(CHARLIE, "Charlie", false));

        BriefingDetailView byCommander = detail(frame, briefing, "M", team, List.of(), List.of(),
                Optional.empty(), COMMANDER, List.of());
        BriefingDetailView byOwner = detail(frame, briefing, "M", team, mine, List.of(),
                Optional.empty(), PLAYER, List.of());

        // Alpha: registered by the owner; Bravo: registered by the commander; Charlie: by a third party
        assertThat(byCommander.team()).extracting(BriefingDetailView.TeamMember::canConfirm,
                        BriefingDetailView.TeamMember::canDecline)
                .containsExactly(tuple(true, true), tuple(false, true), tuple(true, true));
        assertThat(byOwner.team()).extracting(BriefingDetailView.TeamMember::canConfirm,
                        BriefingDetailView.TeamMember::canDecline)
                .containsExactly(tuple(false, false), tuple(true, true), tuple(true, true));
    }

    @Test
    void aHandlerSeesOnlyActionsForTheOwnOperatives() {
        List<ParticipantTile> team = List.of(
                tile(ALPHA, "Alpha", ParticipationStatus.TENTATIVE, false),
                tile(BRAVO, "Bravo", ParticipationStatus.DECLINED, true),
                tile(CHARLIE, "Charlie", ParticipationStatus.TENTATIVE, false));
        List<Operative> mine = List.of(operative(ALPHA, "Alpha", false), operative(BRAVO, "Bravo", false),
                operative(DELTA, "Delta", false), operative(ECHO, "Echo", true));

        BriefingDetailView view = detail(frame, briefing().build(), "Invented Mission", team, mine,
                List.of(), Optional.empty(), PLAYER, List.of());

        assertThat(view.canEdit()).isFalse();
        assertThat(view.canDebrief()).isFalse();
        assertThat(view.team()).extracting(BriefingDetailView.TeamMember::canConfirm,
                        BriefingDetailView.TeamMember::canDecline, BriefingDetailView.TeamMember::canUnregister)
                .containsExactly(tuple(false, false, true), tuple(false, false, false), tuple(false, false, false));
        // registered and retired operatives are no choice
        assertThat(view.myOperatives()).containsExactly(new Option(DELTA.toString(), "Delta", false));
    }

    @Test
    void aForeignReaderSeesNoActionsAndNoCommanderOrMissionWithoutData() {
        List<ParticipantTile> team = List.of(tile(ALPHA, "Alpha", ParticipationStatus.TENTATIVE, false));
        Briefing noCommander = briefing().commander(null).build();

        BriefingDetailView view = detail(frame, noCommander, null, team, List.of(), List.of(),
                Optional.empty(), ANONYMOUS, List.of());

        assertThat(view.missionName()).isEqualTo(t.text("briefing.mission.unknown"));
        assertThat(view.missionUrl()).isNull();
        assertThat(view.commander()).isNull();
        assertThat(view.commanderUrl()).isNull();
        assertThat(view.canEdit()).isFalse();
        assertThat(view.team()).extracting(BriefingDetailView.TeamMember::canConfirm,
                        BriefingDetailView.TeamMember::canDecline, BriefingDetailView.TeamMember::canUnregister)
                .containsExactly(tuple(false, false, false));
        assertThat(view.myOperatives()).isEmpty();

        // A commander whose name is unknown, for example of a deactivated profile, shows a dash (ADR-056).
        BriefingDetailView unnamed = detail(frame, briefing().commanderName(null).build(), "M",
                List.of(), List.of(), List.of(), Optional.empty(), ANONYMOUS, List.of());
        assertThat(unnamed.commander()).isEqualTo(t.text("operative.none"));
        assertThat(unnamed.commanderUrl()).isEqualTo("/ctx/user-profile/" + CMD + "?tab=briefings");
    }

    @Test
    void aDeletedBriefingOffersNoActions() {
        List<ParticipantTile> team = List.of(tile(ALPHA, "Alpha", ParticipationStatus.TENTATIVE, false));
        Debrief deletedDebrief = Debrief.builder().id(DEBRIEF_ID).briefing(BRIEFING_ID).deleted(START).build();

        BriefingDetailView view = detail(frame, briefing().deleted(START).build(), "Invented Mission",
                team, List.of(operative(DELTA, "Delta", false)), List.of(), Optional.of(deletedDebrief), ORGA,
                List.of());

        assertThat(view.deleted()).isTrue();
        assertThat(view.canEdit()).isTrue();
        assertThat(view.team()).extracting(BriefingDetailView.TeamMember::canConfirm,
                        BriefingDetailView.TeamMember::canDecline, BriefingDetailView.TeamMember::canUnregister)
                .containsExactly(tuple(false, false, false));
        assertThat(view.myOperatives()).isEmpty();
        assertThat(view.debrief()).isEqualTo(new BriefingDetailView.DebriefSummary("/ctx/debriefs/" + DEBRIEF_ID,
                null, true));
        assertThat(view.canDebrief()).isFalse();

        BriefingDetailView noDebrief = detail(frame, briefing().deleted(START).build(), "M", team,
                List.of(), List.of(), Optional.empty(), ORGA, List.of());
        assertThat(noDebrief.canDebrief()).isFalse();
    }

    @Test
    void theBriefingCreateFormPreselectsTheFactionOfThePage() {
        List<Option> missions = List.of(new Option(MISSION_ID.toString(), "Invented Mission", true));

        BriefingFormView view = mapper.briefingForm(frame, null, null, missions, null, List.of("error"));

        assertThat(view.create()).isTrue();
        assertThat(view.action()).isEqualTo("/ctx/briefings/new");
        assertThat(view.cancelUrl()).isEqualTo("/ctx/briefings");
        assertThat(view.id()).isNull();
        assertThat(view.missions()).isSameAs(missions);
        assertThat(view.missionName()).isEqualTo(t.text("briefing.mission.unknown"));
        assertThat(view.factions()).extracting(Option::value, Option::selected)
                .containsExactly(tuple("delphi-council", true), tuple("invented-order", false));
        assertThat(view.date()).isNull();
        assertThat(view.location()).isNull();
        assertThat(view.historyEntry()).isEqualTo("BRIEFING/CREATED");
        assertThat(view.historyUrl()).isNull();
        assertThat(view.errors()).containsExactly("error");
        assertThat(view.maxOperatives()).isEqualTo("5");
        assertThat(view.reservedPlaces()).isEqualTo("0");
    }

    @Test
    void theBriefingEditFormShowsTheStoredPlaces() {
        BriefingFormView view = mapper.briefingForm(frame, briefing().maxOperatives(7).reservedPlaces(2).build(),
                null, List.of(), "M", List.of());

        assertThat(view.maxOperatives()).isEqualTo("7");
        assertThat(view.reservedPlaces()).isEqualTo("2");
    }

    @Test
    void theBriefingEditFormShowsTheStoredValues() {
        BriefingFormView view = mapper.briefingForm(frame, briefing().faction("invented-order").build(), null,
                List.of(), "Invented Mission", List.of());

        assertThat(view.create()).isFalse();
        assertThat(view.action()).isEqualTo("/ctx/briefings/" + BRIEFING_ID + "/edit");
        assertThat(view.cancelUrl()).isEqualTo("/ctx/briefings/" + BRIEFING_ID);
        assertThat(view.id()).isEqualTo(BRIEFING_ID.toString());
        assertThat(view.missionName()).isEqualTo("Invented Mission");
        assertThat(view.factions()).extracting(Option::value, Option::selected)
                .containsExactly(tuple("delphi-council", false), tuple("invented-order", true));
        assertThat(view.date()).isEqualTo("2026-03-14");
        assertThat(view.hours()).filteredOn(Option::selected).extracting(Option::value).containsExactly("18");
        assertThat(view.minutes()).filteredOn(Option::selected).extracting(Option::value).containsExactly("30");
        assertThat(view.zones()).filteredOn(Option::selected).extracting(Option::value).containsExactly("UTC");
        assertThat(view.location()).isEqualTo("Invented Place");
        assertThat(view.historyEntry()).isEqualTo("BRIEFING/MODIFIED");
        assertThat(view.historyUrl()).isEqualTo("/ctx/briefings/" + BRIEFING_ID + "/history");
    }

    @Test
    void theBriefingFormShowsSubmittedValuesAgain() {
        BriefingFormInput input = new BriefingFormInput(MISSION_ID.toString(), null, "2026-05-01", "Elsewhere",
                "5", "0", "My entry", "20", "00", "UTC", null);

        BriefingFormView view = mapper.briefingForm(frame, briefing().build(), input, List.of(), "M", List.of());

        assertThat(view.factions()).extracting(Option::selected).containsExactly(false, false);
        assertThat(view.date()).isEqualTo("2026-05-01");
        assertThat(view.location()).isEqualTo("Elsewhere");
        assertThat(view.historyEntry()).isEqualTo("My entry");

        BriefingFormInput withFaction = new BriefingFormInput(null, "invented-order", null, null, "5", "0", null);
        assertThat(mapper.briefingForm(frame, null, withFaction, List.of(), null, List.of()).factions())
                .extracting(Option::selected).containsExactly(false, true);
    }

    @Test
    void theCalendarBuildsWholeWeeksStartingOnMonday() {
        properties.setTimeZone(java.time.ZoneId.of("Europe/Berlin"));
        Briefing early = briefing().id(UUID.randomUUID()).date(OffsetDateTime.of(2026, 3, 14, 10, 0, 0, 0,
                ZoneOffset.UTC)).build();
        Briefing late = briefing().date(START).build();
        // 23:30 UTC is already the next day in the time zone of the UI
        Briefing midnight = briefing().id(UUID.randomUUID()).date(OffsetDateTime.of(2026, 3, 14, 23, 30, 0, 0,
                ZoneOffset.UTC)).build();
        Briefing deleted = briefing().id(UUID.randomUUID()).mission(UUID.randomUUID())
                .date(OffsetDateTime.of(2026, 3, 20, 12, 0, 0, 0, ZoneOffset.UTC)).deleted(START).build();

        CalendarView view = mapper.calendar(frame, YearMonth.of(2026, 3), LocalDate.of(2026, 3, 14),
                List.of(late, deleted, midnight, early), Map.of(MISSION_ID, "Invented Mission"));

        assertThat(view.frame()).isSameAs(frame);
        assertThat(view.month()).isEqualTo("March 2026");
        assertThat(view.previousUrl()).isEqualTo("/ctx/briefings/calendar?month=2026-02");
        assertThat(view.nextUrl()).isEqualTo("/ctx/briefings/calendar?month=2026-04");
        assertThat(view.todayUrl()).isEqualTo("/ctx/briefings/calendar?month=2026-03");
        assertThat(view.weekdays()).hasSize(7);
        assertThat(view.weekdays().get(0)).isEqualTo("Mon");
        assertThat(view.weekdays().get(6)).isEqualTo("Sun");
        // 1 March 2026 is a Sunday, so the first week starts on 23 February; the last one ends on 5 April
        assertThat(view.weeks()).hasSize(6);
        CalendarView.Week first = view.weeks().get(0);
        assertThat(first.days()).extracting(CalendarView.Day::number).containsExactly(23, 24, 25, 26, 27, 28, 1);
        assertThat(first.days()).extracting(CalendarView.Day::other)
                .containsExactly(true, true, true, true, true, true, false);
        CalendarView.Week last = view.weeks().get(5);
        assertThat(last.days()).extracting(CalendarView.Day::number).containsExactly(30, 31, 1, 2, 3, 4, 5);
        assertThat(last.days()).extracting(CalendarView.Day::other)
                .containsExactly(false, false, true, true, true, true, true);

        CalendarView.Week week = view.weeks().get(2);
        CalendarView.Day saturday = week.days().get(5);
        assertThat(saturday.number()).isEqualTo(14);
        assertThat(saturday.today()).isTrue();
        assertThat(saturday.entries()).extracting(Link::url, Link::label).containsExactly(
                tuple("/ctx/briefings/" + early.getId(), "Invented Mission"),
                tuple("/ctx/briefings/" + BRIEFING_ID, "Invented Mission"));
        CalendarView.Day sunday = week.days().get(6);
        assertThat(sunday.number()).isEqualTo(15);
        assertThat(sunday.today()).isFalse();
        assertThat(sunday.entries()).extracting(Link::url).containsExactly("/ctx/briefings/" + midnight.getId());
        CalendarView.Day friday = view.weeks().get(3).days().get(4);
        assertThat(friday.number()).isEqualTo(20);
        assertThat(friday.entries()).extracting(Link::label).containsExactly(
                t.text("briefing.mission.unknown") + " (" + t.text("activity.deleted") + ")");
        assertThat(view.weeks().get(1).days()).allSatisfy(day -> assertThat(day.entries()).isEmpty());
    }

    @Test
    void aCalendarOfAnyEntriesKeepsTheQueryOfItsUrlAndLeavesOutOtherMonths() {
        CalendarView.Entry inMonth = new CalendarView.Entry(START, "Invented entry", "/ctx/x/1");
        // 28 February is shown in the first week of March, but belongs to another month
        CalendarView.Entry before = new CalendarView.Entry(OffsetDateTime.of(2026, 2, 28, 12, 0, 0, 0,
                ZoneOffset.UTC), "Earlier entry", "/ctx/x/2");

        CalendarView view = mapper.calendar(frame, YearMonth.of(2026, 3), LocalDate.of(2026, 12, 21),
                List.of(inMonth, before), "/ctx/missions/m/briefings?view=calendar");

        assertThat(view.previousUrl()).isEqualTo("/ctx/missions/m/briefings?view=calendar&month=2026-02");
        assertThat(view.nextUrl()).isEqualTo("/ctx/missions/m/briefings?view=calendar&month=2026-04");
        assertThat(view.todayUrl()).isEqualTo("/ctx/missions/m/briefings?view=calendar&month=2026-12");
        long entries = view.weeks().stream().flatMap(week -> week.days().stream())
                .mapToLong(day -> day.entries().size()).sum();
        assertThat(entries).isEqualTo(1);
        assertThat(view.weeks().get(0).days().get(5).entries()).isEmpty();
        assertThat(view.weeks().get(2).days().get(5).entries()).extracting(Link::url).containsExactly("/ctx/x/1");
        assertThat(view.weeks()).allSatisfy(week -> assertThat(week.days()).noneMatch(CalendarView.Day::today));
    }

    @Test
    void aCalendarOfBriefingsTakesTheUrlOfItsList() {
        Briefing briefing = briefing().date(START).build();

        CalendarView view = mapper.calendar(frame, YearMonth.of(2026, 3), LocalDate.of(2026, 3, 1),
                List.of(briefing), Map.of(MISSION_ID, "Invented Mission"), "/ctx/missions/m/briefings?view=calendar");

        assertThat(view.nextUrl()).isEqualTo("/ctx/missions/m/briefings?view=calendar&month=2026-04");
        assertThat(view.weeks().get(2).days().get(5).entries()).extracting(Link::label)
                .containsExactly("Invented Mission");
    }

    @Test
    void theCalendarOfActivitiesLinksTheBriefingsAndMarksDeletedOnes() {
        Activity active = new Activity(ActivityType.BRIEFING, BRIEFING_ID, "Invented Mission", "delphi-council",
                START, null, null, false, null, null, null);
        Activity deleted = new Activity(ActivityType.BRIEFING, ALPHA, null, "delphi-council",
                START.plusDays(1), null, null, false, null, START, null);

        CalendarView view = mapper.activityCalendar(frame, YearMonth.of(2026, 3), LocalDate.of(2026, 3, 1),
                List.of(deleted, active), "/ctx/operative/o/briefings?view=calendar");

        assertThat(view.previousUrl()).isEqualTo("/ctx/operative/o/briefings?view=calendar&month=2026-02");
        assertThat(view.weeks().get(2).days().get(5).entries()).extracting(Link::url, Link::label)
                .containsExactly(tuple("/ctx/briefings/" + BRIEFING_ID, "Invented Mission"));
        assertThat(view.weeks().get(2).days().get(6).entries()).extracting(Link::url, Link::label)
                .containsExactly(tuple("/ctx/briefings/" + ALPHA,
                        t.text("briefing.mission.unknown") + " (" + t.text("activity.deleted") + ")"));
    }

    @Test
    void theBriefingsOfAMissionSwitchBetweenListAndCalendarInTheirOwnElement() {
        UUID id = MISSION_ID;
        CalendarView calendar = mapper.calendar(frame, YearMonth.of(2026, 3), LocalDate.of(2026, 3, 1),
                List.<CalendarView.Entry>of(), "/ctx/missions/" + id + "/briefings?view=calendar");

        MissionBriefingsView list = mapper.missionBriefings(frame, id, List.of());
        CalendarSectionView section = mapper.missionCalendar(frame, id, calendar);

        assertThat(list.id()).isEqualTo("dcis-mission-briefings").isEqualTo(section.id());
        assertThat(list.t()).isSameAs(t);
        assertThat(list.tiles()).isEmpty();
        assertThat(list.listUrl()).isEqualTo("/ctx/missions/" + id + "/briefings").isEqualTo(section.listUrl());
        assertThat(list.calendarUrl()).isEqualTo("/ctx/missions/" + id + "/briefings?view=calendar")
                .isEqualTo(section.calendarUrl());
        assertThat(section.calendar()).isSameAs(calendar);
        assertThat(mapper.calendarSection("dcis-activities", "/ctx/operative/o/briefings", calendar))
                .isEqualTo(new CalendarSectionView("dcis-activities", "/ctx/operative/o/briefings",
                        "/ctx/operative/o/briefings?view=calendar", calendar));
    }

    // ---- debriefs ----

    @Test
    void theDebriefListShowsMissionAndDateIfTheBriefingIsKnown() {
        UUID otherId = UUID.randomUUID();
        UUID lostId = UUID.randomUUID();
        Briefing known = briefing().build();
        Briefing noMission = briefing().id(otherId).mission(UUID.randomUUID()).build();
        Debrief withSuccess = Debrief.builder().id(DEBRIEF_ID).briefing(BRIEFING_ID).success(OutcomeLevel.OUTSTANDING)
                .build();
        Debrief hidden = Debrief.builder().id(UUID.randomUUID()).briefing(otherId).deleted(START).build();
        Debrief lost = Debrief.builder().id(UUID.randomUUID()).briefing(lostId).build();

        DebriefListView view = mapper.debriefList(frame, true, ORGA, page(List.of(withSuccess, hidden, lost), 0, 30),
                Map.of(BRIEFING_ID, known, otherId, noMission), Map.of(MISSION_ID, "Invented Mission"));

        String unknown = t.text("briefing.mission.unknown");
        assertThat(view.includeDeleted()).isTrue();
        assertThat(view.mayIncludeDeleted()).isTrue();
        assertThat(view.rows()).containsExactly(
                new DebriefListView.Row("/ctx/debriefs/" + DEBRIEF_ID, "Invented Mission", t.date(START),
                        t.label("success", "outstanding"), false, false, null),
                new DebriefListView.Row("/ctx/debriefs/" + hidden.getId(), unknown, t.date(START), null, true, true, null),
                new DebriefListView.Row("/ctx/debriefs/" + lost.getId(), unknown, "", null, false, false, null));
        assertThat(view.paging().nextUrl()).isEqualTo("/ctx/debriefs?includeDeleted=true&page=2");

        assertThat(mapper.debriefList(frame, false, PLAYER, page(List.of(), 0, 0), Map.of(), Map.of())
                .mayIncludeDeleted()).isTrue();
        assertThat(mapper.debriefList(frame, false, ANONYMOUS, page(List.of(), 0, 0), Map.of(), Map.of())
                .mayIncludeDeleted()).isFalse();
    }

    @Test
    void theDebriefDetailSortsTheEntriesByOperativeName() {
        UUID unknownOperative = UUID.fromString("00000000-0000-4000-8000-000000000001");
        Debrief debrief = Debrief.builder().id(DEBRIEF_ID).briefing(BRIEFING_ID).success(OutcomeLevel.SUCCESS)
                .description("Invented debrief.")
                .operativeDebrief(OperativeDebrief.builder().operative(ALPHA).success(OutcomeLevel.GOOD)
                        .description("Well done.").build())
                .operativeDebrief(OperativeDebrief.builder().operative(unknownOperative).build())
                .build();
        List<String> errors = List.of("error");

        DebriefDetailView view = mapper.debriefDetail(frame, debrief, briefing().build(), "Invented Mission",
                Map.of(ALPHA, operative(ALPHA, "Alpha", false)), COMMANDER, errors);

        assertThat(view.frame()).isSameAs(frame);
        assertThat(view.id()).isEqualTo(DEBRIEF_ID.toString());
        assertThat(view.briefingUrl()).isEqualTo("/ctx/briefings/" + BRIEFING_ID);
        assertThat(view.briefing()).isEqualTo("Invented Mission, " + t.date(START));
        assertThat(view.success()).isEqualTo(t.label("success", "success"));
        assertThat(view.description()).isEqualTo("Invented debrief.");
        assertThat(view.deleted()).isFalse();
        assertThat(view.canEdit()).isTrue();
        assertThat(view.errors()).isSameAs(errors);
        assertThat(view.url()).isEqualTo("/ctx/debriefs/" + DEBRIEF_ID);
        assertThat(view.entries()).containsExactly(
                new DebriefDetailView.Entry(unknownOperative.toString(), "/ctx/operative/" + unknownOperative, null,
                        null),
                new DebriefDetailView.Entry("Alpha", "/ctx/operative/" + ALPHA, t.label("success", "good"),
                        "Well done."));
    }

    @Test
    void theDebriefDetailShowsAFailedDebriefAndAFailedOperative() {
        Debrief debrief = Debrief.builder().id(DEBRIEF_ID).briefing(BRIEFING_ID).success(OutcomeLevel.FAILED)
                .description("Invented failure.")
                .operativeDebrief(OperativeDebrief.builder().operative(ALPHA).success(OutcomeLevel.FAILED)
                        .description("Lost.").build())
                .build();

        DebriefDetailView view = mapper.debriefDetail(frame, debrief, briefing().build(), "Invented Mission",
                Map.of(ALPHA, operative(ALPHA, "Alpha", false)), COMMANDER, List.of());

        assertThat(view.success()).isEqualTo(t.label("success", "failed")).isNotBlank();
        assertThat(view.entries()).extracting(DebriefDetailView.Entry::success)
                .containsExactly(t.label("success", "failed"));
    }

    @Test
    void theDebriefDetailCopesWithoutMissionAndForForeignReaders() {
        Debrief debrief = Debrief.builder().id(DEBRIEF_ID).briefing(BRIEFING_ID).deleted(START).build();

        DebriefDetailView view = mapper.debriefDetail(frame, debrief, briefing().build(), null, Map.of(), PLAYER,
                List.of());

        assertThat(view.briefing()).isEqualTo(t.text("briefing.mission.unknown") + ", " + t.date(START));
        assertThat(view.success()).isNull();
        assertThat(view.deleted()).isTrue();
        assertThat(view.canEdit()).isFalse();
        assertThat(view.entries()).isEmpty();
    }

    @Test
    void theDebriefCreateFormListsEveryParticipantWithoutValues() {
        List<ParticipantTile> team = List.of(tile(BRAVO, "Bravo", ParticipationStatus.CONFIRMED, false),
                tile(ALPHA, "Alpha", ParticipationStatus.CONFIRMED, false));

        DebriefFormView view = mapper.debriefForm(frame, briefing().build(), "Invented Mission", null, null, team,
                List.of("error"));

        assertThat(view.create()).isTrue();
        assertThat(view.action()).isEqualTo("/ctx/briefings/" + BRIEFING_ID + "/debrief/new");
        assertThat(view.cancelUrl()).isEqualTo("/ctx/briefings/" + BRIEFING_ID);
        assertThat(view.briefing()).isEqualTo("Invented Mission, " + t.date(START));
        assertThat(view.success()).isNull();
        assertThat(view.successes()).extracting(Option::value, Option::selected).containsExactly(
                tuple("", true), tuple("failed", false), tuple("success", false), tuple("good", false),
                tuple("outstanding", false));
        assertThat(view.successes().get(0).label()).isEqualTo(t.text("form.choose"));
        assertThat(view.description()).isNull();
        assertThat(view.members()).extracting(DebriefFormView.Member::name, DebriefFormView.Member::operativeId,
                DebriefFormView.Member::description).containsExactly(tuple("Alpha", ALPHA.toString(), null),
                tuple("Bravo", BRAVO.toString(), null));
        assertThat(view.members().get(0).successes()).extracting(Option::selected)
                .containsExactly(true, false, false, false, false);
        assertThat(view.historyEntry()).isEqualTo("DEBRIEF/CREATED");
        assertThat(view.historyUrl()).isNull();
        assertThat(view.errors()).containsExactly("error");
    }

    @Test
    void theDebriefEditFormShowsTheStoredValues() {
        List<ParticipantTile> team = List.of(tile(ALPHA, "Alpha", ParticipationStatus.CONFIRMED, false),
                tile(BRAVO, "Bravo", ParticipationStatus.CONFIRMED, false),
                tile(CHARLIE, "Charlie", ParticipationStatus.CONFIRMED, false));
        Debrief debrief = Debrief.builder().id(DEBRIEF_ID).version(4).briefing(BRIEFING_ID)
                .success(OutcomeLevel.OUTSTANDING).description("Stored text.")
                .operativeDebrief(OperativeDebrief.builder().operative(ALPHA).success(OutcomeLevel.GOOD)
                        .description("Alpha text.").build())
                .operativeDebrief(OperativeDebrief.builder().operative(BRAVO).build())
                .build();

        DebriefFormView view = mapper.debriefForm(frame, briefing().build(), null, debrief, null, team, List.of());

        assertThat(view.create()).isFalse();
        assertThat(view.action()).isEqualTo("/ctx/debriefs/" + DEBRIEF_ID + "/edit");
        assertThat(view.cancelUrl()).isEqualTo("/ctx/debriefs/" + DEBRIEF_ID);
        assertThat(view.briefing()).isEqualTo(t.text("briefing.mission.unknown") + ", " + t.date(START));
        assertThat(view.success()).isEqualTo("outstanding");
        assertThat(view.successes()).extracting(Option::selected).containsExactly(false, false, false, false, true);
        assertThat(view.description()).isEqualTo("Stored text.");
        assertThat(view.members()).extracting(DebriefFormView.Member::description)
                .containsExactly("Alpha text.", null, null);
        assertThat(view.members().get(0).successes()).extracting(Option::selected)
                .containsExactly(false, false, false, true, false);
        assertThat(view.members().get(1).successes()).extracting(Option::selected)
                .containsExactly(true, false, false, false, false);
        assertThat(view.members().get(2).successes()).extracting(Option::selected)
                .containsExactly(true, false, false, false, false);
        assertThat(view.historyEntry()).isEqualTo("DEBRIEF/MODIFIED");
        assertThat(view.historyUrl()).isEqualTo("/ctx/debriefs/" + DEBRIEF_ID + "/history");

        Debrief open = Debrief.builder().id(DEBRIEF_ID).briefing(BRIEFING_ID).build();
        DebriefFormView withoutSuccess = mapper.debriefForm(frame, briefing().build(), "M", open, null, List.of(),
                List.of());
        assertThat(withoutSuccess.success()).isNull();
        assertThat(withoutSuccess.description()).isNull();
        assertThat(withoutSuccess.members()).isEmpty();
    }

    @Test
    void theDebriefFormShowsSubmittedValuesAgain() {
        List<ParticipantTile> team = List.of(tile(ALPHA, "Alpha", ParticipationStatus.CONFIRMED, false));
        Debrief debrief = Debrief.builder().id(DEBRIEF_ID).briefing(BRIEFING_ID).success(OutcomeLevel.SUCCESS)
                .build();
        DebriefFormInput input = new DebriefFormInput("good", "My text", "My entry",
                Map.of(ALPHA.toString(), "outstanding"), Map.of(ALPHA.toString(), "Alpha says"), null);

        DebriefFormView view = mapper.debriefForm(frame, briefing().build(), "M", debrief, input, team, List.of());

        assertThat(view.success()).isEqualTo("good");
        assertThat(view.successes()).extracting(Option::selected).containsExactly(false, false, false, true, false);
        assertThat(view.description()).isEqualTo("My text");
        assertThat(view.members()).extracting(DebriefFormView.Member::description).containsExactly("Alpha says");
        assertThat(view.members().get(0).successes()).extracting(Option::selected)
                .containsExactly(false, false, false, false, true);
        assertThat(view.historyEntry()).isEqualTo("My entry");

        DebriefFormInput empty = new DebriefFormInput("", null, null, Map.of(), Map.of(), null);
        DebriefFormView blank = mapper.debriefForm(frame, briefing().build(), "M", null, empty, team, List.of());
        assertThat(blank.successes()).extracting(Option::selected).containsExactly(true, false, false, false, false);
        assertThat(blank.members().get(0).successes()).extracting(Option::selected)
                .containsExactly(true, false, false, false, false);
        assertThat(blank.members().get(0).description()).isNull();
    }

    // ---- activities ----

    @Test
    void thePersonnelFileOffersTheArbitrationOnlyForTheStartableSubjects() {
        ArbitrationSubject startable = ArbitrationSubject.debrief(DEBRIEF_ID);
        Activity allowed = new Activity(ActivityType.BRIEFING, BRIEFING_ID, "Invented Mission", "delphi-council", START,
                null, ParticipationStatus.CONFIRMED, false, "FAILED", "SYN rating", startable, null, null);
        Activity other = new Activity(ActivityType.REPORT, DEBRIEF_ID, "Invented Report", "delphi-council", START,
                null, ParticipationStatus.CONFIRMED, false, null, null, ArbitrationSubject.report(DEBRIEF_ID), null, null);
        Activity without = new Activity(ActivityType.BRIEFING, BRIEFING_ID, "Invented Mission", "delphi-council",
                START, null, ParticipationStatus.CONFIRMED, false, null, null, null, null, null);

        ActivityListView view = mapper.activities(frame, "/ctx/operative/x/briefings",
                page(List.of(allowed, other, without), 0, 3), false, false, Set.of(startable));

        assertThat(view.tiles()).extracting(ActivityView::arbitrationUrl).containsExactly(
                "/ctx/arbitrations/new?type=DEBRIEF&id=" + DEBRIEF_ID, null, null);
        assertThat(view.tiles().getFirst().successText()).isEqualTo("SYN rating");
        assertThat(view.calendarUrl()).isNotNull();
    }

    @Test
    void theActivitiesListBriefingsAndReportsWithPaging() {
        Activity briefingEntry = new Activity(ActivityType.BRIEFING, BRIEFING_ID, "Invented Mission",
                "delphi-council", START, "Invented Place", ParticipationStatus.CONFIRMED, false, null, null, null);
        Activity reportEntry = new Activity(ActivityType.REPORT, DEBRIEF_ID, "Invented Mission", "delphi-council",
                START, "Invented Place", null, false, "GOOD", null, null);

        ActivityListView view = mapper.activities(frame, "/ctx/operative/x/activities",
                page(List.of(briefingEntry, reportEntry), 0, 30), true, true);

        assertThat(view.url()).isEqualTo("/ctx/operative/x/activities");
        assertThat(view.t()).isSameAs(t);
        assertThat(view.tiles()).extracting(ActivityView::type, ActivityView::url).containsExactly(
                tuple("briefing", "/ctx/briefings/" + BRIEFING_ID), tuple("report", "/ctx/reports/" + DEBRIEF_ID));
        assertThat(view.includeDeleted()).isTrue();
        assertThat(view.mayIncludeDeleted()).isTrue();
        assertThat(view.paging().nextUrl()).isEqualTo("/ctx/operative/x/activities?includeDeleted=true&page=2");

        ActivityListView plain = mapper.activities(frame, "/ctx/x", page(List.of(), 0, 0), false, false);
        assertThat(plain.mayIncludeDeleted()).isFalse();
        assertThat(plain.tiles()).isEmpty();
    }

    @Test
    void onlyAListOfBriefingsOffersItsCalendar() {
        // the Briefings tab of an operative and the Missions tab of a commander, but not the Reports tab
        assertThat(mapper.activities(frame, "/ctx/x", page(List.of(), 0, 0), false, false).calendarUrl())
                .isEqualTo("/ctx/x?view=calendar");
        assertThat(mapper.activities(frame, "/ctx/y", "dcis-commander-briefings", page(List.of(), 0, 0), false,
                true, true).calendarUrl()).isEqualTo("/ctx/y?view=calendar");
        assertThat(mapper.activities(frame, "/ctx/z", "dcis-commander-reports", page(List.of(), 0, 0), false, true)
                .calendarUrl()).isNull();
    }

    @Test
    void aListOfActivitiesCarriesItsOwnId() {
        assertThat(mapper.activities(frame, "/ctx/x", page(List.of(), 0, 0), false, true).id())
                .isEqualTo("dcis-activities");
        assertThat(mapper.activities(frame, "/ctx/x", "dcis-commander-reports", page(List.of(), 0, 0), false, true)
                .id()).isEqualTo("dcis-commander-reports");
    }

    @Test
    void aCommanderRestoresTheDeletedDebriefsOfTheOwnBriefingsOnly() {
        UUID foreign = UUID.randomUUID();
        UUID missing = UUID.randomUUID();
        Briefing own = briefing().commander(CMD).build();
        Briefing other = briefing().id(foreign).commander(UUID.fromString("90000000-0000-4000-8000-000000000001"))
                .build();
        Debrief ownDebrief = Debrief.builder().id(UUID.randomUUID()).briefing(BRIEFING_ID).deleted(START).build();
        Debrief foreignDebrief = Debrief.builder().id(UUID.randomUUID()).briefing(foreign).deleted(START).build();
        Debrief missingBriefing = Debrief.builder().id(UUID.randomUUID()).briefing(missing).deleted(START).build();

        DebriefListView view = mapper.debriefList(frame, true, COMMANDER,
                page(List.of(ownDebrief, foreignDebrief, missingBriefing), 0, 30),
                Map.of(BRIEFING_ID, own, foreign, other), Map.of());

        assertThat(view.mayIncludeDeleted()).isTrue();
        assertThat(view.rows()).extracting(DebriefListView.Row::restorable).containsExactly(true, false, false);
    }

    @Test
    void theBriefingListMarksManagersWhoMayRestoreEveryBriefing() {
        assertThat(mapper.briefingList(frame, false, true, ORGA, page(List.of(), 0, 0), Map.of()).manager())
                .isTrue();
        assertThat(mapper.briefingList(frame, false, true, ANONYMOUS, page(List.of(), 0, 0), Map.of())
                .mayIncludeDeleted()).isFalse();
    }

    @Test
    void theBriefingListOffersTheRestoreByTheUserProfileOfTheCommander() {
        UUID foreign = UUID.fromString("a3f10000-0000-4000-8000-0000000000b2");
        UUID active = UUID.fromString("a3f10000-0000-4000-8000-0000000000b3");
        Briefing own = briefing().deleted(START).build();
        Briefing other = briefing().id(foreign).commander(UUID.fromString("90000000-0000-4000-8000-000000000001"))
                .commanderName("cmd").deleted(START).build();
        Briefing notDeleted = briefing().id(active).build();
        var page = page(List.of(own, other, notDeleted), 0, 3);

        // The commander restores the own deleted briefing only; the name of the other commander is the same.
        assertThat(mapper.briefingList(frame, false, true, COMMANDER, page, Map.of()).restorable())
                .containsExactly("/ctx/briefings/" + BRIEFING_ID);
        // A manager restores every deleted briefing.
        assertThat(mapper.briefingList(frame, false, true, ORGA, page, Map.of()).restorable())
                .containsExactlyInAnyOrder("/ctx/briefings/" + BRIEFING_ID, "/ctx/briefings/" + foreign);
        // The user name decides nothing: a caller named like the commander without the profile restores nothing.
        assertThat(mapper.briefingList(frame, false, true, new OperativeCaller("cmd", Set.of("COMMANDER")), page,
                Map.of()).restorable()).isEmpty();
    }

    @Test
    void theMissionTileAndTheDetailPageShowTheTitleImageOnlyWhenSet() {
        Mission withImage = mission().imageUrl("/images/00000000-0000-4000-8000-0000000000a1").build();

        assertThat(mapper.missionTile(frame, withImage).imageSrc())
                .isEqualTo("/ctx/images/00000000-0000-4000-8000-0000000000a1");
        assertThat(mapper.missionTile(frame, mission().build()).imageSrc()).isNull();
        assertThat(mapper.missionForm(frame, withImage, false, null, ORGA, List.of()).imageUrl())
                .isEqualTo("/images/00000000-0000-4000-8000-0000000000a1");
        assertThat(mapper.missionForm(frame, withImage, false, null, ORGA, List.of()).imageSrc())
                .isEqualTo("/ctx/images/00000000-0000-4000-8000-0000000000a1");
        assertThat(mapper.missionForm(frame, mission().build(), true, null, ORGA, List.of()).imageSrc()).isNull();
    }
    @Test
    void theBriefingListShowsTheImageOfEachMission() {
        Briefing known = briefing().build();
        when(images.briefingImages(List.of(BRIEFING_ID))).thenReturn(Map.of(BRIEFING_ID, "/images/mission"));

        BriefingListView view = mapper.briefingList(frame, false, false, PLAYER, page(List.of(known), 0, 1), Map.of());

        // the mission name is not visible to the reader, the image is shown nevertheless
        assertThat(view.tiles()).singleElement().satisfies(tile -> {
            assertThat(tile.name()).isEqualTo(t.text("briefing.mission.unknown"));
            assertThat(tile.image().src()).isEqualTo("/ctx/images/mission");
        });
    }

}
