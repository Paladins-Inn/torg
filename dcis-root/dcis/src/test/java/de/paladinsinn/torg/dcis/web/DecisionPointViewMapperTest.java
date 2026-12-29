/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointEvaluation;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeOperative;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeRow;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeSource;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointState;
import de.paladinsinn.torg.dcis.domain.model.FactionAward;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.chart.PieChart;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.ChartRow;
import de.paladinsinn.torg.dcis.web.model.DecisionPointDetailView;
import de.paladinsinn.torg.dcis.web.model.DecisionPointFormInput;
import de.paladinsinn.torg.dcis.web.model.DecisionPointFormView;
import de.paladinsinn.torg.dcis.web.model.DecisionPointListView;
import de.paladinsinn.torg.dcis.web.model.DecisionPointRatingView;
import de.paladinsinn.torg.dcis.web.model.EvaluationView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.LinkListView;
import de.paladinsinn.torg.dcis.web.model.Option;
import de.paladinsinn.torg.dcis.web.model.OutcomeListView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The view models of the pages of the decision points (ADR-062): tiles, list, detail with the tabs of each role, the
 * evaluation with its charts and tables (D8), the lists and filters of the tabs (F28), the form, and the rating form.
 * All data is synthetic.
 */
class DecisionPointViewMapperTest {
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 24, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final String ALPHA = "delphi-council";
    private static final String BETA = "other-faction";
    private static final OperativeCaller ANONYMOUS = OperativeCaller.anonymous();
    private static final OperativeCaller ORGA = new OperativeCaller("orga", java.util.Set.of("ORGA"));
    private static final OperativeCaller JUDGE = new OperativeCaller("judge", java.util.Set.of("JUDGE"));

    private final MessageLocalizer t = TestLocalizer.create();
    private final HistoryQuery history = mock(HistoryQuery.class);
    private final CatalogReferencePort catalog = mock(CatalogReferencePort.class);
    private DecisionPointViewMapper mapper;
    private Frame frame;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        when(catalog.factions()).thenReturn(List.of(ALPHA, BETA));
        when(catalog.factionNames()).thenReturn(Map.of(BETA, "Other Faction"));
        when(history.defaultText(HistoryOwnerType.DECISION_POINT, HistoryAction.CREATED))
                .thenReturn("Created world history");
        when(history.defaultText(HistoryOwnerType.DECISION_POINT, HistoryAction.MODIFIED))
                .thenReturn("Modified world history");
        mapper = new DecisionPointViewMapper(t, new Factions(catalog, ALPHA), new FormDates(new TorgI18nProperties()),
                new ArticleRenderer(), history);
        frame = new Frame(t, "/ctx", ALPHA, new Brand("DCIS", null), List.of(), List.of(), true, true, "orga", null,
                "/ctx/history", List.of());
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static DecisionPoint point(final boolean rated) {
        DecisionPoint.DecisionPointBuilder builder = DecisionPoint.builder()
                .id(UUID.fromString("00000000-0000-4000-8000-00000000d001")).version(3).name("SYN Point")
                .shortDescription("SYN short").longText("## History\n\n<script>x()</script>Text")
                .image(UUID.fromString("00000000-0000-4000-8000-00000000e001"))
                .earliestStart(NOW.minusMonths(3)).target(NOW.minusDays(1)).faction(BETA).faction(ALPHA)
                .created(NOW).modified(NOW);
        if (rated) {
            builder.rated(NOW).award(new FactionAward(BETA, 1200, 1300)).award(new FactionAward(ALPHA, 2, 12));
        }
        return builder.build();
    }

    private DecisionPointViewMapper.DetailParts parts(final DecisionPoint point, final boolean readsAll) {
        return new DecisionPointViewMapper.DetailParts(point, point.isRated() ? DecisionPointState.RATED
                : DecisionPointState.DUE, DecisionPointEvaluation.empty(), "details",
                mapper.missions(frame, point.getId(), new Page<>(List.of(), 0, 10, 0)),
                readsAll ? mapper.reports(frame, point.getId(), new Page<>(List.of(), 0, 10, 0)) : null,
                null, readsAll ? mapper.rows(frame, point.getId(), OutcomeFilter.all(), new Page<>(List.of(), 0, 10, 0),
                new DecisionPointViewMapper.Targets(Map.of(), Map.of())) : null, null);
    }

    @Test
    void theTileShowsImageTargetAndState() {
        var tile = mapper.tile(frame, point(true), DecisionPointState.RATED);

        assertThat(tile.url()).isEqualTo("/ctx/history/00000000-0000-4000-8000-00000000d001");
        assertThat(tile.imageSrc()).isEqualTo("/ctx/images/00000000-0000-4000-8000-00000000e001");
        assertThat(tile.state()).isEqualTo("rated");
        assertThat(tile.stateLabel()).isEqualTo("Rated");
        assertThat(tile.shortDescription()).isEqualTo("SYN short");
        assertThat(tile.factions()).isEqualTo("Delphi Council, Other Faction");
        assertThat(tile.deleted()).isFalse();
        assertThat(mapper.tile(frame, point(false).toBuilder().image(null).build(), DecisionPointState.OPEN).imageSrc())
                .isNull();
    }

    @Test
    void theListOffersEveryStateToReadersOfEverythingAndRatedOnlyToOthers() {
        Page<DecisionPoint> page = new Page<>(List.of(point(true)), 0, 12, 13);

        DecisionPointListView judged = mapper.list(frame, "SYN", BETA, DecisionPointState.DUE, true, page,
                point -> DecisionPointState.RATED, JUDGE);
        assertThat(judged.states()).extracting(Option::value).containsExactly("", "open", "due", "rated");
        assertThat(judged.states()).filteredOn(Option::selected).extracting(Option::value).containsExactly("due");
        assertThat(judged.mayIncludeDeleted()).isTrue();
        assertThat(judged.canCreate()).isFalse();
        assertThat(judged.paging().nextUrl())
                .isEqualTo("/ctx/history?q=SYN&faction=other-faction&state=due&includeDeleted=true&page=2");
        assertThat(judged.factions()).extracting(Option::value).containsExactly("", ALPHA, BETA);
        assertThat(judged.factions()).filteredOn(Option::selected).extracting(Option::value).containsExactly(BETA);

        DecisionPointListView open = mapper.list(frame, null, null, null, false, page,
                point -> DecisionPointState.RATED, ANONYMOUS);
        assertThat(open.factions().getFirst().selected()).isTrue();
        assertThat(open.states()).extracting(Option::value).containsExactly("", "rated");
        assertThat(open.states().getFirst().selected()).isTrue();
        assertThat(open.mayIncludeDeleted()).isFalse();
        assertThat(mapper.list(frame, null, null, null, false, page, point -> DecisionPointState.RATED, ORGA)
                .canCreate())
                .isTrue();
    }

    @Test
    void theDetailShowsTheSanitisedHistoryAndTheAwardsAndOffersTheRatingToManagers() {
        DecisionPointDetailView managed = mapper.detail(frame, parts(point(true), true), ORGA, List.of("error"));

        assertThat(managed.longTextHtml()).contains("<h2>History</h2>").doesNotContain("script");
        assertThat(managed.awards()).extracting("faction", "xp", "balanceAfter")
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Delphi Council", "2", "12"),
                        org.assertj.core.groups.Tuple.tuple("Other Faction", "1,200", "1,300"));
        assertThat(managed.awards().getFirst().url()).isEqualTo("/ctx/factions/delphi-council");
        assertThat(managed.factions()).isEqualTo("Delphi Council, Other Faction");
        assertThat(managed.rated()).isNotNull();
        assertThat(managed.canManage()).isTrue();
        assertThat(managed.canRate()).isTrue();
        assertThat(managed.readsAll()).isTrue();
        assertThat(managed.errors()).containsExactly("error");

        DecisionPointDetailView open = mapper.detail(frame, parts(point(true), false), ANONYMOUS, List.of());
        assertThat(open.canManage()).isFalse();
        assertThat(open.canRate()).isFalse();
        assertThat(open.readsAll()).isFalse();
        assertThat(open.reports()).isNull();

        DecisionPoint empty = point(false).toBuilder().longText(" ").clearFactions().build();
        DecisionPointDetailView unrated = mapper.detail(frame, new DecisionPointViewMapper.DetailParts(empty,
                DecisionPointState.OPEN, DecisionPointEvaluation.empty(), "missions", null, null, null, null, null),
                ORGA, List.of());
        assertThat(unrated.longTextHtml()).isNull();
        DecisionPointDetailView withoutText = mapper.detail(frame, new DecisionPointViewMapper.DetailParts(
                empty.toBuilder().longText(null).build(), DecisionPointState.OPEN, DecisionPointEvaluation.empty(),
                "missions", null, null, null, null, null), ORGA, List.of());
        assertThat(withoutText.longTextHtml()).isNull();
        assertThat(unrated.rated()).isNull();
        assertThat(unrated.factions()).isEqualTo("-");
        assertThat(unrated.canRate()).as("an open point is not rated yet").isFalse();
        DecisionPointDetailView deleted = mapper.detail(frame, parts(point(true).delete(java.time.Clock.systemUTC()),
                true), ORGA, List.of());
        assertThat(deleted.canRate()).isFalse();
        assertThat(deleted.deleted()).isTrue();
    }

    @Test
    void theEvaluationHasTwoChartsAndTheMissionsWithoutResultAsTableRowOnly() {
        EvaluationView view = mapper.evaluation(UUID.fromString("00000000-0000-4000-8000-00000000d002"),
                new DecisionPointEvaluation(Map.of(OutcomeLevel.SUCCESS, 2L, OutcomeLevel.GOOD, 1L,
                        OutcomeLevel.OUTSTANDING, 1L), 1, Map.of(OutcomeLevel.FAILED, 1L, OutcomeLevel.SUCCESS, 3L)));

        assertThat(view.debriefRows()).extracting(ChartRow::key)
                .containsExactly("failed", "success", "good", "outstanding", "without-result");
        assertThat(view.debriefRows()).extracting(ChartRow::count).containsExactly("0", "2", "1", "1", "1");
        assertThat(view.debriefRows()).extracting(ChartRow::percent).containsExactly("0%", "50%", "25%", "25%", null);
        assertThat(view.missionTotal()).isEqualTo("5");
        assertThat(view.debriefChart()).contains("role=\"img\"", "dcis-chart-debriefs-00000000-0000-4000-8000-00000000d002",
                "Results of the debriefs of the missions", "50% (2)").doesNotContain("Without result");
        assertThat(view.reportRows()).extracting(ChartRow::key).containsExactly("failed", "success", "good",
                "outstanding");
        assertThat(view.reportRows()).extracting(ChartRow::percent).containsExactly("25%", "75%", "0%", "0%");
        assertThat(view.reportTotal()).isEqualTo("4");
        assertThat(view.reportChart()).contains("Failed", "25% (1)");

        EvaluationView empty = mapper.evaluation(UUID.randomUUID(), DecisionPointEvaluation.empty());
        assertThat(empty.debriefRows()).extracting(ChartRow::percent).containsExactly("0%", "0%", "0%", "0%", null);
        assertThat(empty.debriefChart()).contains("No results yet");
    }

    @Test
    void everyLevelHasItsStyle() {
        assertThat(DecisionPointViewMapper.style(OutcomeLevel.FAILED)).isEqualTo(PieChart.Style.LEVEL_1);
        assertThat(DecisionPointViewMapper.style(OutcomeLevel.SUCCESS)).isEqualTo(PieChart.Style.LEVEL_2);
        assertThat(DecisionPointViewMapper.style(OutcomeLevel.GOOD)).isEqualTo(PieChart.Style.LEVEL_3);
        assertThat(DecisionPointViewMapper.style(OutcomeLevel.OUTSTANDING)).isEqualTo(PieChart.Style.LEVEL_4);
    }

    @Test
    void theListsOfTheTabsLinkTheirEntriesAndPage() {
        UUID id = UUID.fromString("00000000-0000-4000-8000-00000000d003");
        Mission draft = Mission.builder().id(UUID.fromString("00000000-0000-4000-8000-00000000a001")).name("SYN M")
                .start(NOW).period(Period.ofMonths(1)).published(false).build();
        Mission published = draft.toBuilder().id(UUID.fromString("00000000-0000-4000-8000-00000000a002"))
                .published(true).build();
        LinkListView missions = mapper.missions(frame, id, new Page<>(List.of(draft, published), 0, 10, 12));
        assertThat(missions.rows()).extracting("url").containsExactly(
                "/ctx/missions/00000000-0000-4000-8000-00000000a001", "/ctx/missions/00000000-0000-4000-8000-00000000a002");
        assertThat(missions.rows()).extracting("badge").containsExactly("Draft", null);
        assertThat(missions.paging().nextUrl()).isEqualTo("/ctx/history/" + id + "/missions?page=2");
        assertThat(missions.id()).isEqualTo("dcis-dp-missions");

        Report report = Report.builder().id(UUID.fromString("00000000-0000-4000-8000-00000000b001")).name("SYN R")
                .faction(ALPHA).date(NOW).success(OutcomeLevel.GOOD).build();
        LinkListView reports = mapper.reports(frame, id, new Page<>(List.of(report,
                report.toBuilder().success(null).build()), 0, 10, 2));
        assertThat(reports.rows()).extracting("badge").containsExactly("Good success", null);
        assertThat(reports.rows().getFirst().url()).isEqualTo("/ctx/reports/00000000-0000-4000-8000-00000000b001");

        NoteToOperatives note = NoteToOperatives.builder().id(UUID.fromString("00000000-0000-4000-8000-00000000c001"))
                .name("SYN N").start(NOW).build();
        LinkListView notes = mapper.notes(frame, id, new Page<>(List.of(note), 0, 10, 1));
        assertThat(notes.rows().getFirst().url()).isEqualTo("/ctx/notes-to-operatives/00000000-0000-4000-8000-00000000c001");
        assertThat(notes.empty()).isEqualTo("No notes to operatives belong to this world history.");
    }

    @Test
    void theRowsAndOperativesCarryTheirFiltersIntoThePager() {
        UUID id = UUID.fromString("00000000-0000-4000-8000-00000000d004");
        UUID mission = UUID.fromString("00000000-0000-4000-8000-00000000a003");
        UUID report = UUID.fromString("00000000-0000-4000-8000-00000000b003");
        OutcomeRow debrief = new OutcomeRow(OutcomeSource.MISSION, UUID.fromString("00000000-0000-4000-8000-00000000f001"),
                mission, UUID.randomUUID(), "SYN M", ALPHA, NOW, OutcomeLevel.GOOD, null);
        OutcomeRow reportRow = new OutcomeRow(OutcomeSource.REPORT, report, report, null, "SYN R", BETA, NOW,
                OutcomeLevel.FAILED, null);
        DecisionPointViewMapper.Targets targets = new DecisionPointViewMapper.Targets(Map.of(mission, "SYN M"),
                Map.of(report, "SYN R"));
        OutcomeFilter filter = new OutcomeFilter(OutcomeLevel.GOOD, OutcomeSource.MISSION, mission);

        OutcomeListView rows = mapper.rows(frame, id, filter, new Page<>(List.of(debrief, reportRow), 0, 10, 25),
                targets);
        assertThat(rows.operatives()).isFalse();
        assertThat(rows.rows()).extracting("url").containsExactly(
                "/ctx/debriefs/00000000-0000-4000-8000-00000000f001", "/ctx/reports/" + report);
        assertThat(rows.rows()).extracting("source").containsExactly("Mission", "Report");
        assertThat(rows.rows()).extracting("faction").containsExactly("Delphi Council", "Other Faction");
        assertThat(rows.outcomes()).filteredOn(Option::selected).extracting(Option::value).containsExactly("good");
        assertThat(rows.sources()).filteredOn(Option::selected).extracting(Option::value).containsExactly("mission");
        assertThat(rows.targets()).hasSize(3);
        assertThat(rows.targets().get(1).options()).extracting(Option::selected).containsExactly(true);
        assertThat(rows.targets().get(2).options()).extracting(Option::selected).containsExactly(false);
        assertThat(rows.paging().nextUrl()).isEqualTo("/ctx/history/" + id
                + "/rows?outcome=good&source=mission&target=" + mission + "&page=2");

        OutcomeOperative written = new OutcomeOperative(UUID.fromString("00000000-0000-4000-8000-0000000000a1"),
                "SYN Operative", ALPHA, OutcomeLevel.OUTSTANDING, debrief);
        OutcomeOperative missing = new OutcomeOperative(UUID.randomUUID(), "SYN Other", BETA, null, reportRow);
        OutcomeListView operatives = mapper.operatives(frame, id, OutcomeFilter.all(),
                new Page<>(List.of(written, missing), 0, 10, 2), targets);
        assertThat(operatives.operatives()).isTrue();
        assertThat(operatives.members()).extracting("success").containsExactly("Outstanding success", "Not written yet");
        assertThat(operatives.members().getFirst().url()).isEqualTo("/ctx/operative/00000000-0000-4000-8000-0000000000a1");
        assertThat(operatives.outcomes().getFirst().selected()).isTrue();
        assertThat(operatives.action()).isEqualTo("/ctx/history/" + id + "/operatives");
    }

    @Test
    void theFormShowsTheStoredOrTheSubmittedValues() {
        DecisionPoint stored = point(true);
        DecisionPointFormView edit = mapper.form(frame, stored, false, null, List.of());
        assertThat(edit.action()).isEqualTo("/ctx/history/" + stored.getId() + "/edit");
        assertThat(edit.image()).isEqualTo("00000000-0000-4000-8000-00000000e001");
        assertThat(edit.imageSrc()).isEqualTo("/ctx/images/00000000-0000-4000-8000-00000000e001");
        assertThat(edit.factionsLocked()).isTrue();
        assertThat(edit.shownRated()).isTrue();
        assertThat(edit.shownFactions()).containsExactlyInAnyOrder(ALPHA, BETA);
        assertThat(edit.factions()).extracting(Option::selected).containsExactly(true, true);
        assertThat(edit.historyEntry()).isEqualTo("Modified world history");
        assertThat(edit.target()).isEqualTo(NOW.minusDays(1).toLocalDate().toString());

        DecisionPointFormView create = mapper.form(frame, stored.toBuilder().image(null).build(), true, null,
                List.of());
        assertThat(create.action()).isEqualTo("/ctx/history/new");
        assertThat(create.image()).isNull();
        assertThat(create.factionsLocked()).isFalse();
        assertThat(create.historyEntry()).isEqualTo("Created world history");

        DecisionPointFormInput input = new DecisionPointFormInput(null, null, "Typed", "Short", "Long", "typed-image", null,
                null, "2027-01-01", "2027-02-01", null, "SYN entry", null);
        DecisionPointFormView again = mapper.form(frame, stored, true, input, List.of("error"));
        assertThat(again.name()).isEqualTo("Typed");
        assertThat(again.shownRated()).isFalse();
        assertThat(again.shownFactions()).isEmpty();
        DecisionPointFormInput shown = new DecisionPointFormInput(true, List.of("old"), "Typed", "Short", "Long", null,
                null, null, "2027-01-01", "2027-02-01", null, "SYN entry", null);
        assertThat(mapper.form(frame, stored, false, shown, List.of("error")).shownFactions()).containsExactly("old");
        assertThat(again.image()).isEqualTo("typed-image");
        assertThat(again.imageSrc()).isNull();
        assertThat(again.factions()).extracting(Option::selected).containsExactly(false, false);
        assertThat(again.earliestStart()).isEqualTo("2027-01-01");
        assertThat(again.historyEntry()).isEqualTo("SYN entry");
        assertThat(new DecisionPointFormInput(null, null, null, null, null, null, null, true, null, null,
                List.of(ALPHA), null, null).removesImage()).isTrue();
    }

    @Test
    void theRatingFormShowsTheBalancesAndTheValues() {
        DecisionPoint rated = point(true);
        Map<String, FactionXp> balances = Map.of(ALPHA, FactionXp.empty(UUID.randomUUID(), ALPHA)
                .withBalance(4711, java.time.Clock.systemUTC()));

        DecisionPointRatingView stored = mapper.rating(frame, rated, balances, null, Map.of(ALPHA, 2), null, List.of());
        assertThat(stored.rows()).extracting("slug", "xp", "balance").containsExactly(
                org.assertj.core.groups.Tuple.tuple(ALPHA, "2", "4,711"),
                org.assertj.core.groups.Tuple.tuple(BETA, "1200", "0"));
        assertThat(stored.expectedXp()).containsExactly(Map.entry(ALPHA, 2));
        assertThat(stored.again()).isTrue();
        assertThat(stored.longText()).isEqualTo(rated.getLongText());
        assertThat(stored.longTextHtml()).contains("<");
        assertThat(stored.action()).isEqualTo("/ctx/history/" + rated.getId() + "/rate");

        DecisionPoint unrated = point(false).toBuilder().longText(null).build();
        DecisionPointRatingView typed = mapper.rating(frame, unrated, Map.of(), Map.of(ALPHA, "7"), Map.of(ALPHA, 2), "SYN",
                List.of("error"));
        assertThat(typed.rows()).extracting("xp").containsExactly("7", null);
        assertThat(typed.again()).isFalse();
        assertThat(typed.longText()).isNull();
        assertThat(typed.longTextHtml()).isNull();
        assertThat(mapper.rating(frame, unrated, Map.of(), null, Map.of(ALPHA, 2), null, List.of()).rows()).extracting("xp")
                .containsExactly("", "");
        assertThat(mapper.rating(frame, unrated.toBuilder().longText(" ").build(), Map.of(), null, Map.of(ALPHA, 2), null, List.of())
                .longText()).isNull();
    }

    @Test
    void theTabUrlNamesTheTab() {
        assertThat(DecisionPointViewMapper.tabUrl(frame, UUID.fromString("00000000-0000-4000-8000-00000000d005"),
                "rows")).isEqualTo("/ctx/history/00000000-0000-4000-8000-00000000d005/rows");
    }
}
