/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.api.security.CurrentUserCensorFactory;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.PublicationSelection;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.ResolvedEntry;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogCategoryRegistry;
import de.paladinsinn.torg.codex.domain.markup.Censor;
import de.paladinsinn.torg.codex.domain.markup.ConditionalBlockProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityBlockProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityReferenceProcessor;
import de.paladinsinn.torg.codex.domain.markup.GameTokenProcessor;
import de.paladinsinn.torg.codex.domain.markup.MarkdownProcessor;
import de.paladinsinn.torg.codex.domain.markup.RawHtmlProcessor;
import de.paladinsinn.torg.codex.domain.markup.TorgMarkupService;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.model.Perk;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import de.paladinsinn.torg.codex.web.codex.model.CatalogPageRequest;
import de.paladinsinn.torg.codex.web.codex.model.PaginationViewModel;
import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.codex.web.codex.model.TableViewModel;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Pagination of long catalog tables (ADR-021): the controller resolves the page and the page size from the request
 * and the session, the mapper slices the sorted and filtered entries, and the templates render the bar. Synthetic
 * browse results provide the long lists, so no proprietary data is needed.
 */
class CatalogPaginationTest {

    private static final String BAR = "<nav aria-label=\"Pagination\">";
    private static final Pattern ROW_LINK = Pattern.compile("<a href=\"/perks/perk-\\d+\"");
    private static final Pattern PUBLICATION_TILE = Pattern.compile("href=\"/publications/pub-\\d+\"");

    private CatalogBrowseQuery browseQuery;
    private CodexCategoryController controller;
    private int perkCount;
    private int publicationCount;

    @BeforeEach
    void setUp() {
        browseQuery = mock(CatalogBrowseQuery.class);
        CurrentUserCensorFactory censorFactory = mock(CurrentUserCensorFactory.class);
        when(censorFactory.create()).thenReturn(Censor.of(markupService(), Set.of("core-rulebook")));
        controller = new CodexCategoryController(browseQuery, new CodexViewMapper(censorFactory));
        when(browseQuery.browse(eq(CatalogArea.PERK), any())).thenAnswer(invocation ->
                result(CatalogArea.PERK, perks(perkCount), invocation.getArgument(1)));
        when(browseQuery.browse(eq(CatalogArea.PUBLICATION), any())).thenAnswer(invocation ->
                result(CatalogArea.PUBLICATION, publications(publicationCount), invocation.getArgument(1)));
    }

    @Test
    void tableWithTenEntriesShowsAllWithoutBar() {
        perkCount = 10;

        Page page = browse("/perks", null);

        assertThat(page.html()).doesNotContain(BAR, "catalog-page-size")
                .contains("data-announce=\"Showing 10 of 10 accessible perks.\"");
        assertThat(count(ROW_LINK, page.html())).isEqualTo(10);
        assertThat(page.model().pagination()).isNull();
    }

    @Test
    void tableWithTwoHundredFiftyOneEntriesShowsTheFirstPageOfTheDefaultSize() {
        perkCount = 251;

        Page page = browse("/perks", null);

        assertThat(page.html()).contains(BAR, "Showing <strong>1&ndash;100</strong> of <strong>251</strong>",
                "data-announce=\"Showing 1 to 100 of 251 accessible perks.\"",
                "aria-current=\"page\"", "<label for=\"catalog-page-size\"", "Entries per page",
                "<option value=\"100\" selected>100</option>", "<option value=\"all\">All</option>",
                "<noscript>");
        assertThat(count(ROW_LINK, page.html())).isEqualTo(100);
        PaginationViewModel bar = page.model().pagination();
        assertThat(bar.page()).isEqualTo(1);
        assertThat(bar.totalPages()).isEqualTo(3);
        assertThat(bar.firstUrl()).isNull();
        assertThat(bar.previousUrl()).isNull();
        assertThat(bar.nextUrl()).isEqualTo("/perks?sort=name&dir=asc&page=2");
        assertThat(bar.lastUrl()).isEqualTo("/perks?sort=name&dir=asc&page=3");
        assertThat(bar.pageLinks()).extracting(PaginationViewModel.PageLink::number).containsExactly(1, 2, 3);
        assertThat(page.request().getSession(false)).as("reading creates no session").isNull();
    }

    @Test
    void explicitSizeIsStoredRepeatedInPageLinksAndSlicesThePage() {
        perkCount = 300;

        Page page = browse("/perks", null, "size", "50", "page", "2");

        assertThat(page.request().getSession(false).getAttribute(PageSize.SESSION_ATTRIBUTE)).isEqualTo("50");
        PaginationViewModel bar = page.model().pagination();
        assertThat(bar.from()).isEqualTo(51);
        assertThat(bar.to()).isEqualTo(100);
        assertThat(bar.firstUrl()).isEqualTo("/perks?sort=name&dir=asc&page=1&size=50");
        assertThat(bar.previousUrl()).isEqualTo("/perks?sort=name&dir=asc&page=1&size=50");
        assertThat(bar.nextUrl()).isEqualTo("/perks?sort=name&dir=asc&page=3&size=50");
        assertThat(page.html()).contains("<option value=\"50\" selected>50</option>",
                "href=\"/perks/perk-051\"").doesNotContain("href=\"/perks/perk-050\"");
    }

    @Test
    void sizeChoicePersistsAcrossCategoriesIncludingThePublicationTiles() {
        perkCount = 300;
        publicationCount = 600;
        MockHttpSession session = new MockHttpSession();

        browse("/perks", session, "size", "150");
        Page publications = browse("/publications", session);

        PaginationViewModel bar = publications.model().pagination();
        assertThat(bar.to()).isEqualTo(150);
        assertThat(bar.totalPages()).isEqualTo(4);
        assertThat(bar.nextUrl()).as("a stored size is not repeated").isEqualTo("/publications?sort=name&dir=asc&page=2");
        assertThat(publications.model().publicationCards()).hasSize(150);
        assertThat(count(PUBLICATION_TILE, publications.html())).isEqualTo(150);
        assertThat(publications.html()).contains(BAR, "<option value=\"150\" selected>150</option>",
                "data-announce=\"Showing 1 to 150 of 600 accessible publications.\"");
    }

    @ParameterizedTest
    @ValueSource(strings = {"17", "", "some"})
    void invalidSizeIsIgnoredAndCreatesNoSession(final String size) {
        perkCount = 300;

        Page page = browse("/perks", null, "size", size);

        assertThat(page.request().getSession(false)).isNull();
        assertThat(page.model().pagination().to()).isEqualTo(100);
    }

    @Test
    void invalidSizeKeepsTheStoredChoice() {
        perkCount = 600;
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(PageSize.SESSION_ATTRIBUTE, "150");

        Page page = browse("/perks", session, "size", "17");

        assertThat(session.getAttribute(PageSize.SESSION_ATTRIBUTE)).isEqualTo("150");
        assertThat(page.model().pagination().to()).isEqualTo(150);
    }

    @ParameterizedTest
    @ValueSource(strings = {"7", "everything"})
    void unknownStoredValueFallsBackToTheDefaultSize(final String stored) {
        perkCount = 300;
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(PageSize.SESSION_ATTRIBUTE, stored);

        assertThat(browse("/perks", session).model().pagination().to()).isEqualTo(100);
    }

    @Test
    void storedValueOfAnotherTypeIsIgnored() {
        perkCount = 300;
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(PageSize.SESSION_ATTRIBUTE, 50);

        assertThat(browse("/perks", session).model().pagination().to()).isEqualTo(100);
    }

    @Test
    void sizeAllShowsEveryEntryOnOnePageAndKeepsTheBar() {
        perkCount = 300;

        Page page = browse("/perks", null, "size", " ALL ");

        PaginationViewModel bar = page.model().pagination();
        assertThat(bar.from()).isEqualTo(1);
        assertThat(bar.to()).isEqualTo(300);
        assertThat(bar.totalPages()).isEqualTo(1);
        assertThat(bar.nextUrl()).isNull();
        assertThat(bar.lastUrl()).isNull();
        assertThat(page.html()).contains("id=\"catalog-pagination\"", "<option value=\"all\" selected>All</option>")
                .doesNotContain(BAR);
        assertThat(count(ROW_LINK, page.html())).isEqualTo(300);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-3", "abc", " "})
    void pageBelowOneOrNotANumberShowsTheFirstPage(final String pageParam) {
        perkCount = 300;

        assertThat(browse("/perks", null, "page", pageParam).model().pagination().page()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"4", "99999999999"})
    void pageBeyondTheLastPageShowsTheLastPage(final String pageParam) {
        perkCount = 251;

        Page page = browse("/perks", null, "page", pageParam);

        PaginationViewModel bar = page.model().pagination();
        assertThat(bar.page()).isEqualTo(3);
        assertThat(bar.from()).isEqualTo(201);
        assertThat(bar.to()).isEqualTo(251);
        assertThat(bar.nextUrl()).isNull();
        assertThat(bar.lastUrl()).isNull();
        assertThat(count(ROW_LINK, page.html())).isEqualTo(51);
    }

    @Test
    void middlePageShowsAWindowOfTwoPagesOnEachSide() {
        perkCount = 1100;

        Page page = browse("/perks", null, "page", "5");

        PaginationViewModel bar = page.model().pagination();
        assertThat(bar.pageLinks()).extracting(PaginationViewModel.PageLink::number).containsExactly(3, 4, 5, 6, 7);
        assertThat(bar.pageLinks()).filteredOn(PaginationViewModel.PageLink::current)
                .extracting(PaginationViewModel.PageLink::number).containsExactly(5);
        assertThat(bar.previousUrl()).endsWith("page=4");
        assertThat(bar.lastUrl()).endsWith("page=11");
        assertThat(page.html()).contains("aria-label=\"Page 5 of 11\">5</a>", "hx-get=\"/perks?sort=name&amp;dir=asc&amp;page=6\"");
    }

    @Test
    void sortFilterAndSizeFormKeepTheStateButReturnToTheFirstPage() {
        perkCount = 300;

        Page page = browse("/perks", null, "page", "2", "size", "50", "q", "Perk", "cosm", "aysle",
                "tag", "magic", "clearance", "alpha", "sort", "name", "dir", "desc");

        PaginationViewModel bar = page.model().pagination();
        assertThat(bar.stateParams()).extracting(PaginationViewModel.QueryParam::name)
                .contains("q", "cosm", "tag", "clearance", "sort", "dir")
                .doesNotContain("page", "size");
        assertThat(bar.nextUrl()).contains("q=Perk", "cosm=aysle", "tag=magic", "clearance=alpha", "dir=desc",
                "page=3", "size=50");
        assertThat(page.model().headers()).filteredOn(TableViewModel.ColumnHeaderViewModel::sortable)
                .allSatisfy(header -> assertThat(header.sortUrl()).doesNotContain("page=", "size="));
        int formStart = page.html().indexOf("id=\"catalog-filter-form\"");
        String filterForm = page.html().substring(formStart, page.html().indexOf("</form>", formStart));
        assertThat(filterForm).doesNotContain("name=\"page\"", "name=\"size\"");
        assertThat(page.html()).contains("<input type=\"hidden\" name=\"q\" value=\"Perk\">");
    }

    @Test
    void publicationFilterStaysInThePageLinksAndTheSizeForm() {
        publicationCount = 0;
        perkCount = 300;
        String publication = UUID.randomUUID().toString();

        Page page = browse("/perks", null, "publication", publication);

        assertThat(page.model().pagination().nextUrl()).contains("publication=" + publication);
        assertThat(page.model().pagination().stateParams())
                .contains(new PaginationViewModel.QueryParam("publication", publication));
    }

    @Test
    void htmxResultUpdateContainsTheBar() {
        perkCount = 300;
        MockHttpServletRequest request = request("/perks", null, "page", "2");
        request.addHeader("HX-Request", "true");
        request.addHeader("HX-Target", "catalog-results");

        Page page = browse(request);

        assertThat(page.view()).isEqualTo("codex/fragments/categoryResultsPartial");
        assertThat(page.html()).doesNotContain("<!DOCTYPE html>").contains(BAR, "aria-current=\"page\"",
                "aria-label=\"Page 2 of 3\">2</a>", "data-announce=\"Showing 101 to 200 of 300 accessible perks.\"");
    }

    @Test
    void tableWithElevenEntriesShowsTheSelectorOfTheSizeWithoutThePageNavigation() {
        perkCount = 11;

        Page page = browse("/perks", null);

        assertThat(page.html()).contains("<label for=\"catalog-page-size\"", "<option value=\"100\" selected>100</option>",
                "<option value=\"10\">10</option>", "<option value=\"150\">150</option>")
                .doesNotContain(BAR, "<option value=\"250\"", "<option value=\"500\"", "<option value=\"1000\"");
        assertThat(count(ROW_LINK, page.html())).isEqualTo(11);
        assertThat(page.model().pagination().totalPages()).isEqualTo(1);
    }

    @Test
    void sizeTenSplitsAListOfElevenIntoTwoPages() {
        perkCount = 11;

        Page page = browse("/perks", null, "size", "10");

        assertThat(page.html()).contains(BAR);
        assertThat(count(ROW_LINK, page.html())).isEqualTo(10);
        assertThat(page.model().pagination().totalPages()).isEqualTo(2);
        assertThat(page.model().pagination().nextUrl()).isEqualTo("/perks?sort=name&dir=asc&page=2&size=10");
    }

    @ParameterizedTest
    @ValueSource(strings = {"10", "25", "50", "75", "100", "150"})
    void everySelectableSizeSlicesThePage(final String size) {
        perkCount = 400;

        Page page = browse("/perks", null, "size", size);

        assertThat(page.model().pagination().to()).isEqualTo(Integer.parseInt(size));
        assertThat(count(ROW_LINK, page.html())).isEqualTo(Integer.parseInt(size));
    }

    @ParameterizedTest
    @ValueSource(strings = {"250", "500", "1000"})
    void theFormerSizesAreNoLongerSelectable(final String size) {
        perkCount = 400;

        Page page = browse("/perks", null, "size", size);

        assertThat(page.request().getSession(false)).isNull();
        assertThat(page.model().pagination().to()).isEqualTo(100);
    }

    @Test
    void sizeAllShowsEveryEntryOfALongListWithoutACut() {
        perkCount = 1200;

        Page page = browse("/perks", null, "size", "all");

        assertThat(page.model().pagination().to()).isEqualTo(1200);
        assertThat(count(ROW_LINK, page.html())).isEqualTo(1200);
    }

    @Test
    void pageRequestNormalisesItsValues() {
        CatalogPageRequest request = new CatalogPageRequest(-1, "13", true);

        assertThat(request.page()).isEqualTo(1);
        assertThat(request.size()).isEqualTo(CatalogPageRequest.DEFAULT_SIZE);
        assertThat(request.explicitSize()).isFalse();
        assertThat(CatalogPageRequest.isValidSize(null)).isFalse();
        assertThat(new CatalogPageRequest(2, "150", true).limit(900)).isEqualTo(150);
        assertThat(new CatalogPageRequest(2, CatalogPageRequest.ALL, true).limit(900)).isEqualTo(900);
    }

    private Page browse(final String path, final MockHttpSession session, final String... params) {
        return browse(request(path, session, params));
    }

    private Page browse(final MockHttpServletRequest request) {
        MultiValueMap<String, String> queryParams = new LinkedMultiValueMap<>();
        request.getParameterMap().forEach((name, values) -> queryParams.put(name, List.of(values)));
        ExtendedModelMap model = new ExtendedModelMap();
        String view = controller.browseCategory(queryParams, null, request, new MockHttpServletResponse(), model);
        TableViewModel table = (TableViewModel) model.getAttribute("model");
        StringOutput output = new StringOutput();
        TemplateEngine.createPrecompiled(ContentType.Html).render(view + ".jte", Map.of("model", table), output);
        return new Page(view, table, output.toString(), request);
    }

    private static MockHttpServletRequest request(final String path, final MockHttpSession session,
                                                  final String... params) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        for (int i = 0; i < params.length; i += 2) {
            request.addParameter(params[i], params[i + 1]);
        }
        if (session != null) {
            request.setSession(session);
        }
        return request;
    }

    private static CatalogBrowseResult result(final CatalogArea area, final List<ResolvedEntry> entries,
                                              final CatalogFilterCriteria criteria) {
        return new CatalogBrowseResult(area, CatalogCategoryRegistry.forArea(area), entries, entries.size(),
                List.of(), Map.of(), criteria, new PublicationSelection.None());
    }

    private static List<ResolvedEntry> perks(final int count) {
        List<ResolvedEntry> entries = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            String number = String.format("%03d", i);
            CatalogEntry perk = new Perk(UUID.randomUUID(), "Perk " + number, ClearanceLevel.ALPHA,
                    Set.of("core-rulebook"), false, Set.of(), "prowess", "", "", null);
            entries.add(new ResolvedEntry(perk, "perk-" + number));
        }
        return entries;
    }

    private static List<ResolvedEntry> publications(final int count) {
        List<ResolvedEntry> entries = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            String number = String.format("%03d", i);
            Publication pub = new Publication(UUID.randomUUID(), "pub-" + number, "Publication " + number, 0, null,
                    Set.of());
            entries.add(new ResolvedEntry(pub, "pub-" + number));
        }
        return entries;
    }

    private static TorgMarkupService markupService() {
        var conditionalProcessor = new ConditionalBlockProcessor();
        var entityProcessor = new EntityReferenceProcessor();
        var rawHtmlProcessor = new RawHtmlProcessor();
        var gameTokenProcessor = new GameTokenProcessor();
        var markdownProcessor = new MarkdownProcessor();
        return new TorgMarkupService(conditionalProcessor, entityProcessor, rawHtmlProcessor,
                new EntityBlockProcessor((area, slug) -> java.util.Optional.empty(), conditionalProcessor,
                        entityProcessor, rawHtmlProcessor, gameTokenProcessor, markdownProcessor),
                gameTokenProcessor, markdownProcessor);
    }

    private static int count(final Pattern pattern, final String html) {
        Matcher matcher = pattern.matcher(html);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }

    private record Page(String view, TableViewModel model, String html, MockHttpServletRequest request) {
    }
}
