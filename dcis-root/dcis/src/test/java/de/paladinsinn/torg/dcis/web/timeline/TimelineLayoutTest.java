/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.timeline;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The layout of the timeline of the decision points (ADR-062): the unit and the ticks of the axis, the proportional
 * position of the entries, and the greedy lanes that keep the boxes of one side apart.
 */
class TimelineLayoutTest {
    private static final ZoneId UTC = ZoneOffset.UTC;
    private final TimelineLayout layout = new TimelineLayout();

    private static Instant at(final String value) {
        return Instant.parse(value);
    }

    @Test
    void noEntriesGiveNoTicksAndNoPlacements() {
        TimelineLayout.Layout result = layout.layout(List.of(), UTC);

        assertThat(result.ticks()).isEmpty();
        assertThat(result.placements()).isEmpty();
        assertThat(result.levelsAbove()).isZero();
        assertThat(result.levelsBelow()).isZero();
        assertThat(result.axisRem()).isEqualTo(TimelineLayout.MIN_AXIS_REM);
    }

    @Test
    void theUnitFollowsTheSpanOfTheEntries() {
        assertThat(TimelineLayout.unit(0)).isEqualTo(TimelineLayout.Unit.DAY);
        assertThat(TimelineLayout.unit(20)).isEqualTo(TimelineLayout.Unit.DAY);
        assertThat(TimelineLayout.unit(21)).isEqualTo(TimelineLayout.Unit.WEEK);
        assertThat(TimelineLayout.unit(89)).isEqualTo(TimelineLayout.Unit.WEEK);
        assertThat(TimelineLayout.unit(90)).isEqualTo(TimelineLayout.Unit.MONTH);
        assertThat(TimelineLayout.unit(729)).isEqualTo(TimelineLayout.Unit.MONTH);
        assertThat(TimelineLayout.unit(730)).isEqualTo(TimelineLayout.Unit.YEAR);
    }

    @Test
    void theAxisGrowsWithTheNumberOfEntries() {
        assertThat(TimelineLayout.axisRem(1)).isEqualTo(40);
        assertThat(TimelineLayout.axisRem(13)).isEqualTo(42);
        assertThat(TimelineLayout.axisRem(20)).isEqualTo(60);
    }

    @Test
    void oneEntrySitsInTheMiddleOfItsDayAboveTheAxis() {
        TimelineLayout.Layout result = layout.layout(List.of(at("2026-12-24T12:00:00Z")), UTC);

        assertThat(result.unit()).isEqualTo(TimelineLayout.Unit.DAY);
        assertThat(result.ticks()).extracting(TimelineLayout.Tick::date)
                .containsExactly(LocalDate.of(2026, 12, 24), LocalDate.of(2026, 12, 25));
        assertThat(result.ticks()).extracting(TimelineLayout.Tick::percent).containsExactly(0.0, 100.0);
        assertThat(result.placements()).containsExactly(new TimelineLayout.Placement(50.0, true, 0));
        assertThat(result.levelsAbove()).isEqualTo(1);
        assertThat(result.levelsBelow()).isZero();
    }

    @Test
    void yearsTickFromTheStartOfTheFirstYearToTheEndOfTheLastYear() {
        TimelineLayout.Layout result = layout.layout(List.of(at("2020-06-01T00:00:00Z"), at("2024-03-01T00:00:00Z")),
                UTC);

        assertThat(result.unit()).isEqualTo(TimelineLayout.Unit.YEAR);
        assertThat(result.ticks()).extracting(tick -> tick.date().getYear())
                .containsExactly(2020, 2021, 2022, 2023, 2024, 2025);
        assertThat(result.ticks().get(1).percent()).isCloseTo(366.0 / 1827 * 100, within(1e-9));
        assertThat(result.placements().get(0).percent()).isCloseTo(152.0 / 1827 * 100, within(1e-9));
        assertThat(result.placements()).extracting(TimelineLayout.Placement::above).containsExactly(true, false);
    }

    @Test
    void manyUnitsAreTickedInEqualStepsAndTheAxisEndsAtATick() {
        TimelineLayout.Layout result = layout.layout(List.of(at("2000-01-01T00:00:00Z"), at("2030-07-01T00:00:00Z")),
                UTC);

        // 31 years on an axis of 40 rem: at most 8 ticks, so one tick every 4 years, up to 2032.
        assertThat(result.ticks()).extracting(tick -> tick.date().getYear())
                .containsExactly(2000, 2004, 2008, 2012, 2016, 2020, 2024, 2028, 2032);
        assertThat(result.ticks().getLast().percent()).isEqualTo(100.0);
    }

    @Test
    void monthsTickFromTheFirstOfTheMonth() {
        TimelineLayout.Layout result = layout.layout(List.of(at("2026-01-15T10:00:00Z"), at("2026-06-10T10:00:00Z")),
                UTC);

        assertThat(result.unit()).isEqualTo(TimelineLayout.Unit.MONTH);
        assertThat(result.ticks()).extracting(TimelineLayout.Tick::date).containsExactly(LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 3, 1), LocalDate.of(2026, 4, 1), LocalDate.of(2026, 5, 1),
                LocalDate.of(2026, 6, 1), LocalDate.of(2026, 7, 1));
    }

    @Test
    void weeksTickOnMondays() {
        TimelineLayout.Layout result = layout.layout(List.of(at("2026-12-02T10:00:00Z"), at("2026-12-28T10:00:00Z")),
                UTC);

        assertThat(result.unit()).isEqualTo(TimelineLayout.Unit.WEEK);
        assertThat(result.ticks()).extracting(TimelineLayout.Tick::date).containsExactly(LocalDate.of(2026, 11, 30),
                LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 21),
                LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 4));
    }

    @Test
    void theTicksFollowTheTimeZoneOfTheUser() {
        TimelineLayout.Layout result = layout.layout(List.of(at("2026-12-31T23:30:00Z")), ZoneId.of("Europe/Berlin"));

        assertThat(result.ticks().getFirst().date()).isEqualTo(LocalDate.of(2027, 1, 1));
    }

    @Test
    void entriesAtTheSameTimeTakeHigherLevelsOnBothSides() {
        Instant same = at("2026-12-24T12:00:00Z");
        TimelineLayout.Layout result = layout.layout(List.of(same, same, same, same, same), UTC);

        assertThat(result.placements()).extracting(TimelineLayout.Placement::level).containsExactly(0, 0, 1, 1, 2);
        assertThat(result.placements()).extracting(TimelineLayout.Placement::above)
                .containsExactly(true, false, true, false, true);
        assertThat(result.levelsAbove()).isEqualTo(3);
        assertThat(result.levelsBelow()).isEqualTo(2);
    }

    @Test
    void aLevelIsReusedOnceItsLastBoxEnds() {
        // Above the axis: the first and the third entry overlap, the fifth lies far right and goes back to level 0.
        TimelineLayout.Layout result = layout.layout(List.of(at("2026-01-01T00:00:00Z"), at("2026-01-02T00:00:00Z"),
                at("2026-01-03T00:00:00Z"), at("2026-01-04T00:00:00Z"), at("2026-12-01T00:00:00Z")), UTC);

        assertThat(result.placements()).extracting(TimelineLayout.Placement::level).containsExactly(0, 0, 1, 1, 0);
    }

    @Test
    void theBoxesOfOneLevelNeverOverlap() {
        List<Instant> times = new ArrayList<>();
        Instant time = at("2026-01-01T00:00:00Z");
        for (int index = 0; index < 40; index++) {
            time = time.plusSeconds((index * 7919L % 13) * 86_400L);
            times.add(time);
        }
        TimelineLayout.Layout result = layout.layout(times, UTC);

        double axis = result.axisRem();
        for (boolean above : new boolean[]{true, false}) {
            for (int level = 0; level < Math.max(result.levelsAbove(), result.levelsBelow()); level++) {
                double end = Double.NEGATIVE_INFINITY;
                for (TimelineLayout.Placement place : result.placements()) {
                    if (place.above() == above && place.level() == level) {
                        double start = place.percent() / 100 * axis;
                        assertThat(start).as("box on level %d", level).isGreaterThanOrEqualTo(end);
                        end = start + TimelineLayout.BOX_REM;
                    }
                }
            }
        }
    }
}
