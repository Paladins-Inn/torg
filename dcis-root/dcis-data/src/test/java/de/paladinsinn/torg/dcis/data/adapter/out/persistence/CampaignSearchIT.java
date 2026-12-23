/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BriefingFilter;
import de.paladinsinn.torg.dcis.application.port.in.DebriefFilter;
import de.paladinsinn.torg.dcis.application.port.in.MissionFilter;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesFilter;
import de.paladinsinn.torg.dcis.application.port.in.ReportFilter;
import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.ALPHA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BASE;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BETA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.CLOCK;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.COMMANDER;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.COMMANDER_2;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.ORGA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_A;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_B;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_C;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.STRANGER;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.briefing;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.debrief;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.entry;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.member;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.mission;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.note;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.operativeDebrief;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.registration;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.report;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the searches of missions, briefings, debriefs, reports, and notes to operatives ({@code CampaignSpecifications})
 * against PostgreSQL: the faction (tenant), every filter, the visibility rules of the viewer, the order, and the paging.
 * Every rule is checked with at least two states that give different results. The data is synthetic and generated in
 * the test (ADR-047).
 */
class CampaignSearchIT extends DcisPersistenceTestSupport {
    private static final PageRequest ALL = new PageRequest(0, 50);

    @Autowired
    private JpaOperativePersistenceAdapter operatives;

    @Autowired
    private JpaMissionPersistenceAdapter missions;

    @Autowired
    private JpaBriefingPersistenceAdapter briefings;

    @Autowired
    private JpaDebriefPersistenceAdapter debriefs;

    @Autowired
    private JpaReportPersistenceAdapter reports;

    @Autowired
    private JpaNoteToOperativesPersistenceAdapter notes;

    private UUID operativeA;
    private UUID operativeB;
    private UUID operativeC;

    @BeforeEach
    void createOperatives() {
        operativeA = operative(PLAYER_A, "Syn-A");
        operativeB = operative(PLAYER_B, "Syn-B");
        operativeC = operative(PLAYER_C, "Syn-C");
    }

    // ---- missions ----

    @Test
    void searchesTheMissionsOfAFactionByTextPublicationAndDeletion() {
        save(mission("Syn Mission Alpha", day(1), true, ALPHA));
        save(mission("Syn Mission Beta", day(3), false, ALPHA, BETA));
        save(mission("Syn 100%_Done", day(1), true, ALPHA));
        save(mission("Syn Mission Deleted", day(2), true, ALPHA).delete(CLOCK));
        save(mission("Syn Other", day(4), true, BETA));

        // the latest start first, then by name
        assertThat(missionNames(ALPHA, MissionFilter.all(), false))
                .containsExactly("Syn Mission Beta", "Syn 100%_Done", "Syn Mission Alpha");
        assertThat(missionNames(BETA, MissionFilter.all(), false)).containsExactly("Syn Other", "Syn Mission Beta");
        assertThat(missionNames(ALPHA, MissionFilter.all(), true)).containsExactly("Syn 100%_Done", "Syn Mission Alpha");
        assertThat(missionNames(ALPHA, new MissionFilter("  MISSION ", false), false))
                .containsExactly("Syn Mission Beta", "Syn Mission Alpha");
        assertThat(missionNames(ALPHA, new MissionFilter("mission", true), false))
                .containsExactly("Syn Mission Beta", "Syn Mission Deleted", "Syn Mission Alpha");
        assertThat(missionNames(ALPHA, new MissionFilter(" ", false), false)).hasSize(3);
        // the wildcards of LIKE are plain characters in the text
        assertThat(missionNames(ALPHA, new MissionFilter("%", false), false)).containsExactly("Syn 100%_Done");
        assertThat(missionNames(ALPHA, new MissionFilter("0%_d", false), false)).containsExactly("Syn 100%_Done");
        assertThat(missionNames(ALPHA, new MissionFilter("n_m", false), false)).isEmpty();
        assertThat(missionNames(ALPHA, new MissionFilter("\\", false), false)).isEmpty();

        Page<Mission> second = missions.search(ALPHA, MissionFilter.all(), false, new PageRequest(1, 2));
        assertThat(second.content()).extracting(Mission::getName).containsExactly("Syn Mission Alpha");
        assertThat(second.totalElements()).isEqualTo(3);
    }

    // ---- briefings ----

    /** The briefings of {@link #briefingWorld()}. */
    private record Briefings(Mission draft, Mission published, Briefing b1, Briefing b2, Briefing b3, Briefing b4,
                             Briefing b5, Briefing b6, Briefing b7) {
    }

    /**
     * Two missions and six briefings: b1 (draft, test-commander, A tentative), b2 (draft, test-commander-2, C
     * declined), b3 (published, test-commander-2), b4 (draft, other faction, A tentative), b5 (published, deleted, A
     * confirmed), b6 (draft, test-commander-2, B confirmed), b7 (draft, test-commander-2, deleted, B confirmed).
     */
    private Briefings briefingWorld() {
        Mission draft = save(mission("Syn Draft", day(0), false, ALPHA, BETA));
        Mission published = save(mission("Syn Published", day(0), true, ALPHA));
        Briefing b1 = save(briefing(draft.getId(), ALPHA, COMMANDER, day(1),
                registration(operativeA, ParticipationStatus.TENTATIVE)));
        Briefing b2 = save(briefing(draft.getId(), ALPHA, COMMANDER_2, day(2),
                registration(operativeC, ParticipationStatus.DECLINED)));
        Briefing b3 = save(briefing(published.getId(), ALPHA, COMMANDER_2, day(3)));
        Briefing b4 = save(briefing(draft.getId(), BETA, COMMANDER, day(4),
                registration(operativeA, ParticipationStatus.TENTATIVE)));
        Briefing b5 = save(briefing(published.getId(), ALPHA, COMMANDER, day(5),
                registration(operativeA, ParticipationStatus.CONFIRMED)).delete(CLOCK));
        Briefing b6 = save(briefing(draft.getId(), ALPHA, COMMANDER_2, day(6),
                registration(operativeB, ParticipationStatus.CONFIRMED)));
        Briefing b7 = save(briefing(draft.getId(), ALPHA, COMMANDER_2, day(7),
                registration(operativeB, ParticipationStatus.CONFIRMED)).delete(CLOCK));
        return new Briefings(draft, published, b1, b2, b3, b4, b5, b6, b7);
    }

    @Test
    void searchesTheBriefingsOfAFactionByMissionCommanderDatesAndDeletion() {
        Briefings world = briefingWorld();

        // the earliest date first
        assertThat(briefingIds(ALPHA, BriefingFilter.all(), null))
                .containsExactly(world.b1().getId(), world.b2().getId(), world.b3().getId(), world.b6().getId());
        assertThat(briefingIds(BETA, BriefingFilter.all(), null)).containsExactly(world.b4().getId());
        assertThat(briefingIds(ALPHA, BriefingFilter.ofMission(world.published().getId()), null))
                .containsExactly(world.b3().getId());
        assertThat(briefingIds(ALPHA, new BriefingFilter(world.published().getId(), null, null, null, true), null))
                .containsExactly(world.b3().getId(), world.b5().getId());
        assertThat(briefingIds(ALPHA, BriefingFilter.ofCommander(COMMANDER), null))
                .containsExactly(world.b1().getId());
        assertThat(briefingIds(ALPHA, BriefingFilter.ofCommander(null), null)).hasSize(4);
        assertThat(briefingIds(ALPHA, BriefingFilter.between(day(2), day(6)), null))
                .containsExactly(world.b2().getId(), world.b3().getId());
        assertThat(briefingIds(ALPHA, new BriefingFilter(null, null, day(3), null, false), null))
                .containsExactly(world.b3().getId(), world.b6().getId());
        assertThat(briefingIds(ALPHA, new BriefingFilter(null, null, null, day(2), false), null))
                .containsExactly(world.b1().getId());

        Page<Briefing> second = briefings.search(ALPHA, BriefingFilter.all(), null, new PageRequest(1, 3));
        assertThat(second.content()).extracting(Briefing::getId).containsExactly(world.b6().getId());
        assertThat(second.totalElements()).isEqualTo(4);
    }

    /**
     * Only confirmed registrations and reserved places occupy places: f1 (full, one confirmed of one), f2 (one open
     * place of two, one reserved, a tentative and a declined registration), f3 (no open place: one confirmed and two
     * reserved of three), f4 (draft mission, five open places), f5 (deleted, open places), f6 (open places, before the
     * bulletin board), and f7 (open places, deleted published mission).
     */
    @Test
    void searchesTheBriefingsWithOpenPlacesAndTheBriefingsOfPublishedMissions() {
        Mission published = save(mission("Syn Published", day(0), true, ALPHA));
        Mission draft = save(mission("Syn Draft", day(0), false, ALPHA));
        Mission gone = save(mission("Syn Gone", day(0), true, ALPHA).delete(CLOCK));
        Briefing f1 = save(briefing(published.getId(), ALPHA, COMMANDER, day(1),
                registration(operativeA, ParticipationStatus.CONFIRMED)).toBuilder().maxOperatives(1).build());
        Briefing f2 = save(briefing(published.getId(), ALPHA, COMMANDER, day(2),
                registration(operativeB, ParticipationStatus.TENTATIVE),
                registration(operativeC, ParticipationStatus.DECLINED))
                .toBuilder().maxOperatives(2).reservedPlaces(1).build());
        Briefing f3 = save(briefing(published.getId(), ALPHA, COMMANDER, day(3),
                registration(operativeA, ParticipationStatus.CONFIRMED))
                .toBuilder().maxOperatives(3).reservedPlaces(2).build());
        Briefing f4 = save(briefing(draft.getId(), ALPHA, COMMANDER, day(4)));
        save(briefing(published.getId(), ALPHA, COMMANDER, day(5)).delete(CLOCK));
        Briefing f6 = save(briefing(published.getId(), ALPHA, COMMANDER, day(0)));
        Briefing f7 = save(briefing(gone.getId(), ALPHA, COMMANDER, day(6)));
        BriefingFilter openPlaces = new BriefingFilter(null, null, null, null, false, true);

        assertThat(briefingIds(ALPHA, openPlaces, null))
                .containsExactly(f6.getId(), f2.getId(), f4.getId(), f7.getId());
        assertThat(briefingIds(ALPHA, BriefingFilter.all(), null)).hasSize(6);
        assertThat(publicIds(BriefingFilter.withOpenPlacesFrom(day(1)))).containsExactly(f2.getId());
        assertThat(publicIds(openPlaces)).containsExactly(f6.getId(), f2.getId());
        assertThat(publicIds(new BriefingFilter(null, null, null, null, true, false)))
                .as("never deleted briefings").containsExactly(f6.getId(), f1.getId(), f2.getId(), f3.getId());
        assertThat(briefings.searchOfPublishedMissions(BETA, BriefingFilter.all(), ALL).content()).isEmpty();
    }

    @Test
    void aViewerSeesTheBriefingsHeCommandsOfPublishedMissionsAndOfHisRegisteredOperatives() {
        Briefings world = briefingWorld();

        // the commander and the briefings of published missions
        assertThat(briefingIds(ALPHA, BriefingFilter.all(), COMMANDER))
                .containsExactly(world.b1().getId(), world.b3().getId());
        assertThat(briefingIds(ALPHA, BriefingFilter.all(), COMMANDER_2))
                .containsExactly(world.b2().getId(), world.b3().getId(), world.b6().getId());
        // the handler of a tentative or a confirmed registration
        assertThat(briefingIds(ALPHA, BriefingFilter.all(), PLAYER_A))
                .containsExactly(world.b1().getId(), world.b3().getId());
        assertThat(briefingIds(ALPHA, BriefingFilter.all(), PLAYER_B))
                .containsExactly(world.b3().getId(), world.b6().getId());
        // a declined registration shows nothing
        assertThat(briefingIds(ALPHA, BriefingFilter.all(), PLAYER_C)).containsExactly(world.b3().getId());
        assertThat(briefingIds(ALPHA, BriefingFilter.all(), STRANGER)).containsExactly(world.b3().getId());
    }

    @Test
    void listsTheBriefingsOfAnOperativeInAllFactions() {
        Briefings world = briefingWorld();

        // the latest date first
        assertThat(ids(briefings.findByParticipant(operativeA, false, null, ALL)))
                .containsExactly(world.b4().getId(), world.b1().getId());
        assertThat(ids(briefings.findByParticipant(operativeA, true, null, ALL)))
                .containsExactly(world.b5().getId(), world.b4().getId(), world.b1().getId());
        assertThat(ids(briefings.findByParticipant(operativeA, false, PLAYER_A, ALL)))
                .containsExactly(world.b4().getId(), world.b1().getId());
        assertThat(ids(briefings.findByParticipant(operativeA, false, COMMANDER_2, ALL))).isEmpty();
        // deleted briefings only for their commander, not for a handler or a stranger
        assertThat(ids(briefings.findByParticipant(operativeA, true, COMMANDER, ALL)))
                .containsExactly(world.b5().getId(), world.b4().getId(), world.b1().getId());
        assertThat(ids(briefings.findByParticipant(operativeA, true, PLAYER_A, ALL)))
                .containsExactly(world.b4().getId(), world.b1().getId());
        assertThat(ids(briefings.findByParticipant(operativeA, true, STRANGER, ALL))).isEmpty();
        assertThat(ids(briefings.findByParticipant(operativeB, false, null, ALL))).containsExactly(world.b6().getId());

        Page<Briefing> second = briefings.findByParticipant(operativeA, true, null, new PageRequest(1, 2));
        assertThat(second.content()).extracting(Briefing::getId).containsExactly(world.b1().getId());
        assertThat(second.totalElements()).isEqualTo(3);
    }

    @Test
    void listsTheActiveBriefingsOfAMissionInAFaction() {
        Briefings world = briefingWorld();

        assertThat(briefings.findByMission(world.draft().getId(), ALPHA, null)).extracting(Briefing::getId)
                .containsExactly(world.b1().getId(), world.b2().getId(), world.b6().getId());
        assertThat(briefings.findByMission(world.draft().getId(), BETA, null)).extracting(Briefing::getId)
                .containsExactly(world.b4().getId());
        assertThat(briefings.findByMission(world.draft().getId(), ALPHA, PLAYER_B)).extracting(Briefing::getId)
                .containsExactly(world.b6().getId());
        assertThat(briefings.findByMission(world.draft().getId(), ALPHA, STRANGER)).isEmpty();
        assertThat(briefings.findByMission(world.published().getId(), ALPHA, STRANGER)).extracting(Briefing::getId)
                .containsExactly(world.b3().getId());
    }

    // ---- debriefs ----

    @Test
    void searchesTheDebriefsOfAFactionByMissionDeletionAndViewer() {
        Briefings world = briefingWorld();
        // d1: b1 (test-commander, A tentative); d2: b6 (B confirmed); d3: b2 (C only in the debrief team)
        Debrief d1 = save(debrief(world.b1().getId(), day(1)));
        Debrief d2 = save(debrief(world.b6().getId(), day(2)));
        Debrief d3 = save(debrief(world.b2().getId(), day(3), operativeDebrief(operativeC)));
        Debrief d4 = save(debrief(world.b4().getId(), day(4)));
        Debrief d5 = save(debrief(world.b3().getId(), day(5)).delete(CLOCK));

        // the newest first
        assertThat(debriefIds(ALPHA, DebriefFilter.all(), null))
                .containsExactly(d3.getId(), d2.getId(), d1.getId());
        assertThat(debriefIds(BETA, DebriefFilter.all(), null)).containsExactly(d4.getId());
        assertThat(debriefIds(ALPHA, new DebriefFilter(world.draft().getId(), false), null))
                .containsExactly(d3.getId(), d2.getId(), d1.getId());
        assertThat(debriefIds(ALPHA, new DebriefFilter(world.published().getId(), false), null)).isEmpty();
        assertThat(debriefIds(ALPHA, new DebriefFilter(world.published().getId(), true), null))
                .containsExactly(d5.getId());

        // the commander of the briefing
        assertThat(debriefIds(ALPHA, DebriefFilter.all(), COMMANDER)).containsExactly(d1.getId());
        assertThat(debriefIds(ALPHA, DebriefFilter.all(), COMMANDER_2)).containsExactly(d3.getId(), d2.getId());
        // the handler of a confirmed registration
        assertThat(debriefIds(ALPHA, DebriefFilter.all(), PLAYER_B)).containsExactly(d2.getId());
        // neither a tentative registration nor an entry in the debrief team shows a debrief
        assertThat(debriefIds(ALPHA, DebriefFilter.all(), PLAYER_A)).isEmpty();
        assertThat(debriefIds(ALPHA, DebriefFilter.all(), PLAYER_C)).isEmpty();
        assertThat(debriefIds(ALPHA, DebriefFilter.all(), STRANGER)).isEmpty();

        Page<Debrief> second = debriefs.search(ALPHA, DebriefFilter.all(), null, new PageRequest(1, 2));
        assertThat(second.content()).extracting(Debrief::getId).containsExactly(d1.getId());
        assertThat(second.totalElements()).isEqualTo(3);
    }

    @Test
    void findsTheDebriefsOfBriefingsIncludingDeletedOnes() {
        Briefings world = briefingWorld();
        Debrief d1 = save(debrief(world.b1().getId(), day(1)));
        Debrief d5 = save(debrief(world.b3().getId(), day(5)).delete(CLOCK));

        assertThat(debriefs.findByBriefing(world.b1().getId())).map(Debrief::getId).contains(d1.getId());
        assertThat(debriefs.findByBriefing(world.b3().getId())).map(Debrief::getId).contains(d5.getId());
        assertThat(debriefs.findByBriefing(world.b2().getId())).isEmpty();
        assertThat(debriefs.findByBriefings(List.of(world.b1().getId(), world.b2().getId(), world.b3().getId())))
                .extracting(Debrief::getId).containsExactlyInAnyOrder(d1.getId(), d5.getId());
        assertThat(debriefs.findByBriefings(List.of(world.b2().getId()))).isEmpty();
    }

    // ---- reports ----

    /** The reports of {@link #reportWorld()}. */
    private record Reports(NoteToOperatives note, Report r1, Report r2, Report r3, Report r4) {
    }

    /**
     * Four reports: r1 (test-commander, A tentative, note), r2 (test-commander-2, B confirmed, note), r3
     * (test-commander-2, deleted, A confirmed, note), r4 (other faction, test-commander, A confirmed).
     */
    private Reports reportWorld() {
        NoteToOperatives note = save(note("Syn Note", day(0), ALPHA, BETA));
        Report r1 = save(report("Syn Report 1", ALPHA, COMMANDER, note.getId(), day(1),
                member(operativeA, ParticipationStatus.TENTATIVE)));
        Report r2 = save(report("Syn Report 2", ALPHA, COMMANDER_2, note.getId(), day(2),
                member(operativeB, ParticipationStatus.CONFIRMED)));
        Report r3 = save(report("Syn Report 3", ALPHA, COMMANDER_2, note.getId(), day(3),
                member(operativeA, ParticipationStatus.CONFIRMED)).delete(CLOCK));
        Report r4 = save(report("Syn Report 4", BETA, COMMANDER, null, day(4),
                member(operativeA, ParticipationStatus.CONFIRMED)));
        return new Reports(note, r1, r2, r3, r4);
    }

    @Test
    void searchesTheReportsOfAFactionByCommanderDatesDeletionAndViewer() {
        Reports world = reportWorld();

        // the latest date first
        assertThat(reportIds(ALPHA, ReportFilter.all(), null)).containsExactly(world.r2().getId(), world.r1().getId());
        assertThat(reportIds(BETA, ReportFilter.all(), null)).containsExactly(world.r4().getId());
        assertThat(reportIds(ALPHA, new ReportFilter(null, null, null, true), null))
                .containsExactly(world.r3().getId(), world.r2().getId(), world.r1().getId());
        assertThat(reportIds(ALPHA, ReportFilter.ofCommander(COMMANDER), null)).containsExactly(world.r1().getId());
        assertThat(reportIds(ALPHA, ReportFilter.ofCommander(null), null)).hasSize(2);
        assertThat(reportIds(ALPHA, new ReportFilter(null, day(2), null, false), null))
                .containsExactly(world.r2().getId());
        assertThat(reportIds(ALPHA, new ReportFilter(null, null, day(2), false), null))
                .containsExactly(world.r1().getId());
        assertThat(reportIds(ALPHA, new ReportFilter(null, day(1), day(3), true), null))
                .containsExactly(world.r2().getId(), world.r1().getId());

        // the commander, and the handler of a confirmed registration only
        assertThat(reportIds(ALPHA, ReportFilter.all(), COMMANDER)).containsExactly(world.r1().getId());
        assertThat(reportIds(ALPHA, ReportFilter.all(), PLAYER_B)).containsExactly(world.r2().getId());
        assertThat(reportIds(ALPHA, ReportFilter.all(), PLAYER_A)).isEmpty();
        assertThat(reportIds(ALPHA, ReportFilter.all(), STRANGER)).isEmpty();

        Page<Report> second = reports.search(ALPHA, ReportFilter.all(), null, new PageRequest(1, 1));
        assertThat(second.content()).extracting(Report::getId).containsExactly(world.r1().getId());
        assertThat(second.totalElements()).isEqualTo(2);
    }

    @Test
    void listsTheReportsOfAnOperativeInAllFactions() {
        Reports world = reportWorld();

        assertThat(ids(reports.findByParticipant(operativeA, false, null, ALL)))
                .containsExactly(world.r4().getId(), world.r1().getId());
        assertThat(ids(reports.findByParticipant(operativeA, true, null, ALL)))
                .containsExactly(world.r4().getId(), world.r3().getId(), world.r1().getId());
        // the handler sees the confirmed registrations only, the commander his reports
        assertThat(ids(reports.findByParticipant(operativeA, false, PLAYER_A, ALL)))
                .containsExactly(world.r4().getId());
        assertThat(ids(reports.findByParticipant(operativeA, true, COMMANDER, ALL)))
                .containsExactly(world.r4().getId(), world.r1().getId());
        assertThat(ids(reports.findByParticipant(operativeA, true, STRANGER, ALL))).isEmpty();
        // deleted reports only for their commander, not for the handler of a confirmed registration
        assertThat(ids(reports.findByParticipant(operativeA, true, COMMANDER_2, ALL)))
                .containsExactly(world.r3().getId());
        assertThat(ids(reports.findByParticipant(operativeA, true, PLAYER_A, ALL)))
                .containsExactly(world.r4().getId());
        assertThat(ids(reports.findByParticipant(operativeC, true, null, ALL))).isEmpty();
    }

    @Test
    void listsTheReportsThatAnswerANote() {
        Reports world = reportWorld();

        assertThat(ids(reports.findByNote(world.note().getId(), false, null, ALL)))
                .containsExactly(world.r2().getId(), world.r1().getId());
        assertThat(ids(reports.findByNote(world.note().getId(), true, null, ALL)))
                .containsExactly(world.r3().getId(), world.r2().getId(), world.r1().getId());
        assertThat(ids(reports.findByNote(world.note().getId(), true, PLAYER_B, ALL)))
                .containsExactly(world.r2().getId());
        assertThat(ids(reports.findByNote(world.note().getId(), true, COMMANDER_2, ALL)))
                .containsExactly(world.r3().getId(), world.r2().getId());
        assertThat(ids(reports.findByNote(world.note().getId(), false, STRANGER, ALL))).isEmpty();
        // deleted reports only for their commander, not for the handler of a confirmed registration
        assertThat(ids(reports.findByNote(world.note().getId(), true, COMMANDER, ALL)))
                .containsExactly(world.r1().getId());
        assertThat(ids(reports.findByNote(world.note().getId(), true, PLAYER_A, ALL))).isEmpty();
        assertThat(ids(reports.findByNote(UUID.randomUUID(), true, null, ALL))).isEmpty();
    }

    // ---- deleted entries ----

    @Test
    void deletedBriefingsAreListedForManagersAndForTheirCommandersOnly() {
        Briefings world = briefingWorld();
        BriefingFilter withDeleted = new BriefingFilter(null, null, null, null, true);

        // a manager (no viewer) sees all deleted briefings
        assertThat(briefingIds(ALPHA, withDeleted, null)).containsExactly(world.b1().getId(), world.b2().getId(),
                world.b3().getId(), world.b5().getId(), world.b6().getId(), world.b7().getId());
        // a commander sees the own deleted briefings, not those of another commander
        assertThat(briefingIds(ALPHA, withDeleted, COMMANDER))
                .containsExactly(world.b1().getId(), world.b3().getId(), world.b5().getId());
        assertThat(briefingIds(ALPHA, withDeleted, COMMANDER_2)).containsExactly(world.b2().getId(),
                world.b3().getId(), world.b6().getId(), world.b7().getId());
        // a handler sees no deleted briefing, even of a confirmed registration or of a published mission
        assertThat(briefingIds(ALPHA, withDeleted, PLAYER_A)).containsExactly(world.b1().getId(), world.b3().getId());
        assertThat(briefingIds(ALPHA, withDeleted, PLAYER_B)).containsExactly(world.b3().getId(), world.b6().getId());
        assertThat(briefingIds(ALPHA, withDeleted, STRANGER)).containsExactly(world.b3().getId());
    }

    @Test
    void deletedDebriefsAreListedForManagersAndForTheCommandersOfTheirBriefingsOnly() {
        Briefings world = briefingWorld();
        Debrief d1 = save(debrief(world.b1().getId(), day(1)));
        Debrief d2 = save(debrief(world.b6().getId(), day(2)));
        Debrief d5 = save(debrief(world.b3().getId(), day(5)).delete(CLOCK));
        Debrief d6 = save(debrief(world.b2().getId(), day(6)).delete(CLOCK));
        Debrief d7 = save(debrief(world.b7().getId(), day(7)).delete(CLOCK));
        DebriefFilter withDeleted = new DebriefFilter(null, true);

        assertThat(debriefIds(ALPHA, withDeleted, null))
                .containsExactly(d7.getId(), d6.getId(), d5.getId(), d2.getId(), d1.getId());
        assertThat(debriefIds(ALPHA, withDeleted, COMMANDER_2))
                .containsExactly(d7.getId(), d6.getId(), d5.getId(), d2.getId());
        assertThat(debriefIds(ALPHA, withDeleted, COMMANDER)).containsExactly(d1.getId());
        // the handler of the confirmed registration of b7 does not see its deleted debrief
        assertThat(debriefIds(ALPHA, withDeleted, PLAYER_B)).containsExactly(d2.getId());
        assertThat(debriefIds(ALPHA, DebriefFilter.all(), COMMANDER_2)).containsExactly(d2.getId());
    }

    @Test
    void deletedReportsAreListedForManagersAndForTheirCommandersOnly() {
        Reports world = reportWorld();
        Report own = save(report("Syn Report 5", ALPHA, COMMANDER, null, day(5),
                member(operativeB, ParticipationStatus.CONFIRMED)).delete(CLOCK));
        ReportFilter withDeleted = new ReportFilter(null, null, null, true);

        assertThat(reportIds(ALPHA, withDeleted, null))
                .containsExactly(own.getId(), world.r3().getId(), world.r2().getId(), world.r1().getId());
        // a commander sees the own deleted reports, not those of another commander
        assertThat(reportIds(ALPHA, withDeleted, COMMANDER)).containsExactly(own.getId(), world.r1().getId());
        assertThat(reportIds(ALPHA, withDeleted, COMMANDER_2))
                .containsExactly(world.r3().getId(), world.r2().getId());
        // a handler with a confirmed registration sees no deleted report
        assertThat(reportIds(ALPHA, withDeleted, PLAYER_A)).isEmpty();
        assertThat(reportIds(ALPHA, withDeleted, PLAYER_B)).containsExactly(world.r2().getId());
    }

    // ---- notes to operatives ----

    @Test
    void searchesTheNotesOfAFactionByTextDeletionAndPublication() {
        save(note("Syn Note Alpha", day(-2), ALPHA));
        save(note("Syn Note 50%_Off", day(5), ALPHA, BETA));
        save(note("Syn Note Deleted", day(-1), ALPHA).delete(CLOCK));
        save(note("Syn Note Beta", day(-3), BETA));
        save(note("Syn Note Aardvark", day(-2), ALPHA));

        // the latest publish date first, then by name
        assertThat(noteNames(ALPHA, NoteToOperativesFilter.all(), null))
                .containsExactly("Syn Note 50%_Off", "Syn Note Aardvark", "Syn Note Alpha");
        assertThat(noteNames(BETA, NoteToOperativesFilter.all(), null))
                .containsExactly("Syn Note 50%_Off", "Syn Note Beta");
        assertThat(noteNames(ALPHA, NoteToOperativesFilter.all(), BASE))
                .containsExactly("Syn Note Aardvark", "Syn Note Alpha");
        assertThat(noteNames(ALPHA, NoteToOperativesFilter.all(), day(-2)))
                .containsExactly("Syn Note Aardvark", "Syn Note Alpha");
        assertThat(noteNames(ALPHA, NoteToOperativesFilter.all(), day(-3))).isEmpty();
        assertThat(noteNames(ALPHA, new NoteToOperativesFilter(" NOTE ALPHA ", false), null))
                .containsExactly("Syn Note Alpha");
        assertThat(noteNames(ALPHA, new NoteToOperativesFilter("%_", false), null)).containsExactly("Syn Note 50%_Off");
        assertThat(noteNames(ALPHA, new NoteToOperativesFilter("e_a", false), null)).isEmpty();
        assertThat(noteNames(ALPHA, new NoteToOperativesFilter("", true), null))
                .containsExactly("Syn Note 50%_Off", "Syn Note Deleted", "Syn Note Aardvark", "Syn Note Alpha");

        Page<NoteToOperatives> second = notes.search(ALPHA, NoteToOperativesFilter.all(), null, new PageRequest(1, 2));
        assertThat(second.content()).extracting(NoteToOperatives::getName).containsExactly("Syn Note Alpha");
        assertThat(second.totalElements()).isEqualTo(3);
    }

    // ---- helpers ----

    private static OffsetDateTime day(final int days) {
        return BASE.plusDays(days);
    }

    private UUID operative(final UUID owner, final String name) {
        return operatives.save(Operative.newFor(ALPHA, owner, CLOCK).toBuilder().name(name).build()).getId();
    }

    private Mission save(final Mission mission) {
        return missions.save(mission, entry(HistoryOwnerType.MISSION, mission.getId(), ORGA, "Created"));
    }

    private Briefing save(final Briefing briefing) {
        return briefings.save(briefing, entry(HistoryOwnerType.BRIEFING, briefing.getId(), ORGA, "Created"));
    }

    private Debrief save(final Debrief debrief) {
        return debriefs.save(debrief, entry(HistoryOwnerType.DEBRIEF, debrief.getId(), ORGA, "Created"));
    }

    private Report save(final Report report) {
        return reports.save(report, entry(HistoryOwnerType.REPORT, report.getId(), ORGA, "Created"));
    }

    private NoteToOperatives save(final NoteToOperatives note) {
        return notes.save(note, entry(HistoryOwnerType.NOTE_TO_OPERATIVE, note.getId(), ORGA, "Created"));
    }

    private List<String> missionNames(final String faction, final MissionFilter filter, final boolean publishedOnly) {
        return missions.search(faction, filter, publishedOnly, ALL).content().stream().map(Mission::getName).toList();
    }

    private List<UUID> briefingIds(final String faction, final BriefingFilter filter, final UUID viewer) {
        return briefings.search(faction, filter, viewer, ALL).content().stream().map(Briefing::getId).toList();
    }

    private List<UUID> publicIds(final BriefingFilter filter) {
        return briefings.searchOfPublishedMissions(ALPHA, filter, ALL).content().stream().map(Briefing::getId)
                .toList();
    }

    private List<UUID> debriefIds(final String faction, final DebriefFilter filter, final UUID viewer) {
        return debriefs.search(faction, filter, viewer, ALL).content().stream().map(Debrief::getId).toList();
    }

    private List<UUID> reportIds(final String faction, final ReportFilter filter, final UUID viewer) {
        return reports.search(faction, filter, viewer, ALL).content().stream().map(Report::getId).toList();
    }

    private List<String> noteNames(final String faction, final NoteToOperativesFilter filter,
                                   final OffsetDateTime publishedBefore) {
        return notes.search(faction, filter, publishedBefore, ALL).content().stream()
                .map(NoteToOperatives::getName).toList();
    }

    private static List<UUID> ids(final Page<?> page) {
        return page.content().stream().map(CampaignSearchIT::idOf).toList();
    }

    private static UUID idOf(final Object item) {
        return item instanceof Briefing briefing ? briefing.getId() : ((Report) item).getId();
    }
}
