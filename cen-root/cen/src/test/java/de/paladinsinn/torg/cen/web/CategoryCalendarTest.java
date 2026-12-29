/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.application.port.in.ArticleTeaser;
import de.paladinsinn.torg.cen.domain.SourceKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The months of the calendar of a category page (ADR-065): the articles stand on their Core Earth Date, the
 * campaign decides the current day and month, the weeks start on Monday, and no value of the request breaks the calendar.
 */
class CategoryCalendarTest {
    /** New Year in Berlin, but still December in UTC. */
    private static final Instant NOW = Instant.parse("2026-12-31T23:30:00Z");
    private static final LocalDate TODAY = LocalDate.of(2020, 12, 31);
    private static final YearMonth DECEMBER = YearMonth.of(2020, 12);

    private final CategoryCalendar calendar = new CategoryCalendar();

    private static ArticleTeaser article(final String title, final String ced) {
        return new ArticleTeaser(UUID.randomUUID(), "delphi-council", SourceKind.MISSION, "de", true, title, "", null,
                "", LocalDate.parse(ced), NOW, NOW);
    }

    private CalendarView view(final YearMonth month, final Locale locale, final ArticleTeaser... articles) {
        return calendar.view(month, TODAY, List.of(articles),
                article -> new CalendarView.Entry(article.title(), article.language(), "/news"),
                other -> "/" + other, locale);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "2026", "2026-13", "december", "2026-1", "+10000-01", "+999999999-12", "0000-12",
        "-0001-01", "-999999999-01", "99999999999-01"})
    void aMissingMalformedOrExtremeMonthIsTheCurrentOneOfTheCampaign(final String month) {
        assertThat(calendar.shown(month, DECEMBER)).isEqualTo(DECEMBER);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0001-01", "2025-02", "9999-12"})
    void aMonthOfTheRequestIsShown(final String month) {
        YearMonth shown = calendar.shown(month, DECEMBER);

        assertThat(shown).hasToString(month);
        assertThat(view(shown, Locale.UK).weeks()).isNotEmpty().allSatisfy(week -> assertThat(week.days()).hasSize(7));
    }

    @Test
    void theNavigationEndsAtTheLimitsOfTheCalendar() {
        assertThat(view(CategoryCalendar.FIRST, Locale.UK)).satisfies(first -> {
            assertThat(first.previousUrl()).isNull();
            assertThat(first.nextUrl()).isEqualTo("/0001-02");
        });
        assertThat(view(CategoryCalendar.LAST, Locale.UK)).satisfies(last -> {
            assertThat(last.previousUrl()).isEqualTo("/9999-11");
            assertThat(last.nextUrl()).isNull();
        });
    }

    @Test
    void theMonthHasWholeWeeksFromMondayWithTheArticlesOnTheirDays() {
        CalendarView view = view(DECEMBER, Locale.GERMAN,
                article("First", "2020-12-01"), article("Second", "2020-12-01"),
                article("Late", "2020-12-14"));

        assertThat(view.month()).isEqualTo("Dezember 2020");
        assertThat(view.weekdays()).hasSize(7).first().asString().startsWith("Mo");
        assertThat(view.previousUrl()).isEqualTo("/2020-11");
        assertThat(view.nextUrl()).isEqualTo("/2021-01");
        assertThat(view.todayUrl()).isEqualTo("/2020-12");
        assertThat(view.empty()).isFalse();
        assertThat(view.weeks()).hasSize(5);
        // 30 November 2020 is a Monday
        assertThat(view.weeks().getFirst().days().getFirst()).isEqualTo(new CalendarView.Day(30, true, false, List.of()));
        assertThat(view.weeks().getFirst().days().get(1)).isEqualTo(new CalendarView.Day(1, false, false,
                List.of(new CalendarView.Entry("First", "de", "/news"), new CalendarView.Entry("Second", "de", "/news"))));
        assertThat(view.weeks().get(2).days().getFirst().entries()).extracting(CalendarView.Entry::title)
                .containsExactly("Late");
        assertThat(view.weeks().getLast().days().get(3)).isEqualTo(new CalendarView.Day(31, false, true, List.of()));
        assertThat(view.weeks().getLast().days().getLast().other()).isTrue();
    }

    @Test
    void theCurrentDayOfTheCampaignIsMarkedOnlyInItsMonth() {
        assertThat(view(DECEMBER, Locale.UK).weeks()).flatExtracting(CalendarView.Week::days)
                .filteredOn(CalendarView.Day::today).singleElement()
                .satisfies(day -> assertThat(day.number()).isEqualTo(31));
        assertThat(view(DECEMBER.plusMonths(2), Locale.UK).weeks()).flatExtracting(CalendarView.Week::days)
                .noneMatch(CalendarView.Day::today);
    }

    @Test
    void aMonthWithoutArticlesIsEmpty() {
        assertThat(view(DECEMBER, Locale.UK).empty()).isTrue();
    }
}
