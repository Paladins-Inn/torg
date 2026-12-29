/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.domain.model.DecisionPoint;
import de.paladinsinn.torg.dcis.domain.model.DecisionPointState;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionAward;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import de.paladinsinn.torg.dcis.support.Factions;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.DecisionPointTimelineView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.TimelineBadgeView;
import de.paladinsinn.torg.dcis.web.model.TimelineEntryView;
import de.paladinsinn.torg.dcis.web.model.TimelineTickView;
import de.paladinsinn.torg.dcis.web.timeline.TimelineColourPolicy;
import de.paladinsinn.torg.dcis.web.timeline.TimelineLayout;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The view of the timeline of the decision points (ADR-062): the chronological order, the colour of the cosm of the
 * leading faction, the deduplicated logo badges, the state of unrated points, the dates in the zone of the user, and
 * the labels of the ticks.
 */
class DecisionPointTimelineViewMapperTest {
    private static final UUID FIRST = UUID.fromString("00000000-0000-4000-8000-00000000e001");
    private static final UUID SECOND = UUID.fromString("00000000-0000-4000-8000-00000000e002");
    private static final UUID THIRD = UUID.fromString("00000000-0000-4000-8000-00000000e003");
    private static final UUID LOGO = UUID.fromString("00000000-0000-4000-8000-00000000e0a1");
    private static final String CORE = "/ctx/themes/dcis/icons/cosm_core_earth.webp";

    private final CatalogReferencePort catalog = mock(CatalogReferencePort.class);
    private final MessageLocalizer t = TestLocalizer.create();
    private DecisionPointTimelineViewMapper mapper;
    private Frame frame;
    private Map<String, Faction> known;

    @BeforeEach
    void setUp() {
        LocaleContextHolder.setLocale(Locale.UK);
        when(catalog.factionNames()).thenReturn(Map.of("alpha", "Alpha", "beta", "Beta", "gamma", "Gamma",
                "own", "Own Logo"));
        mapper = new DecisionPointTimelineViewMapper(t, new Factions(catalog, "alpha"),
                new FormDates(new TorgI18nProperties()), new TimelineColourPolicy());
        frame = new Frame(t, "/ctx", "alpha", new Brand("DCIS", null), List.of(), List.of(), true, true, "orga", null,
                "/ctx/history/timeline", List.of());
        known = Map.of(
                "alpha", Faction.builder().slug("alpha").name("Alpha").cosm("core-earth").build(),
                "beta", Faction.builder().slug("beta").name("Beta").cosm("core-earth").build(),
                "gamma", Faction.builder().slug("gamma").name("Gamma").cosm("unknown-cosm").build(),
                "own", Faction.builder().slug("own").name("Own Logo").cosm("tharkold")
                        .logo(new FactionImage(LOGO, null, "Logo")).build());
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private static DecisionPoint point(final UUID id, final String name, final String target, final String... factions) {
        return DecisionPoint.builder().id(id).name(name).target(OffsetDateTime.parse(target))
                .factions(Set.of(factions)).build();
    }

    @Test
    void theEntriesAreChronologicalWithTheirDatesPlacesAndLinks() {
        DecisionPoint late = point(FIRST, "SYN late", "2026-03-01T10:00:00Z", "alpha");
        DecisionPoint early = point(SECOND, "SYN early", "2026-01-01T10:00:00Z", "alpha");
        DecisionPoint sameTimeB = point(THIRD, "SYN b", "2026-02-01T10:00:00Z", "alpha");
        DecisionPoint sameTimeA = point(UUID.fromString("00000000-0000-4000-8000-00000000e004"), "SYN b",
                "2026-02-01T10:00:00Z", "alpha");

        DecisionPointTimelineView view = mapper.timeline(frame, List.of(late, sameTimeB, early, sameTimeA), known,
                point -> DecisionPointState.RATED);

        assertThat(view.entries()).extracting(TimelineEntryView::name)
                .containsExactly("SYN early", "SYN b", "SYN b", "SYN late");
        assertThat(view.entries().get(1).id()).isEqualTo(THIRD.toString());
        TimelineEntryView first = view.entries().getFirst();
        assertThat(first.url()).isEqualTo("/ctx/history/" + SECOND);
        assertThat(first.date()).isEqualTo("1 Jan 2026");
        assertThat(first.isoDate()).isEqualTo("2026-01-01");
        assertThat(first.label()).isEqualTo("SYN early, 1 Jan 2026");
        assertThat(first.position()).matches("\\d+\\.\\d{3}%");
        assertThat(first.above()).isTrue();
        assertThat(first.stateLabel()).isNull();
        assertThat(view.entries().get(1).above()).isFalse();
        assertThat(view.listUrl()).isEqualTo("/ctx/history");
        assertThat(view.axisWidth()).isEqualTo("40.0rem");
        assertThat(view.trackStyle()).isEqualTo("--dcis-tl-above: 1; --dcis-tl-below: 1; --dcis-tl-axis-w: 40.0rem;");
        // 59 days: weeks from Monday, 29 December, labelled with the day; nine weeks on 40 rem tick every second week.
        assertThat(view.ticks()).extracting(TimelineTickView::label).startsWith("29 Dec", "12 Jan");
    }

    @Test
    void theBoxTakesTheCosmOfTheLeadingFactionAndSharedLogosShowOnce() {
        DecisionPoint rated = DecisionPoint.builder().id(FIRST).name("SYN rated")
                .target(OffsetDateTime.parse("2026-01-01T10:00:00Z")).factions(Set.of("alpha", "beta", "own", "gamma"))
                .rated(OffsetDateTime.parse("2026-01-02T10:00:00Z")).award(new FactionAward("own", 9, 9))
                .award(new FactionAward("alpha", 1, 1)).award(new FactionAward("beta", 1, 1))
                .award(new FactionAward("gamma", 1, 1)).build();

        TimelineEntryView entry = mapper.timeline(frame, List.of(rated), known, point -> DecisionPointState.RATED)
                .entries().getFirst();

        assertThat(entry.cssClass()).isEqualTo("dcis-timeline-coloured dcis-cosm-tharkold");
        assertThat(entry.factions()).isEqualTo("Factions: Own Logo, Alpha, Beta, Gamma");
        assertThat(entry.badges()).containsExactly(
                new TimelineBadgeView("/ctx/images/" + LOGO, "Logo of Own Logo"),
                new TimelineBadgeView(CORE, "Logo of Alpha, Beta"),
                new TimelineBadgeView(null, "Gamma"));
    }

    @Test
    void aFactionWithoutCosmColourOrUnknownToTheListGivesTheBrandColour() {
        DecisionPoint unknownCosm = point(FIRST, "SYN gamma", "2026-01-01T10:00:00Z", "gamma");
        DecisionPoint missing = point(SECOND, "SYN gone", "2026-01-02T10:00:00Z", "gone");
        DecisionPoint none = point(THIRD, "SYN none", "2026-01-03T10:00:00Z");

        List<TimelineEntryView> entries = mapper.timeline(frame, List.of(unknownCosm, missing, none), known,
                point -> DecisionPointState.DUE).entries();

        assertThat(entries).extracting(TimelineEntryView::cssClass).containsExactly("", "", "");
        assertThat(entries.get(1).badges()).extracting(TimelineBadgeView::logoUrl).containsOnlyNulls();
        assertThat(entries.get(2).badges()).isEmpty();
        assertThat(entries).extracting(TimelineEntryView::stateLabel).containsOnly("Due");
    }

    @Test
    void theTicksOfYearsAndMonthsHaveTheirOwnPatterns() {
        DecisionPointTimelineView years = mapper.timeline(frame, List.of(
                point(FIRST, "SYN a", "2024-01-01T10:00:00Z", "alpha"),
                point(SECOND, "SYN b", "2026-06-01T10:00:00Z", "alpha")), known, point -> DecisionPointState.OPEN);
        DecisionPointTimelineView months = mapper.timeline(frame, List.of(
                point(FIRST, "SYN a", "2026-01-01T10:00:00Z", "alpha"),
                point(SECOND, "SYN b", "2026-06-01T10:00:00Z", "alpha")), known, point -> DecisionPointState.OPEN);

        assertThat(years.ticks()).extracting(TimelineTickView::label).startsWith("2024", "2025");
        assertThat(months.ticks()).extracting(TimelineTickView::label).startsWith("Jan 2026");
        assertThat(years.entries().getFirst().stateLabel()).isEqualTo("Open");
    }

    @Test
    void everyUnitHasAPatternKey() {
        assertThat(DecisionPointTimelineViewMapper.tickKey(TimelineLayout.Unit.YEAR)).isEqualTo("year");
        assertThat(DecisionPointTimelineViewMapper.tickKey(TimelineLayout.Unit.MONTH)).isEqualTo("month");
        assertThat(DecisionPointTimelineViewMapper.tickKey(TimelineLayout.Unit.WEEK)).isEqualTo("day");
        assertThat(DecisionPointTimelineViewMapper.tickKey(TimelineLayout.Unit.DAY)).isEqualTo("day");
    }

    @Test
    void noDecisionPointsGiveAnEmptyTimeline() {
        DecisionPointTimelineView view = mapper.timeline(frame, List.of(), known, point -> DecisionPointState.RATED);

        assertThat(view.entries()).isEmpty();
        assertThat(view.ticks()).isEmpty();
    }

    @Test
    void anEntryNamesTheCoreEarthDateBeforeTheTarget() {
        DecisionPoint point = point(FIRST, "SYN dated", "2026-03-01T10:00:00Z", "alpha")
                .withCedOr(LocalDate.of(2018, 3, 31));

        TimelineEntryView entry = mapper.timeline(frame, List.of(point), known, it -> DecisionPointState.OPEN)
                .entries().getFirst();

        assertThat(entry.ced()).contains("2018");
        assertThat(entry.label()).contains("CED " + entry.ced() + ", " + entry.date());
    }
}
