/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.application.port.in.NewsQuery;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.core.application.paging.PageSize;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * The category pages (ADR-065): the released articles of one kind for a faction as tiles, as a list, or as a calendar.
 * An unknown category or faction answers 404; an unknown view, page, page size, or month falls back to a known one. The
 * pages need no session: only the session of a signed-in user keeps the page size.
 */
@Controller
public class CategoryController {
    /** The template of the category page. */
    static final String TEMPLATE = "cen/pages/category";
    /** The query parameter of the view. */
    static final String VIEW = "view";
    /** The query parameter of the page. */
    static final String PAGE = ListPager.PAGE;
    /** The query parameter of the month. */
    static final String MONTH = "month";

    private final NewsQuery news;
    private final CenFrames frames;
    private final NewsViews views;
    private final CategoryCalendar calendar;

    /**
     * @param news     the public pages.
     * @param frames   the page frames.
     * @param views    the models of the templates.
     * @param calendar the months of the calendar.
     */
    public CategoryController(final NewsQuery news, final CenFrames frames, final NewsViews views,
                              final CategoryCalendar calendar) {
        this.news = Objects.requireNonNull(news, "news");
        this.frames = Objects.requireNonNull(frames, "frames");
        this.views = Objects.requireNonNull(views, "views");
        this.calendar = Objects.requireNonNull(calendar, "calendar");
    }

    /**
     * @param area    the area of the kind, for example {@code mission}.
     * @param faction the slug of the faction, or {@code null} for {@code delphi-council}.
     * @param view    the view: {@code tiles}, {@code list}, or {@code calendar}.
     * @param page    the page of the tiles and of the list, starting at 1.
     * @param month   the month of the calendar as {@code yyyy-MM}, or {@code null} for the current one.
     * @param locale  the language of the reader.
     * @param request the request.
     * @param model   the model.
     * @return the template of the category page.
     */
    @GetMapping(CenFrame.CATEGORY_PATH + "{area}")
    @SuppressWarnings("java:S107") // one parameter for each part of the request
    public String category(@PathVariable("area") final String area,
                           @RequestParam(name = CenFrames.FACTION, required = false) final String faction,
                           @RequestParam(name = VIEW, required = false) final String view,
                           @RequestParam(name = PAGE, required = false) final String page,
                           @RequestParam(name = MONTH, required = false) final String month,
                           final Locale locale, final HttpServletRequest request, final Model model) {
        SourceKind kind = Arrays.stream(SourceKind.values()).filter(value -> value.area().equals(area)).findFirst()
                .orElseThrow(CategoryController::notFound);
        String slug = faction == null ? FactionCatalogue.DEFAULT : faction;
        CategoryLayout layout = CategoryLayout.of(view);
        model.addAttribute("page", layout == CategoryLayout.CALENDAR
                ? calendar(kind, slug, month, locale, request)
                : articles(kind, slug, layout, number(page), locale, request));
        return TEMPLATE;
    }

    private CategoryPage articles(final SourceKind kind, final String faction, final CategoryLayout layout,
                                  final int page, final Locale locale, final HttpServletRequest request) {
        PageChoice choice = PageChoice.of(request, PageSize.LIST);
        var found = news.category(faction, kind, locale.getLanguage(), page, choice.size().limit())
                .orElseThrow(CategoryController::notFound);
        CenFrame frame = frame(kind, faction, layout, PAGE, String.valueOf(found.page()), choice, locale, request);
        Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put(CenFrames.FACTION, faction);
        parameters.put(VIEW, layout.value());
        return views.category(frame, kind, layout, found, choice.parameter(), ListPager.of(
                frame.ctx() + CenFrame.CATEGORY_PATH + kind.area(), parameters, choice, found.page(), found.pages(),
                found.total()));
    }

    private CategoryPage calendar(final SourceKind kind, final String faction, final String wanted,
                                  final Locale locale, final HttpServletRequest request) {
        LocalDate today = news.currentCed();
        YearMonth month = calendar.shown(wanted, YearMonth.from(today));
        var found = news.calendar(faction, kind, locale.getLanguage(), month.atDay(1),
                month.plusMonths(1).atDay(1)).orElseThrow(CategoryController::notFound);
        // The calendar has no pages, but the way back to the tiles or the list keeps their page size.
        PageChoice choice = PageChoice.of(request, PageSize.LIST);
        CenFrame frame = frame(kind, faction, CategoryLayout.CALENDAR, MONTH, month.toString(), choice, locale, request);
        Function<YearMonth, String> urlOf = other ->
                NewsViews.layoutUrl(frame, kind, CategoryLayout.CALENDAR, choice.parameter()) + "&" + MONTH + "=" + other;
        return views.category(frame, kind, choice.parameter(), calendar.view(month, today, found,
                teaser -> NewsViews.entry(frame, teaser), urlOf, frame.t().locale()));
    }

    /** The frame of the page; the links of the language bar keep the view, the page size, and the page or month. */
    @SuppressWarnings("java:S107") // one parameter for each part of the address
    private CenFrame frame(final SourceKind kind, final String faction, final CategoryLayout layout,
                           final String position, final String value, final PageChoice choice,
                           final Locale locale, final HttpServletRequest request) {
        Map<String, String> query = new LinkedHashMap<>();
        query.put(CenFrames.FACTION, faction);
        query.put(VIEW, layout.value());
        if (choice.requested()) {
            query.put(PageSize.PARAMETER, choice.parameter());
        }
        query.put(position, value);
        CenFrame frame = frames.frame(request, locale, null, faction, CenFrame.CATEGORY_PATH + kind.area(), query);
        return frame.withCategory(kind.area());
    }

    /** The page of the parameter; the first one for a value that is no number. */
    private static int number(final String page) {
        try {
            return Integer.parseInt(page);
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
