/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.application.article.ArticleQuery;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.domain.article.Article;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BriefingTeaser;
import de.paladinsinn.torg.dcis.application.port.in.BulletinBoardQuery;
import de.paladinsinn.torg.dcis.application.port.in.NoteTeaser;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.web.model.Brand;
import de.paladinsinn.torg.dcis.web.model.CalendarSectionView;
import de.paladinsinn.torg.dcis.web.model.Frame;
import de.paladinsinn.torg.dcis.web.model.HomeBriefingsView;
import de.paladinsinn.torg.dcis.web.model.HomeView;
import de.paladinsinn.torg.dcis.web.model.NoteTile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.ui.ConcurrentModel;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The home page: the article {@code home} if there is one, the active notes, and the briefings with open places as
 * list or as calendar; an HTMX request gets the briefings alone.
 */
class HomePagesControllerTest {
    private static final OperativeCaller ANONYMOUS = OperativeCaller.anonymous();
    private static final OperativeCaller PLAYER = new OperativeCaller("alice", Set.of("PLAYER"),
            UUID.fromString("90000000-0000-4000-8000-000000000001"));

    private final ArticleQuery articles = mock(ArticleQuery.class);
    private final BulletinBoardQuery board = mock(BulletinBoardQuery.class);
    private final OperativeCallerFactory callers = mock(OperativeCallerFactory.class);
    private final FactionSelection selection = mock(FactionSelection.class);
    private final DcisViewMapper views = mock(DcisViewMapper.class);
    private final HomeViewMapper mapper = mock(HomeViewMapper.class);
    private final FormDates dates = mock(FormDates.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-21T10:00:00Z"), ZoneOffset.UTC);
    private final HomePagesController controller = new HomePagesController(articles, new ArticleRenderer(), board,
            callers, selection, views, mapper, new CalendarMonths(dates, clock));
    private final Authentication auth = mock(Authentication.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final ConcurrentModel model = new ConcurrentModel();
    private final Frame frame = new Frame(null, "", "f", new Brand("DCIS", null), List.of(), List.of(), false, false,
            null, null, "/", List.of());
    private final Page<BriefingTeaser> open = new Page<>(List.of(), 0, BriefingViewMapper.PAGE_SIZE, 0);
    private final List<NoteTeaser> active = List.of();
    private final List<NoteTile> noteTiles = List.of();
    private final HomeBriefingsView list = mock(HomeBriefingsView.class);
    private final CalendarSectionView calendar = mock(CalendarSectionView.class);

    @BeforeEach
    void setUp() {
        when(callers.from(auth)).thenReturn(ANONYMOUS);
        when(selection.current(request)).thenReturn("f");
        when(views.frame(any(), any(), any())).thenReturn(frame);
        when(dates.zone()).thenReturn(ZoneId.of("UTC"));
        when(board.activeNotes("f", null)).thenReturn(active);
        when(mapper.notes(frame, active)).thenReturn(noteTiles);
    }

    @Test
    void thePageShowsTheArticleTheNotesAndTheListOfTheBriefings() {
        Article home = new Article(UUID.fromString("e47f43b8-ccd3-4d86-b37b-1ad813696d93"), "home", "Welcome",
                "## Hello\n\n<script>x()</script>Text", Locale.GERMAN);
        when(articles.viewBySlug("home", Locale.GERMAN)).thenReturn(Optional.of(home));
        when(board.openBriefings("f", null, new PageRequest(1, BriefingViewMapper.PAGE_SIZE), ANONYMOUS))
                .thenReturn(open);
        when(mapper.briefingList(frame, open)).thenReturn(list);

        String page = controller.home(null, null, 2, Locale.GERMAN, auth, request, response, model);

        assertThat(page).isEqualTo("dcis/pages/home");
        assertThat(response.getHeader("Vary")).isEqualTo("HX-Request");
        HomeView view = (HomeView) model.getAttribute("view");
        assertThat(view.frame()).isSameAs(frame);
        assertThat(view.articleTitle()).isEqualTo("Welcome");
        assertThat(view.articleHtml()).contains("<h2>Hello</h2>").doesNotContain("script");
        assertThat(view.notes()).isSameAs(noteTiles);
        assertThat(view.briefings()).isSameAs(list);
        assertThat(view.calendar()).isNull();
    }

    @Test
    void withoutTheArticleThePageShowsTheBulletinBoardAlone() {
        when(articles.viewBySlug("home", Locale.ENGLISH)).thenReturn(Optional.empty());
        when(board.openBriefings("f", null, new PageRequest(0, BriefingViewMapper.PAGE_SIZE), ANONYMOUS))
                .thenReturn(open);
        when(mapper.briefingList(frame, open)).thenReturn(list);

        String page = controller.home("list", null, 1, Locale.ENGLISH, auth, request, response, model);

        assertThat(page).isEqualTo("dcis/pages/home");
        HomeView view = (HomeView) model.getAttribute("view");
        assertThat(view.articleTitle()).isNull();
        assertThat(view.articleHtml()).isNull();
        assertThat(view.briefings()).isSameAs(list);
    }

    @Test
    void theCalendarShowsTheBriefingsFromTheStartOfTheMonthForTheCaller() {
        when(callers.from(auth)).thenReturn(PLAYER);
        when(articles.viewBySlug("home", Locale.ENGLISH)).thenReturn(Optional.empty());
        List<BriefingTeaser> teasers = List.of(new BriefingTeaser(UUID.randomUUID(), "SYN Mission",
                OffsetDateTime.parse("2027-01-05T18:00:00Z"), "SYN table", 3, null));
        when(board.openBriefings("f", OffsetDateTime.parse("2027-01-01T00:00:00Z"), new PageRequest(0, 200), PLAYER))
                .thenReturn(new Page<>(teasers, 0, 200, 1));
        when(mapper.briefingCalendar(frame, YearMonth.of(2027, 1), LocalDate.of(2026, 12, 21), teasers))
                .thenReturn(calendar);

        String page = controller.home("calendar", "2027-01", 1, Locale.ENGLISH, auth, request, response, model);

        assertThat(page).isEqualTo("dcis/pages/home");
        HomeView view = (HomeView) model.getAttribute("view");
        assertThat(view.calendar()).isSameAs(calendar);
        assertThat(view.briefings()).isNull();
    }

    @Test
    void anHtmxRequestGetsTheListAlone() {
        request.addHeader("HX-Request", "true");
        when(board.openBriefings("f", null, new PageRequest(2, BriefingViewMapper.PAGE_SIZE), ANONYMOUS))
                .thenReturn(open);
        when(mapper.briefingList(frame, open)).thenReturn(list);

        String page = controller.home(null, null, 3, Locale.ENGLISH, auth, request, response, model);

        assertThat(page).isEqualTo("dcis/fragments/homeBriefings");
        assertThat(model.getAttribute("view")).isSameAs(list);
        assertThat(response.getHeader("Vary")).isEqualTo("HX-Request");
        verifyNoInteractions(articles);
    }

    @Test
    void anHtmxRequestGetsTheCalendarAloneOfTheCurrentMonthForAMalformedMonth() {
        request.addHeader("HX-Request", "true");
        when(board.openBriefings("f", OffsetDateTime.parse("2026-12-01T00:00:00Z"), new PageRequest(0, 200),
                ANONYMOUS)).thenReturn(new Page<>(List.of(), 0, 200, 0));
        when(mapper.briefingCalendar(frame, YearMonth.of(2026, 12), LocalDate.of(2026, 12, 21), List.of()))
                .thenReturn(calendar);

        String page = controller.home("calendar", "December", 1, Locale.ENGLISH, auth, request, response, model);

        assertThat(page).isEqualTo("dcis/fragments/calendarResults");
        assertThat(model.getAttribute("view")).isSameAs(calendar);
        verifyNoInteractions(articles);
    }
}
