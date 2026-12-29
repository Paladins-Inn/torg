/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.content.image.web.FramedImage;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointEvaluation;
import de.paladinsinn.torg.dcis.application.port.in.DecisionPointVisibility;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeFilter;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeOperative;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeRow;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeSource;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointState;
import de.paladinsinn.torg.dcis.domain.model.FactionAward;
import de.paladinsinn.torg.dcis.domain.model.FactionXp;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.support.DecisionPointImages;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.web.chart.PieChart;
import de.paladinsinn.torg.dcis.web.model.AwardRow;
import de.paladinsinn.torg.dcis.web.model.ChartRow;
import de.paladinsinn.torg.dcis.web.model.DecisionPointDetailView;
import de.paladinsinn.torg.dcis.web.model.DecisionPointFormInput;
import de.paladinsinn.torg.dcis.web.model.DecisionPointFormView;
import de.paladinsinn.torg.dcis.web.model.DecisionPointListView;
import de.paladinsinn.torg.dcis.web.model.DecisionPointRatingView;
import de.paladinsinn.torg.dcis.web.model.DecisionPointTileView;
import de.paladinsinn.torg.dcis.web.model.EvaluationView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.LinkListView;
import de.paladinsinn.torg.dcis.web.model.LinkRow;
import de.paladinsinn.torg.dcis.web.model.Option;
import de.paladinsinn.torg.dcis.web.model.OptionGroup;
import de.paladinsinn.torg.dcis.web.model.OutcomeListView;
import de.paladinsinn.torg.dcis.web.model.OutcomeOperativeView;
import de.paladinsinn.torg.dcis.web.model.OutcomeRowView;
import de.paladinsinn.torg.dcis.web.model.Paging;
import de.paladinsinn.torg.dcis.web.model.RatingRow;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Builds the view models of the pages of the decision points (ADR-062): tiles, list, detail page with its tabs, the
 * evaluation with its server-generated pie charts, the paged lists, the filters of the rows and operatives, the form,
 * and the rating form. Every visible text is translated here or in the templates; slugs and enum values are never
 * shown raw.
 */
@Component
@RequiredArgsConstructor
public class DecisionPointViewMapper {
    /** Entries per page of the list of the decision points. */
    public static final int PAGE_SIZE = 12;
    /** Entries per page of a list of a tab. */
    public static final int TAB_PAGE_SIZE = 10;
    /** The HTML id of the missions in their tab. */
    static final String MISSIONS_ID = "dcis-dp-missions";
    /** The HTML id of the reports in their tab. */
    static final String REPORTS_ID = "dcis-dp-reports";
    /** The HTML id of the notes to operatives in their tab. */
    static final String NOTES_ID = "dcis-dp-notes";
    /** The HTML id of the rows in their tab. */
    static final String ROWS_ID = "dcis-dp-rows";
    /** The HTML id of the operatives in their tab. */
    static final String OPERATIVES_ID = "dcis-dp-operatives";
    /** The key of the row of the missions without result. */
    static final String WITHOUT_RESULT = "without-result";
    private static final String ANY = "";
    private static final String NONE = "-";

    private final MessageLocalizer t;
    private final Factions factions;
    private final FormDates dates;
    private final ArticleRenderer renderer;
    private final HistoryQuery history;
    private final PieChart charts = new PieChart();

    // ---- tiles and list ----

    /**
     * @param frame the layout data.
     * @param point the decision point.
     * @param state the state of the decision point now.
     * @return the tile.
     */
    public DecisionPointTileView tile(final Frame frame, final DecisionPoint point, final DecisionPointState state) {
        return new DecisionPointTileView(frame.decisionPointUrl(point.getId()), point.getName(),
                point.getShortDescription(), image(frame, point),
                t.date(point.getTarget()), factionNames(point.getFactions()), state.getSlug(), stateLabel(state),
                point.isDeleted(), Ceds.label(dates.time(), point.getCed()));
    }

    /** The image of the decision point with its framing (ADR-042); {@code null} without an image. */
    private static FramedImage image(final Frame frame, final DecisionPoint point) {
        return frame.image(DecisionPointImages.url(point.getImage(), ""));
    }

    /**
     * @param frame   the layout data.
     * @param points  the decision points.
     * @param stateOf the state of a decision point now.
     * @return the tiles.
     */
    public List<DecisionPointTileView> tiles(final Frame frame, final List<DecisionPoint> points,
                                             final Function<DecisionPoint, DecisionPointState> stateOf) {
        return points.stream().map(point -> tile(frame, point, stateOf.apply(point))).toList();
    }

    /**
     * @param frame   the layout data.
     * @param text    the text searched in the name.
     * @param faction the faction filter; {@code null} for all.
     * @param state   the state filter; {@code null} for all.
     * @param deleted whether deleted decision points are listed.
     * @param page    the found decision points.
     * @param stateOf the state of a decision point now.
     * @param caller  the reader.
     * @return the list page.
     */
    public DecisionPointListView list(final Frame frame, final String text, final String faction,
                                      final DecisionPointState state,
                                      final boolean deleted, final Page<DecisionPoint> page,
                                      final Function<DecisionPoint, DecisionPointState> stateOf,
                                      final OperativeCaller caller) {
        boolean readsAll = DecisionPointVisibility.canReadAll(caller);
        List<Option> states = new ArrayList<>();
        states.add(new Option(ANY, t.text("decision-point.filter.state.any"), state == null));
        for (DecisionPointState option : DecisionPointState.values()) {
            // Readers who do not read everything see rated decision points only, so the filter offers nothing else.
            if (readsAll || option == DecisionPointState.RATED) {
                states.add(new Option(option.getSlug(), stateLabel(option), option == state));
            }
        }
        List<Option> factionOptions = new ArrayList<>();
        factionOptions.add(new Option(ANY, t.text("decision-point.filter.faction.any"), faction == null));
        factionOptions.addAll(factionOptions(faction == null ? Set.of() : Set.of(faction)));
        Map<String, String> extra = new LinkedHashMap<>();
        extra.put("q", text);
        extra.put("faction", faction);
        extra.put("state", state == null ? null : state.getSlug());
        return new DecisionPointListView(frame, text, states, factionOptions, deleted, DeletedEntries.mayInclude(caller),
                DecisionPointVisibility.canManage(caller), tiles(frame, page.content(), stateOf),
                Paging.of(page, number -> BriefingViewMapper.pageUrl(frame.url(Frame.DECISION_POINTS), deleted, extra,
                        number)));
    }

    // ---- detail ----

    /**
     * The parts of the detail page that the controller loads.
     *
     * @param point      the decision point.
     * @param state      its state now.
     * @param evaluation its evaluation numbers.
     * @param activeTab  the tab shown first.
     * @param missions   the list of the missions.
     * @param reports    the list of the reports; {@code null} for readers who do not read everything.
     * @param notes      the list of the notes to operatives; {@code null} for those readers.
     * @param rows       the list of the rows; {@code null} for those readers.
     * @param operatives the list of the operatives; {@code null} for those readers.
     */
    public record DetailParts(DecisionPoint point, DecisionPointState state, DecisionPointEvaluation evaluation,
                              String activeTab, LinkListView missions, LinkListView reports, LinkListView notes,
                              OutcomeListView rows, OutcomeListView operatives) {
    }

    /**
     * @param frame  the layout data.
     * @param parts  the loaded parts.
     * @param caller the reader.
     * @param errors the localised errors of the last action.
     * @return the detail page.
     */
    public DecisionPointDetailView detail(final Frame frame, final DetailParts parts, final OperativeCaller caller,
                                          final List<String> errors) {
        DecisionPoint point = parts.point();
        UnaryOperator<String> label = factions.labels(t);
        List<AwardRow> awards = point.getAwards().stream()
                .sorted(Comparator.comparing(FactionAward::faction))
                .map(award -> new AwardRow(label.apply(award.faction()), frame.factionPageUrl(award.faction()),
                        number(award.xp()), number(award.balanceAfter())))
                .toList();
        boolean manage = DecisionPointVisibility.canManage(caller);
        String longText = longTextHtml(point);
        return new DecisionPointDetailView(frame, point.getId().toString(), frame.decisionPointUrl(point.getId()),
                point.getName(), point.getShortDescription(), longText,
                image(frame, point), t.date(point.getEarliestStart()),
                t.date(point.getTarget()), parts.state().getSlug(), stateLabel(parts.state()),
                point.isRated() ? t.date(point.getRated()) : null, factionNames(point.getFactions()),
                point.isDeleted(), awards, evaluation(point.getId(), parts.evaluation()), parts.activeTab(),
                parts.missions(), parts.reports(), parts.notes(), parts.rows(), parts.operatives(), manage,
                manage && !point.isDeleted() && parts.state() != DecisionPointState.OPEN, errors, Ceds.label(dates.time(), point.getCed()));
    }

    /**
     * The evaluation: the chart of the debriefs (success levels of a debrief) with the row "without result" in its
     * table only (D8), and the chart of the reports.
     *
     * @param id         the id of the decision point, for the ids of the charts.
     * @param evaluation the evaluation numbers.
     * @return the evaluation with its charts and tables.
     */
    public EvaluationView evaluation(final UUID id, final DecisionPointEvaluation evaluation) {
        List<PieChart.Slice> debriefSlices = new ArrayList<>();
        List<ChartRow> debriefRows = new ArrayList<>();
        long debriefs = evaluation.debriefTotal();
        for (Map.Entry<OutcomeLevel, Long> entry : evaluation.debriefs().entrySet()) {
            OutcomeLevel outcome = entry.getKey();
            debriefSlices.add(slice(outcome, entry.getValue()));
            debriefRows.add(row(outcome, entry.getValue(), debriefs));
        }
        debriefRows.add(new ChartRow(WITHOUT_RESULT, t.text("decision-point.evaluation.without-result"),
                number(evaluation.missionsWithoutResult()), null));
        List<PieChart.Slice> reportSlices = new ArrayList<>();
        List<ChartRow> reportRows = new ArrayList<>();
        long reports = evaluation.reportTotal();
        for (Map.Entry<OutcomeLevel, Long> entry : evaluation.reports().entrySet()) {
            OutcomeLevel outcome = entry.getKey();
            reportSlices.add(slice(outcome, entry.getValue()));
            reportRows.add(row(outcome, entry.getValue(), reports));
        }
        String empty = t.text("decision-point.evaluation.empty");
        String debriefChart = charts.render(new PieChart.Texts("dcis-chart-debriefs-" + id,
                t.text("decision-point.evaluation.debriefs"), empty), debriefSlices, t.locale());
        String reportChart = charts.render(new PieChart.Texts("dcis-chart-reports-" + id,
                t.text("decision-point.evaluation.reports"), empty), reportSlices, t.locale());
        return new EvaluationView(debriefChart, debriefRows, number(evaluation.missionTotal()), reportChart,
                reportRows, number(reports));
    }

    private PieChart.Slice slice(final OutcomeLevel outcome, final long count) {
        return new PieChart.Slice(outcome.getSlug(), outcomeLabel(outcome), count, style(outcome));
    }

    private ChartRow row(final OutcomeLevel outcome, final long count, final long total) {
        String percent = total == 0 ? percent(0) : percent((double) count / total);
        return new ChartRow(outcome.getSlug(), outcomeLabel(outcome), number(count), percent);
    }

    /**
     * @param outcome a success level.
     * @return its look in the charts: one blue ramp from light ({@code failed}) to dark ({@code outstanding}).
     */
    static PieChart.Style style(final OutcomeLevel outcome) {
        return switch (outcome) {
            case FAILED -> PieChart.Style.LEVEL_1;
            case SUCCESS -> PieChart.Style.LEVEL_2;
            case GOOD -> PieChart.Style.LEVEL_3;
            case OUTSTANDING -> PieChart.Style.LEVEL_4;
        };
    }

    // ---- lists of the tabs ----

    /**
     * @param frame the layout data.
     * @param id    the id of the decision point.
     * @param page  the found missions.
     * @return the list of the missions.
     */
    public LinkListView missions(final Frame frame, final UUID id, final Page<Mission> page) {
        List<LinkRow> rows = page.content().stream()
                .map(mission -> new LinkRow(frame.missionUrl(mission.getId()), mission.getName(),
                        t.date(mission.getEnd()), mission.isPublished() ? null : t.text("mission.draft"), Ceds.label(dates.time(), mission.getCed())))
                .toList();
        return links(MISSIONS_ID, t.text("decision-point.missions.empty"), rows, page,
                tabUrl(frame, id, "missions"));
    }

    /**
     * @param frame the layout data.
     * @param id    the id of the decision point.
     * @param page  the found reports.
     * @return the list of the reports.
     */
    public LinkListView reports(final Frame frame, final UUID id, final Page<Report> page) {
        List<LinkRow> rows = page.content().stream()
                .map(report -> new LinkRow(frame.url(Frame.REPORTS) + "/" + report.getId(), report.getName(),
                        t.date(report.getDate()),
                        report.getSuccess() == null ? null : outcomeLabel(report.getSuccess()), Ceds.label(dates.time(), report.getCed())))
                .toList();
        return links(REPORTS_ID, t.text("decision-point.reports.empty"), rows, page, tabUrl(frame, id, "reports"));
    }

    /**
     * @param frame the layout data.
     * @param id    the id of the decision point.
     * @param page  the found notes to operatives.
     * @return the list of the notes to operatives.
     */
    public LinkListView notes(final Frame frame, final UUID id, final Page<NoteToOperatives> page) {
        List<LinkRow> rows = page.content().stream()
                .map(note -> new LinkRow(frame.url(Frame.NOTES_TO_OPERATIVES) + "/" + note.getId(), note.getName(),
                        t.date(note.getStart()), null, Ceds.label(dates.time(), note.getCed())))
                .toList();
        return links(NOTES_ID, t.text("decision-point.notes.empty"), rows, page, tabUrl(frame, id, "notes"));
    }

    private LinkListView links(final String htmlId, final String empty, final List<LinkRow> rows, final Page<?> page,
                               final String url) {
        return new LinkListView(htmlId, t, empty, rows,
                Paging.of(page, number -> BriefingViewMapper.pageUrl(url, false, Map.of(), number)));
    }

    /**
     * @param frame   the layout data.
     * @param id      the id of the decision point.
     * @param filter  the filters of the list.
     * @param page    the found rows.
     * @param targets the missions and reports of the decision point for the target filter.
     * @return the list of the rows.
     */
    public OutcomeListView rows(final Frame frame, final UUID id, final OutcomeFilter filter,
                                final Page<OutcomeRow> page, final Targets targets) {
        UnaryOperator<String> label = factions.labels(t);
        List<OutcomeRowView> rows = page.content().stream()
                .map(row -> new OutcomeRowView(sourceLabel(row.source()), row.name(), rowUrl(frame, row),
                        label.apply(row.faction()), t.date(row.date()), outcomeLabel(row.outcome()),
                        row.outcome().getSlug(), Ceds.label(dates.time(), row.ced())))
                .toList();
        String url = tabUrl(frame, id, "rows");
        return new OutcomeListView(ROWS_ID, t, url, false, outcomeOptions(filter.outcome()),
                sourceOptions(filter.source()), targetOptions(filter.target(), targets), rows, List.of(),
                Paging.of(page, number -> BriefingViewMapper.pageUrl(url, false, query(filter), number)));
    }

    /**
     * @param frame   the layout data.
     * @param id      the id of the decision point.
     * @param filter  the filters of the list; the outcome is the success level of the operative (F28).
     * @param page    the found operatives.
     * @param targets the missions and reports of the decision point for the target filter.
     * @return the list of the operatives.
     */
    public OutcomeListView operatives(final Frame frame, final UUID id, final OutcomeFilter filter,
                                      final Page<OutcomeOperative> page, final Targets targets) {
        UnaryOperator<String> label = factions.labels(t);
        List<OutcomeOperativeView> members = page.content().stream()
                .map(member -> new OutcomeOperativeView(member.name(), frame.operativeUrl(member.operative()),
                        label.apply(member.faction()),
                        member.success() == null ? t.text("decision-point.operatives.no-success")
                                : outcomeLabel(member.success()),
                        member.row().name(), rowUrl(frame, member.row()), t.date(member.row().date()), Ceds.label(dates.time(), member.row().ced())))
                .toList();
        String url = tabUrl(frame, id, "operatives");
        return new OutcomeListView(OPERATIVES_ID, t, url, true, outcomeOptions(filter.outcome()),
                sourceOptions(filter.source()), targetOptions(filter.target(), targets), List.of(), members,
                Paging.of(page, number -> BriefingViewMapper.pageUrl(url, false, query(filter), number)));
    }

    /**
     * The missions and reports of a decision point, the choices of the filter of one mission or report.
     *
     * @param missions the missions: id and name.
     * @param reports  the reports: id and name.
     */
    public record Targets(Map<UUID, String> missions, Map<UUID, String> reports) {
    }

    private List<Option> outcomeOptions(final OutcomeLevel selected) {
        List<Option> result = new ArrayList<>();
        result.add(new Option(ANY, t.text("decision-point.filter.any"), selected == null));
        for (OutcomeLevel outcome : OutcomeLevel.values()) {
            result.add(new Option(outcome.getSlug(), outcomeLabel(outcome), outcome == selected));
        }
        return result;
    }

    private List<Option> sourceOptions(final OutcomeSource selected) {
        List<Option> result = new ArrayList<>();
        result.add(new Option(ANY, t.text("decision-point.filter.any"), selected == null));
        for (OutcomeSource source : OutcomeSource.values()) {
            result.add(new Option(source.getSlug(), sourceLabel(source), source == selected));
        }
        return result;
    }

    private List<OptionGroup> targetOptions(final UUID selected, final Targets targets) {
        List<OptionGroup> result = new ArrayList<>();
        result.add(new OptionGroup(null, List.of(new Option(ANY, t.text("decision-point.filter.any"),
                selected == null))));
        result.add(new OptionGroup(t.text("decision-point.filter.missions"), options(targets.missions(), selected)));
        result.add(new OptionGroup(t.text("decision-point.filter.reports"), options(targets.reports(), selected)));
        return result;
    }

    private static List<Option> options(final Map<UUID, String> entries, final UUID selected) {
        return entries.entrySet().stream()
                .map(entry -> new Option(entry.getKey().toString(), entry.getValue(),
                        entry.getKey().equals(selected)))
                .toList();
    }

    private static Map<String, String> query(final OutcomeFilter filter) {
        Map<String, String> result = new LinkedHashMap<>();
        result.put("outcome", filter.outcome() == null ? null : filter.outcome().getSlug());
        result.put("source", filter.source() == null ? null : filter.source().getSlug());
        result.put("target", filter.target() == null ? null : filter.target().toString());
        return result;
    }

    private static String rowUrl(final Frame frame, final OutcomeRow row) {
        return row.source() == OutcomeSource.MISSION ? frame.debriefUrl(row.id())
                : frame.url(Frame.REPORTS) + "/" + row.id();
    }

    /**
     * @param frame the layout data.
     * @param id    the id of the decision point.
     * @param tab   the slug of the tab.
     * @return the URL of the list of the tab.
     */
    static String tabUrl(final Frame frame, final UUID id, final String tab) {
        return frame.decisionPointUrl(id) + "/" + tab;
    }

    // ---- forms ----

    /**
     * @param frame  the layout data.
     * @param point  the decision point to change, or the draft of a new one.
     * @param create whether a decision point is created.
     * @param input  the submitted values to show again; {@code null} to show the stored ones.
     * @param errors the localised errors.
     * @return the form.
     */
    public DecisionPointFormView form(final Frame frame, final DecisionPoint point, final boolean create,
                                      final DecisionPointFormInput input, final List<String> errors) {
        String base = create ? frame.url(Frame.DECISION_POINTS) : frame.decisionPointUrl(point.getId());
        Set<String> chosen = input == null ? point.getFactions()
                : input.factions() == null ? Set.of() : Set.copyOf(input.factions());
        String image = input == null ? (point.getImage() == null ? null : point.getImage().toString()) : input.image();
        String preview = input == null ? DecisionPointImages.url(point.getImage(), frame.ctx()) : null;
        String historyEntry = input != null ? input.historyEntry()
                : history.defaultText(HistoryOwnerType.DECISION_POINT,
                create ? HistoryAction.CREATED : HistoryAction.MODIFIED);
        return new DecisionPointFormView(frame, create, create ? base + "/new" : base + "/edit", base,
                input == null ? point.isRated() : Boolean.TRUE.equals(input.shownRated()),
                input == null ? List.copyOf(point.getFactions())
                        : input.shownFactions() == null ? List.of() : input.shownFactions(),
                input == null ? point.getName() : input.name(),
                input == null ? point.getShortDescription() : input.shortDescription(),
                input == null ? point.getLongText() : input.longText(), image, preview,
                input == null ? dates.time().dateField(point.getEarliestStart()) : input.earliestStart(),
                input == null ? dates.time().dateField(point.getTarget()) : input.target(),
                factionOptions(chosen), !create && point.isRated(), historyEntry, errors, input == null ? Ceds.field(point.getCed()) : input.ced());
    }

    /**
     * @param frame    the layout data.
     * @param point    the decision point.
     * @param balances the XP accounts of the factions by slug.
     * @param values   the submitted XP per faction slug; {@code null} to show the XP of the stored rating.
     * @param expectedXp the XP per faction of the rating that the form was opened with.
     * @param text     the submitted text of the history entry; {@code null} for none.
     * @param errors   the localised errors.
     * @return the rating form.
     */
    public DecisionPointRatingView rating(final Frame frame, final DecisionPoint point,
                                          final Map<String, FactionXp> balances, final Map<String, String> values,
                                          final Map<String, Integer> expectedXp,
                                          final String text, final List<String> errors) {
        UnaryOperator<String> label = factions.labels(t);
        List<RatingRow> rows = point.getFactions().stream().sorted()
                .map(slug -> new RatingRow(slug, label.apply(slug), values != null ? values.get(slug)
                        : point.award(slug).map(award -> String.valueOf(award.xp())).orElse(""),
                        number(balances.containsKey(slug) ? balances.get(slug).getBalance() : 0)))
                .toList();
        String base = frame.decisionPointUrl(point.getId());
        String html = longTextHtml(point);
        return new DecisionPointRatingView(frame, base + "/rate", base, base + "/edit", point.getName(),
                expectedXp, point.isRated(),
                html == null ? null : point.getLongText(), html, rows, text, errors);
    }

    // ---- shared ----

    /** The sanitised HTML of the long text; {@code null} if it is empty. */
    private String longTextHtml(final DecisionPoint point) {
        return point.getLongText() == null || point.getLongText().isBlank() ? null
                : renderer.render(point.getLongText());
    }

    /**
     * @param state a state.
     * @return the localised state.
     */
    String stateLabel(final DecisionPointState state) {
        return t.text("decision-point.state." + state.getSlug());
    }

    /**
     * @param outcome a success level.
     * @return the localised success level.
     */
    String outcomeLabel(final OutcomeLevel outcome) {
        return t.label("success", outcome.getSlug());
    }

    private String sourceLabel(final OutcomeSource source) {
        return t.text("decision-point.source." + source.getSlug());
    }

    private String factionNames(final Set<String> slugs) {
        UnaryOperator<String> label = factions.labels(t);
        return slugs.isEmpty() ? NONE : slugs.stream().sorted().map(label).collect(Collectors.joining(", "));
    }

    private List<Option> factionOptions(final Set<String> selected) {
        UnaryOperator<String> label = factions.labels(t);
        return factions.choices(selected).stream().map(slug -> new Option(slug, label.apply(slug), selected.contains(slug)))
                .toList();
    }

    private String number(final long value) {
        return NumberFormat.getIntegerInstance(t.locale()).format(value);
    }

    private String percent(final double share) {
        NumberFormat format = NumberFormat.getPercentInstance(t.locale());
        format.setMaximumFractionDigits(0);
        return format.format(share);
    }
}
