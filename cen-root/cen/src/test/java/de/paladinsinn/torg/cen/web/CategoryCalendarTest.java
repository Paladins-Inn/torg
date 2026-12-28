/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.application.port.in.ArticleTeaser;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The months of the calendar of a category page (ADR-065): the time zone of the reader decides the day of an article and
 * the current month, the weeks start on Monday, and no value of the request breaks the calendar.
 */
class CategoryCalendarTest {
    /** New Year in Berlin, but still December in UTC. */
    private static final Instant NOW = Instant.parse("2026-12-31T23:30:00Z");
    private static final YearMonth DECEMBER = YearMonth.of(2026, 12);

    private static CategoryCalendar calendar(final String zone) {
        return new CategoryCalendar(new UserTime(null, new TorgI18nProperties(), Clock.fixed(NOW, ZoneOffset.UTC))
                .withZone(ZoneId.of(zone), Locale.UK));
    }

    private static ArticleTeaser article(final String title, final String happened) {
        return new ArticleTeaser(UUID.randomUUID(), "delphi-council", SourceKind.MISSION, "de", true, title, "", null,
                "", Instant.parse(happened), NOW);
    }

    private static CalendarView view(final CategoryCalendar calendar, final YearMonth month, final Locale locale,
                                     final ArticleTeaser... articles) {
        return calendar.view(month, List.of(articles),
                article -> new CalendarView.Entry(article.title(), article.language(), "/news"),
                other -> "/" + other, locale);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "2026", "2026-13", "december", "2026-1", "+10000-01", "+999999999-12", "0000-12",
        "-0001-01", "-999999999-01", "99999999999-01"})
    void aMissingMalformedOrExtremeMonthIsTheCurrentOneOfTheReader(final String month) {
        assertThat(calendar("Europe/Berlin").shown(month)).isEqualTo(YearMonth.of(2027, 1));
        assertThat(calendar("UTC").shown(month)).isEqualTo(DECEMBER);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0001-01", "2025-02", "9999-12"})
    void aMonthOfTheRequestIsShown(final String month) {
        for (String zone : new String[] {"Pacific/Kiritimati", "Pacific/Pago_Pago"}) {
            CategoryCalendar calendar = calendar(zone);
            YearMonth shown = calendar.shown(month);

            assertThat(shown).hasToString(month);
            assertThat(calendar.start(shown)).isBefore(calendar.start(shown.plusMonths(1)));
            assertThat(view(calendar, shown, Locale.UK).weeks()).isNotEmpty()
                    .allSatisfy(week -> assertThat(week.days()).hasSize(7));
        }
    }

    @Test
    void theNavigationEndsAtTheLimitsOfTheCalendar() {
        assertThat(view(calendar("UTC"), CategoryCalendar.FIRST, Locale.UK)).satisfies(first -> {
            assertThat(first.previousUrl()).isNull();
            assertThat(first.nextUrl()).isEqualTo("/0001-02");
        });
        assertThat(view(calendar("UTC"), CategoryCalendar.LAST, Locale.UK)).satisfies(last -> {
            assertThat(last.previousUrl()).isEqualTo("/9999-11");
            assertThat(last.nextUrl()).isNull();
        });
    }

    @Test
    void theMonthHasWholeWeeksFromMondayWithTheArticlesOnTheirDays() {
        CalendarView view = view(calendar("UTC"), DECEMBER, Locale.GERMAN,
                article("First", "2026-12-01T10:00:00Z"), article("Second", "2026-12-01T11:00:00Z"),
                article("Late", "2026-12-14T23:30:00Z"));

        assertThat(view.month()).isEqualTo("Dezember 2026");
        assertThat(view.weekdays()).hasSize(7).first().asString().startsWith("Mo");
        assertThat(view.previousUrl()).isEqualTo("/2026-11");
        assertThat(view.nextUrl()).isEqualTo("/2027-01");
        assertThat(view.todayUrl()).isEqualTo("/2026-12");
        assertThat(view.empty()).isFalse();
        assertThat(view.weeks()).hasSize(5);
        // 30 November 2026 is a Monday
        assertThat(view.weeks().getFirst().days().getFirst()).isEqualTo(new CalendarView.Day(30, true, false, List.of()));
        assertThat(view.weeks().getFirst().days().get(1)).isEqualTo(new CalendarView.Day(1, false, false,
                List.of(new CalendarView.Entry("First", "de", "/news"), new CalendarView.Entry("Second", "de", "/news"))));
        assertThat(view.weeks().get(2).days().getFirst().entries()).extracting(CalendarView.Entry::title)
                .containsExactly("Late");
        assertThat(view.weeks().getLast().days().get(3)).isEqualTo(new CalendarView.Day(31, false, true, List.of()));
        assertThat(view.weeks().getLast().days().getLast().other()).isTrue();
    }

    @Test
    void theZoneOfTheReaderDecidesTheDay() {
        CalendarView view = view(calendar("Europe/Berlin"), DECEMBER, Locale.UK, article("Late", "2026-12-14T23:30:00Z"));

        assertThat(view.weeks().get(2).days().getFirst().entries()).isEmpty();
        assertThat(view.weeks().get(2).days().get(1).entries()).hasSize(1);
        assertThat(calendar("Europe/Berlin").start(DECEMBER)).isEqualTo("2026-11-30T23:00:00Z");
    }

    @Test
    void aMonthWithoutArticlesIsEmpty() {
        assertThat(view(calendar("UTC"), DECEMBER, Locale.UK).empty()).isTrue();
    }
}
