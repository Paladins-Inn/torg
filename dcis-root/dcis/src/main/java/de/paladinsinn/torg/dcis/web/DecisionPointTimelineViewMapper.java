/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointState;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.DecisionPointTimelineView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.TimelineBadgeView;
import de.paladinsinn.torg.dcis.web.model.TimelineEntryView;
import de.paladinsinn.torg.dcis.web.model.TimelineTickView;
import de.paladinsinn.torg.dcis.web.timeline.TimelineBadges;
import de.paladinsinn.torg.dcis.web.timeline.TimelineColourPolicy;
import de.paladinsinn.torg.dcis.web.timeline.TimelineLayout;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * Builds the timeline of the decision points (ADR-062): the entries in chronological order of their target time, their
 * places from {@link TimelineLayout}, their colour from {@link TimelineColourPolicy}, the faction badges from
 * {@link TimelineBadges}, and the ticks of the axis. Dates show as dates in the zone of the user ({@link UserTime},
 * ADR-044).
 */
@Component
@RequiredArgsConstructor
public class DecisionPointTimelineViewMapper {
    /** The order of the entries: target time, then name, then id. */
    static final Comparator<DecisionPoint> CHRONOLOGICAL = Comparator.comparing(DecisionPoint::getTarget)
            .thenComparing(DecisionPoint::getName).thenComparing(DecisionPoint::getId);
    private static final String COLOURED = "dcis-timeline-coloured dcis-cosm-";
    private static final String SEPARATOR = ", ";

    private final MessageLocalizer t;
    private final Factions factions;
    private final FormDates dates;
    private final TimelineColourPolicy colours;
    private final TimelineLayout layout = new TimelineLayout();

    /**
     * @param frame   the layout data.
     * @param points  the decision points that the reader may see, in any order.
     * @param known   the factions by slug, for their logos and cosms.
     * @param stateOf the state of a decision point now.
     * @return the timeline.
     */
    public DecisionPointTimelineView timeline(final Frame frame, final List<DecisionPoint> points,
                                              final Map<String, Faction> known,
                                              final Function<DecisionPoint, DecisionPointState> stateOf) {
        UserTime time = dates.time();
        ZoneId zone = time.zone();
        List<DecisionPoint> sorted = points.stream().sorted(CHRONOLOGICAL).toList();
        TimelineLayout.Layout places = layout.layout(sorted.stream().map(point -> point.getTarget().toInstant())
                .toList(), zone);
        UnaryOperator<String> label = factions.labels(t);
        List<TimelineEntryView> entries = new ArrayList<>();
        for (int index = 0; index < sorted.size(); index++) {
            entries.add(entry(frame, sorted.get(index), places.placements().get(index), known, label, time,
                    stateOf.apply(sorted.get(index))));
        }
        DateTimeFormatter format = DateTimeFormatter.ofPattern(t.text("decision-point.timeline.tick."
                + tickKey(places.unit())), t.locale());
        List<TimelineTickView> ticks = places.ticks().stream()
                .map(tick -> new TimelineTickView(format.format(tick.date()), percent(tick.percent())))
                .toList();
        return new DecisionPointTimelineView(frame, frame.url(Frame.DECISION_POINTS), entries, ticks,
                places.levelsAbove(), places.levelsBelow(), String.format(Locale.ROOT, "%.1frem", places.axisRem()));
    }

    private TimelineEntryView entry(final Frame frame, final DecisionPoint point,
                                    final TimelineLayout.Placement place, final Map<String, Faction> known,
                                    final UnaryOperator<String> label, final UserTime time,
                                    final DecisionPointState state) {
        String colour = colours.colourFaction(point).orElse(null);
        List<String> ordered = new ArrayList<>();
        if (colour != null) {
            ordered.add(colour);
        }
        point.getFactions().stream().sorted().filter(slug -> !slug.equals(colour)).forEach(ordered::add);
        List<String> names = ordered.stream().map(label).toList();
        List<TimelineBadges.Look> looks = new ArrayList<>();
        for (int index = 0; index < ordered.size(); index++) {
            Brand brand = brand(known.get(ordered.get(index)), frame);
            looks.add(new TimelineBadges.Look(names.get(index), brand == null ? null : brand.logoUrl()));
        }
        List<TimelineBadgeView> badges = TimelineBadges.of(looks).stream()
                .map(badge -> new TimelineBadgeView(badge.logoUrl(), badge.logoUrl() == null
                        ? badge.names().getFirst()
                        : t.text("decision-point.timeline.logo", String.join(SEPARATOR, badge.names()))))
                .toList();
        Brand leading = colour == null ? null : brand(known.get(colour), frame);
        String cosm = leading == null ? null : leading.cosm();
        Instant target = point.getTarget().toInstant();
        String date = time.date(point.getTarget());
        String ced = Ceds.label(time, point.getCed());
        return new TimelineEntryView(point.getId().toString(), frame.decisionPointUrl(point.getId()), point.getName(),
                date, LocalDate.ofInstant(target, time.zone()).toString(),
                t.text("decision-point.timeline.entry", point.getName(),
                        ced == null ? date : t.text("ced.short") + " " + ced + ", " + date),
                t.text("decision-point.timeline.factions", String.join(SEPARATOR, names)), percent(place.percent()),
                place.above(), place.level(), cosm == null ? "" : COLOURED + cosm, badges,
                state == DecisionPointState.RATED ? null : t.text("decision-point.state." + state.getSlug()), ced);
    }

    private static Brand brand(final Faction faction, final Frame frame) {
        return faction == null ? null : Brand.of(faction, "", frame.ctx());
    }

    /**
     * @param unit the unit of the ticks.
     * @return the key of the pattern of its labels below {@code decision-point.timeline.tick.}.
     */
    static String tickKey(final TimelineLayout.Unit unit) {
        return switch (unit) {
            case YEAR -> "year";
            case MONTH -> "month";
            case WEEK, DAY -> "day";
        };
    }

    private static String percent(final double value) {
        return String.format(Locale.ROOT, "%.3f%%", value);
    }
}
