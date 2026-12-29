/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ListView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Paging;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static de.paladinsinn.torg.core.security.web.WebFixtures.EN;
import static de.paladinsinn.torg.core.security.web.WebFixtures.OWNER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * The selectable page size of the profile list, as a table and as tiles, and of the history of a profile (ADR-054): the
 * choice, its session, the links, and the selector.
 */
@ExtendWith(MockitoExtension.class)
class UserProfilePageSizeTest {
    private static final String BASE = "/user-profile";
    private static final String HISTORY = BASE + "/" + OWNER_ID + "/history";

    private static TemplateEngine engine;

    @Mock
    private UserProfileQuery query;
    @Mock
    private UserProfileCommand command;
    @Mock
    private DiscordLink discord;
    @Mock
    private AccountLifecycle lifecycle;
    private final MockHttpSession session = new MockHttpSession();
    /** The number of entries of every list. */
    private long total = 700;
    private MockMvc mvc;

    @BeforeAll
    static void createEngine() {
        engine = TemplateEngine.create(new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-user-profile-page-size-test-classes"), ContentType.Html,
                UserProfilePageSizeTest.class.getClassLoader());
    }

    @BeforeEach
    void setUp() {
        var settings = settings(25);
        var views = new UserProfileViews(WebFixtures.access(false), WebFixtures.lifetime(), settings,
                WebFixtures.time(), List.of(), WebFixtures.CLOCK, WebFixtures.messages());
        mvc = MockMvcBuilders.standaloneSetup(new UserProfilePagesController(query, command, discord, lifecycle,
                WebFixtures.access(false), new SecurityCallerFactory(WebFixtures.catalogue()), views, settings)).build();
        // The use cases answer pages of the requested size.
        lenient().when(query.list(any(), any(), any())).thenAnswer(call -> {
            PageRequest request = call.getArgument(1);
            return new Page<>(List.of(WebFixtures.other()), request.page(), request.size(), total);
        });
        lenient().when(query.history(eq(OWNER_ID), any(PageRequest.class), any())).thenAnswer(call -> {
            PageRequest request = call.getArgument(1);
            return new Page<>(List.of(), request.page(), request.size(), total);
        });
    }

    private static UserProfileWebSettings settings(final int pageSize) {
        return new UserProfileWebSettings(BASE, "app/userProfilePage", "/login", "X-API-Key", "/link", pageSize, true, true,
                true);
    }

    private MvcResult send(final MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.session(session)).andReturn();
    }

    private ListView list(final MockHttpServletRequestBuilder request) throws Exception {
        return ((UserProfilePage) send(request.principal(WebFixtures.admin())).getModelAndView().getModel()
                .get(UserProfilePage.MODEL)).list();
    }

    private HistoryView history(final String size) throws Exception {
        var request = get(HISTORY).principal(WebFixtures.ownerUser());
        return (HistoryView) send(size == null ? request : request.param("size", size)).getModelAndView().getModel()
                .get("view");
    }

    private int listSize() {
        var request = ArgumentCaptor.forClass(PageRequest.class);
        verify(query, atLeastOnce()).list(any(), request.capture(), any());
        return request.getValue().size();
    }

    private static String render(final String template, final Object view) {
        var output = new StringOutput();
        engine.render(template, Map.of("view", view, "t", EN), output);
        return output.toString();
    }

    @ParameterizedTest
    @CsvSource({"10,10", "25,25", "50,50", "75,75", "100,100", "150,150", "all,500"})
    void everySizeIsSelectableAndStaysForAllLists(final String size, final int limit) throws Exception {
        var view = list(get(BASE).param("size", size));

        assertThat(listSize()).isEqualTo(limit);
        assertThat(view.paging().sizes().size().value()).isEqualTo(size);
        assertThat(session.getAttribute(PageSize.SESSION_ATTRIBUTE)).isEqualTo(size);
        list(get(BASE));
        assertThat(listSize()).as("the next list without the parameter").isEqualTo(limit);
        assertThat(history(null).paging().sizes().size().value()).isEqualTo(size);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "0", "11", "-1", "250", "501", "every"})
    void anInvalidSizeIsNoChoice(final String size) throws Exception {
        var view = list(get(BASE).param("size", size));

        assertThat(listSize()).isEqualTo(25);
        assertThat(view.paging().sizes().requested()).isFalse();
        assertThat(view.paging().nextUrl()).isEqualTo(BASE + "?page=2");
        assertThat(session.getAttribute(PageSize.SESSION_ATTRIBUTE)).isNull();
        assertThat(history(size).paging().sizes().size()).isEqualTo(PageSize.HISTORY);
    }

    @Test
    void aSizeOfAForeignTypeInTheSessionIsNoChoice() throws Exception {
        session.setAttribute(PageSize.SESSION_ATTRIBUTE, 50);

        list(get(BASE));

        assertThat(listSize()).isEqualTo(25);
    }

    @Test
    void theSameChoiceWritesTheSessionOnce() throws Exception {
        list(get(BASE).param("size", "50"));
        Object first = session.getAttribute(PageSize.SESSION_ATTRIBUTE);

        list(get(BASE).param("size", "50"));

        assertThat(session.getAttribute(PageSize.SESSION_ATTRIBUTE)).isSameAs(first);
    }

    @Test
    void anAnonymousReaderGetsNoSessionForTheChoice() throws Exception {
        var result = mvc.perform(get(BASE).param("size", "50")).andReturn();

        assertThat(listSize()).isEqualTo(50);
        assertThat(result.getRequest().getSession(false)).isNull();
        var view = ((UserProfilePage) result.getModelAndView().getModel().get(UserProfilePage.MODEL)).list();
        assertThat(view.paging().nextUrl()).isEqualTo(BASE + "?size=50&page=2");
    }

    @Test
    void theChoiceKeepsTheFilterAndTheViewAndLeadsToTheFirstPage() throws Exception {
        var tiles = list(get(BASE).param("size", "50").param("text", "a&b").param("role", "admin").param("view", "tiles")
                .param("includeLocked", "true").param("page", "3"));

        assertThat(tiles.paging().sizes().state()).containsExactly(Map.entry("text", "a&b"), Map.entry("role", "admin"),
                Map.entry("includeLocked", "true"), Map.entry("view", "tiles"));
        assertThat(tiles.paging().previousUrl()).contains("size=50", "view=tiles", "page=2");
        assertThat(tiles.listUrl()).contains("size=50").doesNotContain("view=tiles");
        assertThat(tiles.tilesUrl()).contains("size=50", "view=tiles");
        assertThat(render("torg/user-profile/list.jte", tiles)).contains("torg-up-tiles", "id=\"torg-up-filter\"",
                "<input type=\"hidden\" form=\"torg-up-filter\" name=\"size\" value=\"50\">",
                "<select class=\"form-select form-select-sm w-auto\" id=\"torg-up-results-size\" name=\"size\"",
                "<option value=\"50\" selected>50</option>", "hx-trigger=\"change\"", "<noscript><button",
                "name=\"text\" value=\"a&amp;b\"");
    }

    @Test
    void theTableOffersTheSelectorWithoutAChoice() throws Exception {
        String html = render("torg/user-profile/list.jte", list(get(BASE)));

        assertThat(html).contains("<table", "id=\"torg-up-results-size\"", "<option value=\"25\" selected>25</option>")
                .doesNotContain("form=\"torg-up-filter\"", "at most");
    }

    @Test
    void theSelectorShowsForASinglePageButNotForAShortList() throws Exception {
        total = 11;
        assertThat(render("torg/user-profile/results.jte", list(get(BASE)))).contains("id=\"torg-up-results-size\"")
                .doesNotContain("rel=\"next\"", "rel=\"prev\"");
        total = 10;
        assertThat(render("torg/user-profile/results.jte", list(get(BASE)))).doesNotContain("torg-up-results-size");
    }

    @Test
    void allIsCutAtItsLimitWithANoteAndANextPage() throws Exception {
        var view = list(get(BASE).param("size", "all"));

        assertThat(view.paging().pages()).isEqualTo(2);
        assertThat(view.paging().nextUrl()).isEqualTo(BASE + "?size=all&page=2");
        assertThat(render("torg/user-profile/results.jte", view)).contains("“All” shows at most 500 entries per page.",
                "aria-describedby=\"torg-up-results-size-note\"");
    }

    @Test
    void aPagerWithoutHtmxAlwaysShowsItsButton() throws Exception {
        Paging paging = list(get(BASE)).paging();
        var output = new StringOutput();

        engine.render("torg/user-profile/pager.jte", Map.of("paging", paging, "t", EN), output);

        assertThat(output.toString()).contains("id=\"torg-up-size\"", "</i>Apply</button>")
                .doesNotContain("<noscript>", "hx-");
    }

    @Test
    void theHistoryStartsWithTenEntriesAndKeepsAChoiceInItsLinks() throws Exception {
        var fallback = history(null);
        var chosen = history("50");

        assertThat(fallback.paging().pages()).isEqualTo(70);
        assertThat(fallback.paging().older()).isEqualTo(HISTORY + "?page=2");
        assertThat(chosen.paging().older()).isEqualTo(HISTORY + "?page=2&size=50");
        assertThat(HistoryFragment.render(chosen)).contains("id=\"torg-up-history-pager-size\"",
                "<option value=\"50\" selected>50</option>");
    }

    /** The application sets the page size without a choice; a size that nobody can select counts as the default. */
    @Test
    void onlyASelectableSettingChangesTheDefault() {
        assertThat(settings(50).listPageSize()).isEqualTo(new PageSize("50"));
        assertThat(settings(7).listPageSize()).isEqualTo(PageSize.LIST);
    }
}
