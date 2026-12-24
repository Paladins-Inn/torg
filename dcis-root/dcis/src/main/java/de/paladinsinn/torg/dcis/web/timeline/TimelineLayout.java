/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.timeline;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

/**
 * The layout of the horizontal timeline of the decision points (ADR-062): the proportional position of each entry on
 * the axis, the ticks of the axis, and the lane of each entry. The layout is computed on the server and is
 * deterministic, so the same data always gives the same picture.
 * <ul>
 *     <li>The tick unit follows the span of the entries: years for two years or more, months for 90 days or more,
 *     weeks for 21 days or more, else days. The axis starts at the start of the unit of the first entry and ends at
 *     the end of the unit of the last entry, in the time zone of the user. At most one tick per {@link #TICK_REM}
 *     of the axis is shown; the others are skipped in equal steps.</li>
 *     <li>The entries alternate above and below the axis. On each side, an entry takes the lowest level whose boxes
 *     end before its own box starts (greedy), so the boxes of one side never overlap. A higher level has a longer
 *     stem.</li>
 *     <li>The overlap is computed for the smallest width of the axis, {@link #axisRem(int)}; a wider screen only adds
 *     space between the boxes.</li>
 * </ul>
 */
public final class TimelineLayout {
    /** The width of the box of an entry, in {@code rem}; the style sheet uses the same value. */
    public static final double BOX_REM = 12;
    /** The smallest space between two boxes of one level, in {@code rem}. */
    static final double GAP_REM = 0.75;
    /** The smallest width of the axis, in {@code rem}. */
    static final double MIN_AXIS_REM = 40;
    /** The smallest space between two labelled ticks, in {@code rem}. */
    static final double TICK_REM = 5;
    /** The span from which the ticks are years, in days. */
    static final long YEAR_SPAN_DAYS = 730;
    /** The span from which the ticks are months, in days. */
    static final long MONTH_SPAN_DAYS = 90;
    /** The span from which the ticks are weeks, in days. */
    static final long WEEK_SPAN_DAYS = 21;
    private static final double PERCENT = 100;

    /** The unit of the ticks of the axis. */
    public enum Unit {
        /** One tick per year (or per several years). */
        YEAR(ChronoUnit.YEARS),
        /** One tick per month (or per several months). */
        MONTH(ChronoUnit.MONTHS),
        /** One tick per week, starting on Monday. */
        WEEK(ChronoUnit.WEEKS),
        /** One tick per day (or per several days). */
        DAY(ChronoUnit.DAYS);

        private final ChronoUnit chrono;

        Unit(final ChronoUnit chrono) {
            this.chrono = chrono;
        }

        /**
         * @param date a day.
         * @return the first day of the unit that contains the day.
         */
        LocalDate floor(final LocalDate date) {
            return switch (this) {
                case YEAR -> date.withDayOfYear(1);
                case MONTH -> date.withDayOfMonth(1);
                case WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                case DAY -> date;
            };
        }

        /**
         * @param date  a day.
         * @param count the number of units.
         * @return the day the given number of units later.
         */
        LocalDate plus(final LocalDate date, final long count) {
            return date.plus(count, chrono);
        }

        /**
         * @param from the first day.
         * @param to   a later day.
         * @return the number of whole units between the days.
         */
        long between(final LocalDate from, final LocalDate to) {
            return chrono.between(from, to);
        }
    }

    /**
     * A tick of the axis.
     *
     * @param date    the day of the tick in the time zone of the user.
     * @param percent the position on the axis, from {@code 0} to {@code 100}.
     */
    public record Tick(LocalDate date, double percent) {
    }

    /**
     * The place of an entry.
     *
     * @param percent the position of the stem on the axis, from {@code 0} to {@code 100}.
     * @param above   {@code true} above the axis, {@code false} below it.
     * @param level   the level on its side, starting at {@code 0} next to the axis.
     */
    public record Placement(double percent, boolean above, int level) {
    }

    /**
     * The computed layout.
     *
     * @param unit        the unit of the ticks.
     * @param ticks       the ticks, the first at {@code 0} and the last at {@code 100} percent.
     * @param placements  the places of the entries, in the order of the given times.
     * @param levelsAbove the number of levels above the axis.
     * @param levelsBelow the number of levels below the axis.
     * @param axisRem     the smallest width of the axis, in {@code rem}.
     */
    public record Layout(Unit unit, List<Tick> ticks, List<Placement> placements, int levelsAbove, int levelsBelow,
                         double axisRem) {
        /**
         * Copies the lists.
         *
         * @param unit        the unit of the ticks.
         * @param ticks       the ticks.
         * @param placements  the places of the entries.
         * @param levelsAbove the number of levels above the axis.
         * @param levelsBelow the number of levels below the axis.
         * @param axisRem     the smallest width of the axis.
         */
        public Layout {
            ticks = List.copyOf(ticks);
            placements = List.copyOf(placements);
        }
    }

    /**
     * @param times the target times of the entries, in chronological order.
     * @param zone  the time zone of the user.
     * @return the layout; without times, no ticks and no placements.
     */
    public Layout layout(final List<Instant> times, final ZoneId zone) {
        double axis = axisRem(times.size());
        if (times.isEmpty()) {
            return new Layout(Unit.DAY, List.of(), List.of(), 0, 0, axis);
        }
        LocalDate first = LocalDate.ofInstant(times.getFirst(), zone);
        LocalDate last = LocalDate.ofInstant(times.getLast(), zone);
        Unit unit = unit(ChronoUnit.DAYS.between(first, last));
        LocalDate start = unit.floor(first);
        long units = unit.between(start, unit.plus(unit.floor(last), 1));
        long step = Math.max(1, (long) Math.ceil((double) units / maxTicks(axis)));
        long steps = (long) Math.ceil((double) units / step);
        LocalDate end = unit.plus(start, steps * step);
        Instant from = start.atStartOfDay(zone).toInstant();
        Instant to = end.atStartOfDay(zone).toInstant();

        List<Tick> ticks = new ArrayList<>();
        for (long index = 0; index <= steps; index++) {
            LocalDate date = unit.plus(start, index * step);
            ticks.add(new Tick(date, percent(date.atStartOfDay(zone).toInstant(), from, to)));
        }

        List<Placement> placements = new ArrayList<>();
        List<Double> aboveEnds = new ArrayList<>();
        List<Double> belowEnds = new ArrayList<>();
        for (int index = 0; index < times.size(); index++) {
            double position = percent(times.get(index), from, to);
            boolean above = index % 2 == 0;
            double boxStart = position / PERCENT * axis;
            int level = lane(above ? aboveEnds : belowEnds, boxStart, boxStart + BOX_REM + GAP_REM);
            placements.add(new Placement(position, above, level));
        }
        return new Layout(unit, ticks, placements, aboveEnds.size(), belowEnds.size(), axis);
    }

    /**
     * @param entries the number of entries.
     * @return the smallest width of the axis in {@code rem}: wide enough that evenly spread entries of one side fit
     * next to each other with half their boxes.
     */
    static double axisRem(final int entries) {
        return Math.max(MIN_AXIS_REM, Math.ceil(entries / 2.0) * BOX_REM / 2);
    }

    /**
     * @param spanDays the days between the first and the last entry.
     * @return the unit of the ticks for the span.
     */
    static Unit unit(final long spanDays) {
        if (spanDays >= YEAR_SPAN_DAYS) {
            return Unit.YEAR;
        }
        if (spanDays >= MONTH_SPAN_DAYS) {
            return Unit.MONTH;
        }
        if (spanDays >= WEEK_SPAN_DAYS) {
            return Unit.WEEK;
        }
        return Unit.DAY;
    }

    private static long maxTicks(final double axis) {
        return (long) Math.floor(axis / TICK_REM);
    }

    /** The lowest level whose last box ends before the start; a new level if there is none. */
    private static int lane(final List<Double> ends, final double start, final double end) {
        for (int level = 0; level < ends.size(); level++) {
            if (ends.get(level) <= start) {
                ends.set(level, end);
                return level;
            }
        }
        ends.add(end);
        return ends.size() - 1;
    }

    private static double percent(final Instant time, final Instant from, final Instant to) {
        return Duration.between(from, time).toMillis() * PERCENT / Duration.between(from, to).toMillis();
    }
}
