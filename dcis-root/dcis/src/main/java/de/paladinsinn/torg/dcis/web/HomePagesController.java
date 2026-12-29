/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.application.article.ArticleQuery;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.dcis.application.port.in.BulletinBoardQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.CalendarSectionView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.HomeBriefingsView;
import de.paladinsinn.torg.dcis.web.model.HomeView;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.YearMonth;
import java.util.List;
import java.util.Locale;

/**
 * The home page of the DCIS ({@code GET /}): the article {@code home} (ADR-054) and the bulletin board of the faction
 * of the session (ADR-043), that is the active notes to operatives and the briefings with open places, as list or as
 * calendar. The page is public, for anonymous visitors too; the details of the entries need a login. Without the
 * article, for example without the mounted data image, the page shows the bulletin board alone.
 *
 * <p>An HTMX request (header {@code HX-Request}) gets the briefings alone, so that the switch between list and
 * calendar, the month navigation, and the paging swap them in place (ADR-021).</p>
 */
@Controller
public class HomePagesController {
    /** The slug of the article of the home page. */
    static final String ARTICLE = "home";
    private static final String VIEW = "dcis/pages/home";
    private static final String VIEW_LIST = "dcis/fragments/homeBriefings";
    private static final String VIEW_CALENDAR = "dcis/fragments/calendarResults";
    private static final String CALENDAR = "calendar";
    private static final String HX_REQUEST = "HX-Request";
    /** The most briefings a calendar month shows. */
    private static final int CALENDAR_LIMIT = 200;

    private final ArticleQuery articles;
    private final ArticleRenderer renderer;
    private final BulletinBoardQuery board;
    private final OperativeCallerFactory callers;
    private final FactionSelection selection;
    private final DcisViewMapper views;
    private final HomeViewMapper mapper;
    private final CalendarMonths months;
    /** The tiles of the rated decision points (ADR-062); {@code null} shows none. */
    private final HomeDecisionPoints decisionPoints;

    /**
     * Without the decision points.
     *
     * @param articles  the articles.
     * @param renderer  the Markdown renderer of the articles.
     * @param board     the bulletin board.
     * @param callers   the factory of the use-case callers.
     * @param selection the faction of the session.
     * @param views     the mapper of the frame.
     * @param mapper    the mapper of the home page.
     * @param months    the months of the calendar.
     */
    // Explicit constructor: it keeps the signature from before the decision points (ADR-062).
    public HomePagesController(final ArticleQuery articles, final ArticleRenderer renderer,
                               final BulletinBoardQuery board, final OperativeCallerFactory callers,
                               final FactionSelection selection, final DcisViewMapper views,
                               final HomeViewMapper mapper, final CalendarMonths months) {
        this(articles, renderer, board, callers, selection, views, mapper, months, null);
    }

    /**
     * @param articles       the articles.
     * @param renderer       the Markdown renderer of the articles.
     * @param board          the bulletin board.
     * @param callers        the factory of the use-case callers.
     * @param selection      the faction of the session.
     * @param views          the mapper of the frame.
     * @param mapper         the mapper of the home page.
     * @param months         the months of the calendar.
     * @param decisionPoints the tiles of the rated decision points; {@code null} shows none.
     */
    // Explicit constructor: Spring uses it; the decision points are optional for the constructor above.
    @Autowired
    public HomePagesController(final ArticleQuery articles, final ArticleRenderer renderer,
                               final BulletinBoardQuery board, final OperativeCallerFactory callers,
                               final FactionSelection selection, final DcisViewMapper views,
                               final HomeViewMapper mapper, final CalendarMonths months,
                               final HomeDecisionPoints decisionPoints) {
        this.articles = articles;
        this.renderer = renderer;
        this.board = board;
        this.callers = callers;
        this.selection = selection;
        this.views = views;
        this.mapper = mapper;
        this.months = months;
        this.decisionPoints = decisionPoints;
    }

    /**
     * @param view           {@code calendar} for the calendar of the briefings; the list otherwise.
     * @param month          the month of the calendar as {@code yyyy-MM}; the current month if missing or invalid.
     * @param page           the page of the list, starting at 1.
     * @param locale         the language of the session, which chooses the language of the article.
     * @param authentication the user, if any.
     * @param request        the request.
     * @param response       the response.
     * @param model          the model.
     * @return the home page, or the briefings alone for an HTMX request.
     */
    @GetMapping(Frame.HOME)
    public String home(
            @RequestParam(required = false) final String view,
            @RequestParam(required = false) final String month,
            @RequestParam(defaultValue = "1") final int page,
            final Locale locale,
            final Authentication authentication,
            final HttpServletRequest request,
            final HttpServletResponse response,
            final Model model) {
        OperativeCaller caller = callers.from(authentication);
        String faction = selection.current(request);
        Frame frame = views.frame(request, caller, faction);
        HomeBriefingsView list = null;
        CalendarSectionView calendar = null;
        if (CALENDAR.equals(view)) {
            YearMonth shown = months.shown(month);
            // The bulletin board starts at now at the earliest, so a month of the past shows no briefing.
            calendar = mapper.briefingCalendar(frame, shown, months.today(), board.openBriefings(faction,
                    months.start(shown), PageSupport.pageRequest(1, CALENDAR_LIMIT), caller).content());
        } else {
            list = mapper.briefingList(frame, board.openBriefings(faction, null,
                    PageSizes.pageRequest(request, page, PageSize.LIST), caller));
        }
        // The same URL answers with the whole page or the briefings alone; caches must keep both apart.
        response.setHeader(HttpHeaders.VARY, HX_REQUEST);
        if (request.getHeader(HX_REQUEST) != null) {
            model.addAttribute("view", calendar != null ? calendar : list);
            return calendar != null ? VIEW_CALENDAR : VIEW_LIST;
        }
        var article = articles.viewBySlug(ARTICLE, locale);
        model.addAttribute("view", new HomeView(frame, article.map(found -> found.title()).orElse(null),
                article.map(found -> renderer.render(found.text(),
                        FactionArticleImages.context(request, faction))).orElse(null),
                mapper.notes(frame, board.activeNotes(faction, null)), list, calendar,
                decisionPoints == null ? List.of() : decisionPoints.tiles(frame, faction),
                article.map(found -> found.language().toLanguageTag()).orElse(null)));
        return VIEW;
    }
}
