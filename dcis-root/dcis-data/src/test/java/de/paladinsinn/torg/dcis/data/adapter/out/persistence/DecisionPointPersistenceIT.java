/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointEvaluation;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointFilter;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeOperative;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeRow;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeSource;
import de.paladinsinn.torg.dcis.application.port.out.DecisionPointScope;
import de.paladinsinn.torg.dcis.data.DcisPersistenceTestSupport;
import de.paladinsinn.torg.dcis.data.mapper.DecisionPointEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.FactionXpEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.MissionEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.NoteToOperativesEntityMapper;
import de.paladinsinn.torg.dcis.data.mapper.ReportEntityMapper;
import de.paladinsinn.torg.dcis.data.repository.DecisionPointRepository;
import de.paladinsinn.torg.dcis.data.repository.FactionXpAccountRepository;
import de.paladinsinn.torg.dcis.data.repository.MissionRepository;
import de.paladinsinn.torg.dcis.data.repository.NoteToOperativesRepository;
import de.paladinsinn.torg.dcis.data.repository.ReportRepository;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.CampaignOutcome;
import de.paladinsinn.torg.dcis.domain.model.DebriefSuccess;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointState;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionAward;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.ReportSuccess;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.OffsetDateTime;
import java.time.Period;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import static de.paladinsinn.torg.dcis.data.CampaignTestData.ALPHA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BASE;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.BETA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.CLOCK;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.COMMANDER;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.ORGA;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_A;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_B;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.PLAYER_C;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.briefing;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.debrief;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.entry;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.member;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.mission;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.note;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.operativeDebrief;
import static de.paladinsinn.torg.dcis.data.CampaignTestData.report;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runs the persistence of the decision points, the computed assignment, the evaluation, and the XP accounts against
 * PostgreSQL (ADR-062): the window with both limits included, the end of a mission or note as start plus period, the
 * faction overlap, deleted objects, the counts per success level with the missions without result, the rows and
 * operatives with their filters, the paging, and the optimistic locking. Every rule is checked with states that give
 * different results. The data is synthetic and generated in the test (ADR-047).
 *
 * <p>The adapters are created here from the beans of the shared test context (ADR-050) and run in transactions of
 * the test, so that the context stays the same as in the other persistence tests.</p>
 */
class DecisionPointPersistenceIT extends DcisPersistenceTestSupport {
    private static final PageRequest ALL = new PageRequest(0, 50);
    /** The window of the scope: ten days from the base time, both limits included. */
    private static final OffsetDateTime FROM = BASE;
    private static final OffsetDateTime TO = BASE.plusDays(10);
    private static final DecisionPointScope SCOPE = new DecisionPointScope(FROM, TO, Set.of(ALPHA));

    @Autowired
    private EntityManager entityManager;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private DecisionPointRepository pointRepository;
    @Autowired
    private DecisionPointEntityMapper pointMapper;
    @Autowired
    private FactionXpAccountRepository accountRepository;
    @Autowired
    private FactionXpEntityMapper accountMapper;
    @Autowired
    private MissionRepository missionRepository;
    @Autowired
    private MissionEntityMapper missionMapper;
    @Autowired
    private ReportRepository reportRepository;
    @Autowired
    private ReportEntityMapper reportMapper;
    @Autowired
    private NoteToOperativesRepository noteRepository;
    @Autowired
    private NoteToOperativesEntityMapper noteMapper;
    @Autowired
    private JpaHistoryPersistenceAdapter history;
    @Autowired
    private JpaOperativePersistenceAdapter operatives;
    @Autowired
    private JpaFactionPersistenceAdapter factions;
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

    private TransactionTemplate transactions;
    private JpaDecisionPointPersistenceAdapter points;
    private JpaDecisionPointAssignmentAdapter assignments;
    private JpaFactionXpPersistenceAdapter accounts;

    @BeforeEach
    void createAdapters() {
        cleanUpDecisionPoints();
        transactions = new TransactionTemplate(transactionManager);
        points = new JpaDecisionPointPersistenceAdapter(pointRepository, pointMapper, history);
        assignments = new JpaDecisionPointAssignmentAdapter(entityManager, missionRepository, missionMapper,
                reportRepository, reportMapper, noteRepository, noteMapper);
        accounts = new JpaFactionXpPersistenceAdapter(accountRepository, accountMapper, history);
    }

    /** The shared cleanup of the base class does not know the tables of the decision points. */
    @AfterEach
    void cleanUpDecisionPoints() {
        jdbc.update("DELETE FROM dcis_decision_point");
        jdbc.update("DELETE FROM dcis_faction_xp");
    }

    private <T> T inTransaction(final Supplier<T> work) {
        return transactions.execute(status -> work.get());
    }

    // ---- assignment of missions ----

    @Test
    void missionsAreAssignedByTheirEndInTheWindowAndByTheirFactions() {
        // the end is start plus period (3 months): both limits of the window are included
        Mission atStart = save(mission("Syn End At Start", FROM.minusMonths(3), true, ALPHA));
        Mission atTarget = save(mission("Syn End At Target", TO.minusMonths(3), true, ALPHA, BETA));
        save(mission("Syn Ends Before", FROM.minusMonths(3).minusSeconds(1), true, ALPHA));
        save(mission("Syn Ends After", TO.minusMonths(3).plusSeconds(1), true, ALPHA));
        save(mission("Syn Other Faction", FROM.minusMonths(3).plusDays(1), true, BETA));
        save(mission("Syn Deleted", FROM.minusMonths(3).plusDays(1), true, ALPHA).delete(CLOCK));
        Mission draft = save(mission("Syn Draft", FROM.minusMonths(3).plusDays(2), false, ALPHA));
        Mission weeks = save(mission("Syn Two Weeks", FROM.minusDays(13), true, ALPHA).toBuilder()
                .period(Period.ofWeeks(2)).build());

        Page<Mission> all = inTransaction(() -> assignments.missions(SCOPE, false, ALL));
        Page<Mission> published = inTransaction(() -> assignments.missions(SCOPE, true, ALL));

        // the latest start first
        assertThat(all.content()).extracting(Mission::getId)
                .containsExactly(weeks.getId(), atTarget.getId(), draft.getId(), atStart.getId());
        assertThat(all.content().get(1).getFactions()).containsExactlyInAnyOrder(ALPHA, BETA);
        assertThat(published.content()).extracting(Mission::getName)
                .containsExactly("Syn Two Weeks", "Syn End At Target", "Syn End At Start");
        assertThat(inTransaction(() -> assignments.missions(
                new DecisionPointScope(FROM, TO, Set.of(BETA)), false, ALL)).content())
                .extracting(Mission::getName).containsExactly("Syn End At Target", "Syn Other Faction");

        Page<Mission> second = inTransaction(() -> assignments.missions(SCOPE, false, new PageRequest(1, 3)));
        assertThat(second.content()).extracting(Mission::getId).containsExactly(atStart.getId());
        assertThat(second.totalElements()).isEqualTo(4);
    }

    @Test
    void reportsAreAssignedByTheirDateAndTheirFaction() {
        Report atStart = save(report("Syn At Start", ALPHA, COMMANDER, null, FROM));
        Report atTarget = save(report("Syn At Target", ALPHA, COMMANDER, null, TO));
        save(report("Syn Before", ALPHA, COMMANDER, null, FROM.minusSeconds(1)));
        save(report("Syn After", ALPHA, COMMANDER, null, TO.plusSeconds(1)));
        save(report("Syn Other Faction", BETA, COMMANDER, null, FROM.plusDays(1)));
        save(report("Syn Deleted", ALPHA, COMMANDER, null, FROM.plusDays(1)).delete(CLOCK));

        Page<Report> result = inTransaction(() -> assignments.reports(SCOPE, ALL));

        assertThat(result.content()).extracting(Report::getId).containsExactly(atTarget.getId(), atStart.getId());
        assertThat(result.content().getFirst().getCommanderName()).isEqualTo("SYN Commander");
        assertThat(result.totalElements()).isEqualTo(2);
    }

    @Test
    void notesToOperativesAreAssignedByTheirEndAndTheirFactions() {
        // the end of a note is start plus period (1 month)
        NoteToOperatives atStart = save(note("Syn Note At Start", FROM.minusMonths(1), ALPHA));
        NoteToOperatives atTarget = save(note("Syn Note At Target", TO.minusMonths(1), ALPHA, BETA));
        save(note("Syn Note Before", FROM.minusMonths(1).minusSeconds(1), ALPHA));
        save(note("Syn Note After", TO.minusMonths(1).plusSeconds(1), ALPHA));
        save(note("Syn Note Other", FROM.minusMonths(1).plusDays(1), BETA));
        save(note("Syn Note Deleted", FROM.minusMonths(1).plusDays(1), ALPHA).delete(CLOCK));

        Page<NoteToOperatives> result = inTransaction(() -> assignments.notes(SCOPE, ALL));

        assertThat(result.content()).extracting(NoteToOperatives::getId)
                .containsExactly(atTarget.getId(), atStart.getId());
    }

    // ---- evaluation ----

    /** The ids of {@link #evaluationWorld()}. */
    private record World(Mission played, Briefing good, Briefing success, Report succeeded, Report failed,
                         UUID operativeA, UUID operativeB, UUID operativeC) {
    }

    /**
     * Three assigned missions: "played" with an alpha debrief GOOD (operatives A and B), an alpha debrief SUCCESS, a
     * beta debrief, a debrief of a deleted briefing, and a deleted debrief; "unplayed" without briefings; "elsewhere"
     * with a beta debrief only. Three assigned reports: SUCCESS (C confirmed with GOOD, A tentative), FAILED twice; and one
     * report of another faction.
     */
    private World evaluationWorld() {
        UUID operativeA = operative(PLAYER_A, "Syn-A");
        UUID operativeB = operative(PLAYER_B, "Syn-B");
        UUID operativeC = operative(PLAYER_C, "Syn-C");
        Mission played = save(mission("Syn Played", FROM.minusMonths(3).plusDays(1), true, ALPHA, BETA));
        save(mission("Syn Unplayed", FROM.minusMonths(3).plusDays(2), false, ALPHA));
        Mission elsewhere = save(mission("Syn Elsewhere", FROM.minusMonths(3).plusDays(3), true, ALPHA, BETA));
        Briefing good = save(briefing(played.getId(), ALPHA, COMMANDER, FROM.plusDays(1)));
        save(debrief(good.getId(), BASE, operativeDebrief(operativeA), operativeDebrief(operativeB)));
        Briefing success = save(briefing(played.getId(), ALPHA, COMMANDER, FROM.plusDays(2)));
        save(debrief(success.getId(), BASE).toBuilder().success(DebriefSuccess.SUCCESS).build());
        Briefing beta = save(briefing(played.getId(), BETA, COMMANDER, FROM.plusDays(3)));
        save(debrief(beta.getId(), BASE).toBuilder().success(DebriefSuccess.OUTSTANDING).build());
        Briefing deletedBriefing = save(briefing(played.getId(), ALPHA, COMMANDER, FROM.plusDays(4)).delete(CLOCK));
        save(debrief(deletedBriefing.getId(), BASE));
        Briefing deletedDebrief = save(briefing(played.getId(), ALPHA, COMMANDER, FROM.plusDays(5)));
        save(debrief(deletedDebrief.getId(), BASE).delete(CLOCK));
        Briefing betaOnly = save(briefing(elsewhere.getId(), BETA, COMMANDER, FROM.plusDays(1)));
        save(debrief(betaOnly.getId(), BASE));
        Report succeeded = save(report("Syn Report Success", ALPHA, COMMANDER, null, FROM.plusDays(6),
                member(operativeC, ParticipationStatus.CONFIRMED).withDebrief("Synthetic report debrief.", ReportSuccess.GOOD),
                member(operativeA, ParticipationStatus.TENTATIVE)));
        Report failed = save(report("Syn Report Failed", ALPHA, COMMANDER, null, FROM.plusDays(7))
                .toBuilder().success(ReportSuccess.FAILED).build());
        save(report("Syn Report Failed Too", ALPHA, COMMANDER, null, FROM.plusDays(8))
                .toBuilder().success(ReportSuccess.FAILED).build());
        save(report("Syn Report Beta", BETA, COMMANDER, null, FROM.plusDays(6)));
        return new World(played, good, success, succeeded, failed, operativeA, operativeB, operativeC);
    }

    @Test
    void theEvaluationCountsTheDebriefsReportsAndMissionsWithoutResult() {
        evaluationWorld();

        DecisionPointEvaluation result = inTransaction(() -> assignments.evaluation(SCOPE));

        assertThat(result.debriefs()).containsEntry(DebriefSuccess.GOOD, 1L)
                .containsEntry(DebriefSuccess.SUCCESS, 1L).containsEntry(DebriefSuccess.OUTSTANDING, 0L);
        assertThat(result.missionsWithoutResult()).isEqualTo(2);
        assertThat(result.reports()).containsEntry(ReportSuccess.FAILED, 2L).containsEntry(ReportSuccess.SUCCESS, 1L)
                .containsEntry(ReportSuccess.GOOD, 0L);
        assertThat(result.missionTotal()).isEqualTo(4);
        assertThat(result.reportTotal()).isEqualTo(3);
        // with both factions, the beta debriefs count, and every mission has a result
        DecisionPointEvaluation both = inTransaction(() -> assignments.evaluation(
                new DecisionPointScope(FROM, TO, Set.of(ALPHA, BETA))));
        assertThat(both.debriefs()).containsEntry(DebriefSuccess.OUTSTANDING, 1L).containsEntry(DebriefSuccess.GOOD, 2L);
        assertThat(both.missionsWithoutResult()).isEqualTo(1);
        assertThat(both.reportTotal()).isEqualTo(4);
        assertThat(inTransaction(() -> assignments.evaluation(
                new DecisionPointScope(TO.plusDays(100), TO.plusDays(101), Set.of(ALPHA)))).missionTotal()).isZero();
    }

    @Test
    void theRowsListTheDebriefsAndReportsWithTheirFilters() {
        World world = evaluationWorld();

        Page<OutcomeRow> all = inTransaction(() -> assignments.outcomes(SCOPE, OutcomeFilter.all(), ALL));

        // the latest date first
        assertThat(all.content()).extracting(OutcomeRow::name).containsExactly("Syn Report Failed Too",
                "Syn Report Failed", "Syn Report Success", "Syn Played", "Syn Played");
        OutcomeRow debriefRow = all.content().get(3);
        assertThat(debriefRow.source()).isEqualTo(OutcomeSource.MISSION);
        assertThat(debriefRow.target()).isEqualTo(world.played().getId());
        assertThat(debriefRow.briefing()).isEqualTo(world.success().getId());
        assertThat(debriefRow.outcome()).isEqualTo(CampaignOutcome.SUCCESS);
        assertThat(debriefRow.faction()).isEqualTo(ALPHA);
        assertThat(debriefRow.date()).isEqualTo(FROM.plusDays(2));
        OutcomeRow reportRow = all.content().get(2);
        assertThat(reportRow.source()).isEqualTo(OutcomeSource.REPORT);
        assertThat(reportRow.id()).isEqualTo(world.succeeded().getId()).isEqualTo(reportRow.target());
        assertThat(reportRow.briefing()).isNull();

        assertThat(rows(new OutcomeFilter(null, OutcomeSource.MISSION, null))).hasSize(2);
        assertThat(rows(new OutcomeFilter(null, OutcomeSource.REPORT, null))).hasSize(3);
        assertThat(rows(new OutcomeFilter(CampaignOutcome.FAILED, null, null))).extracting(OutcomeRow::source)
                .containsOnly(OutcomeSource.REPORT).hasSize(2);
        assertThat(rows(new OutcomeFilter(CampaignOutcome.GOOD, null, null))).extracting(OutcomeRow::briefing)
                .containsExactly(world.good().getId());
        assertThat(rows(new OutcomeFilter(null, null, world.played().getId()))).hasSize(2);
        assertThat(rows(new OutcomeFilter(CampaignOutcome.FAILED, OutcomeSource.REPORT, world.failed().getId())))
                .extracting(OutcomeRow::id).containsExactly(world.failed().getId());
        assertThat(rows(new OutcomeFilter(CampaignOutcome.FAILED, OutcomeSource.MISSION, null))).isEmpty();

        Page<OutcomeRow> second = inTransaction(() -> assignments.outcomes(SCOPE, OutcomeFilter.all(),
                new PageRequest(2, 2)));
        assertThat(second.content()).hasSize(1);
        assertThat(second.totalElements()).isEqualTo(5);
    }

    @Test
    void theOperativesAreThoseOfTheRowsFilteredByTheirOwnSuccessLevel() {
        World world = evaluationWorld();

        Page<OutcomeOperative> all = inTransaction(() -> assignments.operatives(SCOPE, OutcomeFilter.all(), ALL));

        // the tentative registration of A for the report does not count; the newest row first, then by name
        assertThat(all.content()).extracting(OutcomeOperative::name).containsExactly("Syn-C", "Syn-A", "Syn-B");
        assertThat(all.totalElements()).isEqualTo(3);
        OutcomeOperative c = all.content().getFirst();
        assertThat(c.operative()).isEqualTo(world.operativeC());
        assertThat(c.faction()).isEqualTo(ALPHA);
        assertThat(c.row().id()).isEqualTo(world.succeeded().getId());
        assertThat(c.success()).isEqualTo(CampaignOutcome.GOOD);
        assertThat(all.content().get(1).success()).isEqualTo(CampaignOutcome.OUTSTANDING);
        // the debrief says GOOD, the debriefs of the operatives say OUTSTANDING: the filter applies the success level
        // of the operative itself (F28), not the result of the row
        assertThat(operatives(new OutcomeFilter(CampaignOutcome.OUTSTANDING, null, null)))
                .extracting(OutcomeOperative::operative).containsExactly(world.operativeA(), world.operativeB());
        assertThat(operatives(new OutcomeFilter(CampaignOutcome.GOOD, null, null)))
                .extracting(OutcomeOperative::operative).containsExactly(world.operativeC());
        assertThat(operatives(new OutcomeFilter(CampaignOutcome.SUCCESS, null, null))).isEmpty();
        assertThat(operatives(new OutcomeFilter(CampaignOutcome.GOOD, OutcomeSource.MISSION, null))).isEmpty();
        assertThat(inTransaction(() -> assignments.operatives(SCOPE,
                new OutcomeFilter(CampaignOutcome.OUTSTANDING, null, null), new PageRequest(1, 1))).totalElements())
                .isEqualTo(2);
        assertThat(operatives(new OutcomeFilter(null, OutcomeSource.REPORT, null)))
                .extracting(OutcomeOperative::operative).containsExactly(world.operativeC());
        assertThat(operatives(new OutcomeFilter(null, null, world.played().getId()))).hasSize(2);

        Page<OutcomeOperative> second = inTransaction(() -> assignments.operatives(SCOPE, OutcomeFilter.all(),
                new PageRequest(1, 2)));
        assertThat(second.content()).extracting(OutcomeOperative::name).containsExactly("Syn-B");
    }

    // ---- decision points ----

    @Test
    void aDecisionPointIsStoredWithItsFactionsAndItsRating() {
        UUID image = UUID.randomUUID();
        DecisionPoint created = save(point("Syn Point", TO, ALPHA, BETA).toBuilder().image(image).build());

        DecisionPoint read = points.findById(created.getId()).orElseThrow();
        assertThat(read.getVersion()).isZero();
        assertThat(read.getFactions()).containsExactly(ALPHA, BETA);
        assertThat(read.getImage()).isEqualTo(image);
        assertThat(read.getLongText()).isEqualTo("Synthetic world history.");
        assertThat(read.isRated()).isFalse();
        assertThat(read.getAwards()).isEmpty();

        DecisionPoint rated = save(read.withRating(
                List.of(new FactionAward(ALPHA, 3, 13), new FactionAward(BETA, 0, 0)), CLOCK));
        assertThat(rated.getVersion()).isEqualTo(1);
        DecisionPoint reread = points.findById(created.getId()).orElseThrow();
        assertThat(reread.getRated()).isAtSameInstantAs(BASE);
        assertThat(reread.getAwards()).containsExactly(new FactionAward(ALPHA, 3, 13), new FactionAward(BETA, 0, 0));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE owner_type = 'DECISION_POINT'"
                + " AND owner_id = ?", Long.class, created.getId())).isEqualTo(2);

        // a change of the factions replaces the rows
        DecisionPoint changed = save(reread.toBuilder().clearFactions().faction(BETA).faction("syn-gamma").build());
        assertThat(points.findById(changed.getId()).orElseThrow().getFactions()).containsExactly(BETA, "syn-gamma");
        assertThat(points.findById(UUID.randomUUID())).isEmpty();
    }

    @Test
    void anOutdatedVersionOfADecisionPointIsRefused() {
        DecisionPoint created = save(point("Syn Point", TO, ALPHA));
        save(created.toBuilder().name("Syn Changed").build());

        assertThatThrownBy(() -> save(created.toBuilder().name("Syn Stale").build()))
                .isInstanceOfSatisfying(ConcurrentChangeException.class,
                        error -> assertThat(error.getType()).isEqualTo(HistoryOwnerType.DECISION_POINT));
        assertThat(points.findById(created.getId()).orElseThrow().getName()).isEqualTo("Syn Changed");
        // without a version the check is skipped
        assertThat(save(created.toBuilder().version(null).name("Syn Forced").build()).getVersion()).isEqualTo(2);
    }

    @Test
    void theSearchFiltersByFactionTextStateRatingAndDeletion() {
        save(point("Syn Open", BASE.plusDays(5), ALPHA));
        save(point("Syn Due", BASE, ALPHA, BETA));
        save(point("Syn Rated", BASE.minusDays(5), BETA).withRating(List.of(new FactionAward(BETA, 1, 1)), CLOCK));
        save(point("Syn 100%_Deleted", BASE.minusDays(6), ALPHA).delete(CLOCK));

        assertThat(names(DecisionPointFilter.all(), false)).containsExactly("Syn Open", "Syn Due", "Syn Rated");
        assertThat(names(DecisionPointFilter.all(), true)).containsExactly("Syn Rated");
        assertThat(names(new DecisionPointFilter(null, ALPHA, null, false), false)).containsExactly("Syn Open",
                "Syn Due");
        assertThat(names(new DecisionPointFilter(null, ALPHA, null, true), false)).containsExactly("Syn Open",
                "Syn Due", "Syn 100%_Deleted");
        assertThat(names(new DecisionPointFilter(" DUE ", null, null, false), false)).containsExactly("Syn Due");
        assertThat(names(new DecisionPointFilter("0%_", null, null, true), false)).containsExactly("Syn 100%_Deleted");
        assertThat(names(new DecisionPointFilter(" ", null, null, false), false)).hasSize(3);
        // at the target time exactly, a point is due
        assertThat(names(new DecisionPointFilter(null, null, DecisionPointState.OPEN, false), false))
                .containsExactly("Syn Open");
        assertThat(names(new DecisionPointFilter(null, null, DecisionPointState.DUE, false), false))
                .containsExactly("Syn Due");
        assertThat(names(new DecisionPointFilter(null, BETA, DecisionPointState.RATED, false), true))
                .containsExactly("Syn Rated");

        Page<DecisionPoint> second = points.search(DecisionPointFilter.all(), false, BASE, new PageRequest(1, 2));
        assertThat(second.content()).extracting(DecisionPoint::getName).containsExactly("Syn Rated");
        assertThat(second.totalElements()).isEqualTo(3);
    }

    // ---- XP accounts ----

    @Test
    void anXpAccountIsCreatedAndChangedWithItsVersion() {
        UUID faction = faction("syn-xp");

        FactionXp created = save(FactionXp.empty(faction, "syn-xp").book(5, CLOCK));
        FactionXp changed = save(created.book(-2, CLOCK));

        assertThat(created.getVersion()).isZero();
        assertThat(created.getSlug()).isEqualTo("syn-xp");
        assertThat(changed.getVersion()).isEqualTo(1);
        assertThat(accounts.find(faction).orElseThrow().getBalance()).isEqualTo(3);
        assertThat(accounts.find(faction).orElseThrow().getSlug()).isNull();
        assertThat(accounts.findAll()).extracting(FactionXp::getFaction).containsExactly(faction);
        assertThat(accounts.find(UUID.randomUUID())).isEmpty();
        // the creation of the faction wrote its own entry before the two bookings
        assertThat(jdbc.queryForObject("SELECT count(*) FROM history_entry WHERE owner_type = 'FACTION'"
                + " AND owner_id = ? AND data = 'Booked'", Long.class, faction)).isEqualTo(2);
    }

    @Test
    void anOutdatedXpAccountIsRefused() {
        UUID faction = faction("syn-xp");
        FactionXp created = save(FactionXp.empty(faction, "syn-xp").book(5, CLOCK));
        save(created.book(1, CLOCK));

        assertThatThrownBy(() -> save(created.book(2, CLOCK)))
                .isInstanceOfSatisfying(ConcurrentChangeException.class,
                        error -> assertThat(error.getType()).isEqualTo(HistoryOwnerType.FACTION));
        // a second creation of the same account is refused as well
        assertThatThrownBy(() -> save(FactionXp.empty(faction, "syn-xp").book(1, CLOCK)))
                .isInstanceOf(ConcurrentChangeException.class);
        assertThat(accounts.find(faction).orElseThrow().getBalance()).isEqualTo(6);
    }

    @Test
    void theAccountGoesWithItsFaction() {
        UUID faction = faction("syn-xp");
        save(FactionXp.empty(faction, "syn-xp").book(5, CLOCK));

        jdbc.update("DELETE FROM dcis_faction WHERE id = ?", faction);

        assertThat(accounts.find(faction)).isEmpty();
    }

    // ---- helpers ----

    private List<OutcomeRow> rows(final OutcomeFilter filter) {
        return inTransaction(() -> assignments.outcomes(SCOPE, filter, ALL)).content();
    }

    private List<OutcomeOperative> operatives(final OutcomeFilter filter) {
        return inTransaction(() -> assignments.operatives(SCOPE, filter, ALL)).content();
    }

    private List<String> names(final DecisionPointFilter filter, final boolean ratedOnly) {
        return points.search(filter, ratedOnly, BASE, ALL).content().stream().map(DecisionPoint::getName).toList();
    }

    private static DecisionPoint point(final String name, final OffsetDateTime target, final String... slugs) {
        return DecisionPoint.builder()
                .id(UUID.randomUUID())
                .created(BASE)
                .modified(BASE)
                .name(name)
                .shortDescription("Synthetic short description.")
                .longText("Synthetic world history.")
                .earliestStart(target.minusDays(30))
                .target(target)
                .factions(List.of(slugs))
                .build();
    }

    private UUID operative(final UUID owner, final String name) {
        return operatives.save(Operative.newFor(ALPHA, owner, CLOCK).toBuilder().name(name).build()).getId();
    }

    private UUID faction(final String slug) {
        Faction faction = Faction.newFor(slug, "SYN " + slug, null, Faction.DEFAULT_COSM, Faction.DEFAULT_COSM_ID,
                null, CLOCK);
        return factions.save(faction, entry(HistoryOwnerType.FACTION, faction.getId(), ORGA, "Created")).getId();
    }

    private DecisionPoint save(final DecisionPoint point) {
        return inTransaction(() -> points.save(point,
                entry(HistoryOwnerType.DECISION_POINT, point.getId(), ORGA, "Saved")));
    }

    private FactionXp save(final FactionXp account) {
        return inTransaction(() -> accounts.save(account,
                entry(HistoryOwnerType.FACTION, account.getFaction(), ORGA, "Booked")));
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
}
