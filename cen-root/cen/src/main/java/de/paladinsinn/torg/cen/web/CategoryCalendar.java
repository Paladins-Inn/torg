/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.application.port.in.ArticleTeaser;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The months of the calendar of a category page (ADR-065) in the time zone of the reader (ADR-044). The calendar knows
 * the years 1 to 9999, the years of the format {@code yyyy-MM}.
 */
@Component
public class CategoryCalendar {
    /** The first month of the calendar. */
    static final YearMonth FIRST = YearMonth.of(1, 1);
    /** The last month of the calendar. */
    static final YearMonth LAST = YearMonth.of(9999, 12);

    private final UserTime time;

    /**
     * @param time the time zone of the reader and today.
     */
    public CategoryCalendar(final UserTime time) {
        this.time = Objects.requireNonNull(time, "time");
    }

    /**
     * @param month the month of the request as {@code yyyy-MM}; may be {@code null}.
     * @return the month; the current month if the value is missing, malformed, or out of range.
     */
    public YearMonth shown(final String month) {
        YearMonth current = YearMonth.from(time.today());
        if (month == null) {
            return current;
        }
        try {
            YearMonth wanted = YearMonth.parse(month);
            return wanted.isBefore(FIRST) || wanted.isAfter(LAST) ? current : wanted;
        } catch (DateTimeParseException invalid) {
            return current;
        }
    }

    /**
     * @param month a month.
     * @return the start of its first day.
     */
    public Instant start(final YearMonth month) {
        return month.atDay(1).atStartOfDay(time.zone()).toInstant();
    }

    /**
     * @param month    the shown month.
     * @param articles the articles of the month in their order.
     * @param entryOf  the entry of an article.
     * @param urlOf    the address of the calendar of a month.
     * @param locale   the language of the page.
     * @return the calendar: the whole weeks of the month, with every article on its day.
     */
    public CalendarView view(final YearMonth month, final List<ArticleTeaser> articles,
                             final Function<ArticleTeaser, CalendarView.Entry> entryOf,
                             final Function<YearMonth, String> urlOf, final Locale locale) {
        LocalDate today = time.today();
        Map<LocalDate, List<CalendarView.Entry>> byDay = articles.stream().collect(Collectors.groupingBy(
                article -> LocalDate.ofInstant(article.date(), time.zone()),
                Collectors.mapping(entryOf, Collectors.toList())));
        List<CalendarView.Week> weeks = new ArrayList<>();
        for (LocalDate monday = month.atDay(1).with(DayOfWeek.MONDAY); !monday.isAfter(month.atEndOfMonth());
                monday = monday.plusWeeks(1)) {
            weeks.add(new CalendarView.Week(IntStream.range(0, DayOfWeek.values().length).mapToObj(monday::plusDays)
                    .map(day -> new CalendarView.Day(day.getDayOfMonth(), !YearMonth.from(day).equals(month),
                            day.equals(today), byDay.getOrDefault(day, List.of())))
                    .toList()));
        }
        return new CalendarView(
                month.getMonth().getDisplayName(TextStyle.FULL_STANDALONE, locale) + " " + month.getYear(),
                month.equals(FIRST) ? null : urlOf.apply(month.minusMonths(1)),
                month.equals(LAST) ? null : urlOf.apply(month.plusMonths(1)),
                urlOf.apply(YearMonth.from(today)),
                Arrays.stream(DayOfWeek.values()).map(day -> day.getDisplayName(TextStyle.SHORT, locale)).toList(),
                weeks, articles.isEmpty());
    }
}
