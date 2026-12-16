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
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.LinkedEntryRef;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogCategoryRegistry;
import de.paladinsinn.torg.codex.domain.catalog.GroupingDimension;
import de.paladinsinn.torg.codex.domain.markup.Censor;
import de.paladinsinn.torg.codex.domain.markup.ConditionalBlockProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityBlockProcessor;
import de.paladinsinn.torg.codex.domain.markup.EntityReferenceProcessor;
import de.paladinsinn.torg.codex.domain.markup.GameTokenProcessor;
import de.paladinsinn.torg.codex.domain.markup.MarkdownProcessor;
import de.paladinsinn.torg.codex.domain.markup.RawHtmlProcessor;
import de.paladinsinn.torg.codex.domain.markup.TorgMarkupService;
import de.paladinsinn.torg.codex.domain.model.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.model.Perk;
import de.paladinsinn.torg.codex.domain.model.PerkGroup;
import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import de.paladinsinn.torg.codex.web.codex.model.DetailViewModel;
import de.paladinsinn.torg.codex.web.codex.model.PaginationViewModel;
import de.paladinsinn.torg.codex.web.codex.model.TableViewModel;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * List detail pages with the member table (spec "List View Design", package 2; ADR-021, ADR-040): the detail page of
 * a list area renders the category table of its members below the description, keeps the table state on the detail
 * URL, and answers htmx table updates with the results fragment. Synthetic entries provide the lists, so no
 * proprietary data is needed.
 */
class ListDetailMemberTableTest {

    private static final String GROUP_SLUG = "group-alpha";
    private static final String GROUP_PATH = "/groups/" + GROUP_SLUG;
    private static final UUID GROUP_ID = UUID.fromString("0f000000-0000-4000-8000-000000000001");
    private static final String BAR = "<nav aria-label=\"Pagination\">";
    private static final Pattern MEMBER_LINK = Pattern.compile("<a href=\"/perks/perk-\\d+\"");
    private static final String FIXED_PARAM = GroupingDimension.PERK_GROUP.getQueryParam();

    private CatalogBrowseQuery browseQuery;
    private CodexEntryDetailController controller;
    private int memberCount;

    @BeforeEach
    void setUp() {
        browseQuery = mock(CatalogBrowseQuery.class);
        CurrentUserCensorFactory censorFactory = mock(CurrentUserCensorFactory.class);
        when(censorFactory.create()).thenReturn(Censor.of(markupService(), Set.of("core-rulebook")));
        controller = new CodexEntryDetailController(browseQuery, new CodexViewMapper(censorFactory));
        when(browseQuery.findDetail(eq(CatalogArea.PERK_GROUP), anyString())).thenReturn(groupDetail());
        when(browseQuery.browseMembers(eq(CatalogArea.PERK_GROUP), eq(GROUP_ID.toString()), any()))
                .thenAnswer(invocation -> Optional.of(members(memberCount, invocation.getArgument(2))));
        memberCount = 3;
    }

    @Test
    void listDetailShowsTheDescriptionAndBelowItTheMemberTableInsteadOfTheLinkList() {
        Page page = view(request(GROUP_PATH));

        assertThat(page.view()).isEqualTo("codex/pages/detail");
        String html = page.html();
        int description = html.indexOf("DESCRIPTION-OF-THE-GROUP");
        int heading = html.indexOf("id=\"member-table-heading\"");
        int status = html.indexOf("id=\"catalog-status\"");
        int filter = html.indexOf("id=\"catalog-filter-form\"");
        int results = html.indexOf("id=\"catalog-results\"");
        assertThat(description).isPositive().isLessThan(heading);
        assertThat(heading).isLessThan(status);
        assertThat(status).isLessThan(filter);
        assertThat(filter).isLessThan(results);
        assertThat(html).contains("aria-hidden=\"true\"></i>Perks", "role=\"status\"",
                "action=\"" + GROUP_PATH + "\"", "hx-get=\"" + GROUP_PATH + "\"",
                "data-announce=\"Showing 3 of 3 accessible perks.\"")
                .contains("Parent Tag", "href=\"/tags/magic\"")
                .doesNotContain("card-header fw-semibold\">Perks</div>", "Clear active filters");
        assertThat(count(MEMBER_LINK, html)).isEqualTo(3);
        assertThat(((DetailViewModel) page.model()).embeddedGroups()).containsOnlyKeys("Parent Tag");
    }

    @Test
    void sortLinksFilterFormAndResetStayOnTheDetailPathWithoutTheFixedList() {
        Page page = view(request(GROUP_PATH, "sort", "name", "dir", "desc", FIXED_PARAM, "another-group"));

        TableViewModel table = ((DetailViewModel) page.model()).members();
        assertThat(table.basePath()).isEqualTo(GROUP_PATH);
        assertThat(table.filterPanel().actionPath()).isEqualTo(GROUP_PATH);
        assertThat(table.headers()).filteredOn(TableViewModel.ColumnHeaderViewModel::sortable)
                .allSatisfy(header -> assertThat(header.sortUrl()).startsWith(GROUP_PATH + "?")
                        .doesNotContain(FIXED_PARAM + "="));
        assertThat(table.filterPanel().hasActiveFilters()).isFalse();
        assertThat(table.filterPanel().activeFacetCount()).isZero();
        assertThat(page.html()).doesNotContain("name=\"" + FIXED_PARAM + "\"", "?" + FIXED_PARAM + "=",
                "&amp;" + FIXED_PARAM + "=");

        ArgumentCaptor<CatalogFilterCriteria> criteria = ArgumentCaptor.forClass(CatalogFilterCriteria.class);
        verify(browseQuery).browseMembers(eq(CatalogArea.PERK_GROUP), eq(GROUP_ID.toString()), criteria.capture());
        assertThat(criteria.getValue().sortKey()).isEqualTo("name");
        assertThat(criteria.getValue().direction()).isEqualTo(CatalogFilterCriteria.SortDirection.DESC);
    }

    @Test
    void searchMarksTheMemberTableAsFilteredAndResetLeadsBackToTheDetailPath() {
        Page page = view(request(GROUP_PATH, "q", "Perk"));

        assertThat(page.html()).contains("Clear active filters", "href=\"" + GROUP_PATH + "\"");
    }

    @Test
    void longMemberTablesArePaginatedOnTheDetailPath() {
        memberCount = 300;

        Page page = view(request(GROUP_PATH, "page", "2"));

        PaginationViewModel bar = ((DetailViewModel) page.model()).members().pagination();
        assertThat(bar.page()).isEqualTo(2);
        assertThat(bar.actionPath()).isEqualTo(GROUP_PATH);
        assertThat(bar.nextUrl()).isEqualTo(GROUP_PATH + "?sort=name&dir=asc&page=3");
        assertThat(bar.previousUrl()).isEqualTo(GROUP_PATH + "?sort=name&dir=asc&page=1");
        assertThat(page.html()).contains(BAR, "data-announce=\"Showing 101 to 200 of 300 accessible perks.\"");
        assertThat(count(MEMBER_LINK, page.html())).isEqualTo(100);
    }

    @Test
    void htmxTableUpdateAnswersTheResultsFragmentAndCountsOneListView() {
        memberCount = 300;
        MockHttpServletRequest request = request(GROUP_PATH, "page", "2");
        request.addHeader("HX-Request", "true");
        request.addHeader("HX-Target", "catalog-results");

        Page page = view(request);

        assertThat(page.view()).isEqualTo("codex/fragments/categoryResultsPartial");
        assertThat(page.model()).isInstanceOf(TableViewModel.class);
        assertThat(page.html()).doesNotContain("<!DOCTYPE html>", "DESCRIPTION-OF-THE-GROUP")
                .contains(BAR, "aria-label=\"Page 2 of 3\">2</a>");
        assertThat(page.response().getHeader(HttpHeaders.VARY)).isEqualTo("HX-Request");
        assertThat(page.response().getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-store");
        verify(browseQuery, times(1)).findDetail(CatalogArea.PERK_GROUP, GROUP_SLUG);
    }

    @Test
    void htmxRequestForAnotherTargetGetsTheFullPage() {
        MockHttpServletRequest request = request(GROUP_PATH);
        request.addHeader("HX-Request", "true");
        request.addHeader("HX-Target", "main");

        assertThat(view(request).view()).isEqualTo("codex/pages/detail");
    }

    @Test
    void unknownListOfTheMemberQueryKeepsTheDetailPageWithoutTable() {
        when(browseQuery.browseMembers(eq(CatalogArea.PERK_GROUP), anyString(), any())).thenReturn(Optional.empty());

        Page page = view(request(GROUP_PATH));

        assertThat(page.view()).isEqualTo("codex/pages/detail");
        assertThat(((DetailViewModel) page.model()).members()).isNull();
        assertThat(page.html()).doesNotContain("member-table-heading", "id=\"catalog-results\"")
                .contains("card-header fw-semibold\">Perks</div>");
    }

    @Test
    void entryOfAnAreaWithoutMembersGetsNoTableAndNoVaryHeader() {
        Perk perk = new Perk(UUID.randomUUID(), "Perk 001", ClearanceLevel.ALPHA, Set.of("core-rulebook"), false,
                Set.of(), "prowess", "", "", null);
        when(browseQuery.findDetail(CatalogArea.PERK, "perk-001")).thenReturn(
                new CatalogDetailResult.GrantedProductEntry(CatalogArea.PERK, CatalogCategoryRegistry.forArea(
                        CatalogArea.PERK), perk, "perk-001", Map.of(), Map.of(), List.of()));

        Page page = view(request("/perks/perk-001"));

        assertThat(page.view()).isEqualTo("codex/pages/detail");
        assertThat(((DetailViewModel) page.model()).members()).isNull();
        assertThat(page.response().getHeader(HttpHeaders.VARY)).isNull();
        verify(browseQuery, never()).browseMembers(any(), anyString(), any());
    }

    @Test
    void notFoundStaysAFullPageForAnHtmxTableUpdate() {
        when(browseQuery.findDetail(CatalogArea.PERK_GROUP, "missing"))
                .thenReturn(new CatalogDetailResult.Absent(CatalogArea.PERK_GROUP));
        MockHttpServletRequest request = request("/groups/missing");
        request.addHeader("HX-Request", "true");
        request.addHeader("HX-Target", "catalog-results");

        ExtendedModelMap model = new ExtendedModelMap();
        MockHttpServletResponse response = new MockHttpServletResponse();
        String view = controller.viewEntryDetail("missing", params(request), null, request, response, model);

        assertThat(view).isEqualTo(CatalogPages.NOT_FOUND_VIEW);
        assertThat(response.getStatus()).isEqualTo(404);
        verify(browseQuery, never()).browseMembers(any(), anyString(), any());
    }

    @Test
    void aliasPathRedirectsWithItsTableStateAndWithoutAnEmptyQuery() {
        MockHttpServletRequest withState = request("/perk-groups/" + GROUP_SLUG, "sort", "name", "dir", "desc");
        MockHttpServletRequest withoutState = request("/perk-groups/" + GROUP_SLUG);

        assertThat(controller.viewEntryDetail(GROUP_SLUG, params(withState), null, withState,
                new MockHttpServletResponse(), new ExtendedModelMap()))
                .isEqualTo("redirect:" + GROUP_PATH + "?sort=name&dir=desc");
        assertThat(controller.viewEntryDetail(GROUP_SLUG, params(withoutState), null, withoutState,
                new MockHttpServletResponse(), new ExtendedModelMap()))
                .isEqualTo("redirect:" + GROUP_PATH);
        verify(browseQuery, never()).findDetail(any(), anyString());
    }

    @Test
    void internalOverloadRedirectsAnAliasPath() {
        assertThat(controller.viewEntryDetail("perk-groups", GROUP_SLUG, null, new MockHttpServletResponse(),
                new ExtendedModelMap())).isEqualTo("redirect:" + GROUP_PATH);
        verify(browseQuery, never()).findDetail(any(), anyString());
    }

    @Test
    void internalOverloadRendersTheMemberTableWithTheDefaultPage() {
        memberCount = 300;
        ExtendedModelMap model = new ExtendedModelMap();

        String view = controller.viewEntryDetail("groups", GROUP_SLUG, null, new MockHttpServletResponse(), model);

        assertThat(view).isEqualTo("codex/pages/detail");
        PaginationViewModel bar = ((DetailViewModel) model.getAttribute("model")).members().pagination();
        assertThat(bar.page()).isEqualTo(1);
        assertThat(bar.to()).isEqualTo(100);
    }

    private Page view(final MockHttpServletRequest request) {
        ExtendedModelMap model = new ExtendedModelMap();
        MockHttpServletResponse response = new MockHttpServletResponse();
        String identifier = request.getRequestURI().substring(request.getRequestURI().lastIndexOf('/') + 1);
        String view = controller.viewEntryDetail(identifier, params(request), null, request, response, model);
        Object viewModel = model.getAttribute("model");
        StringOutput output = new StringOutput();
        TemplateEngine.createPrecompiled(ContentType.Html).render(view + ".jte", Map.of("model", viewModel), output);
        return new Page(view, viewModel, output.toString(), response);
    }

    private static MultiValueMap<String, String> params(final MockHttpServletRequest request) {
        MultiValueMap<String, String> queryParams = new LinkedMultiValueMap<>();
        request.getParameterMap().forEach((name, values) -> queryParams.put(name, List.of(values)));
        return queryParams;
    }

    private static MockHttpServletRequest request(final String path, final String... params) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        for (int i = 0; i < params.length; i += 2) {
            request.addParameter(params[i], params[i + 1]);
        }
        return request;
    }

    private static CatalogDetailResult groupDetail() {
        PerkGroup group = new PerkGroup(GROUP_ID, "Group Alpha", ClearanceLevel.ALPHA, Set.of("core-rulebook"),
                "DESCRIPTION-OF-THE-GROUP", "", GROUP_SLUG);
        Map<String, List<LinkedEntryRef>> embedded = Map.of(
                "Perks", List.of(new LinkedEntryRef(UUID.randomUUID(), "Perk 001", "perk-001", CatalogArea.PERK)),
                "Parent Tag", List.of(new LinkedEntryRef(UUID.randomUUID(), "Magic", "magic", CatalogArea.TAG)));
        return new CatalogDetailResult.GrantedProductEntry(CatalogArea.PERK_GROUP,
                CatalogCategoryRegistry.forArea(CatalogArea.PERK_GROUP), group, GROUP_SLUG, Map.of(), embedded,
                List.of());
    }

    private static CatalogBrowseResult members(final int count, final CatalogFilterCriteria criteria) {
        List<ResolvedEntry> entries = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            String number = String.format("%03d", i);
            Perk perk = new Perk(UUID.randomUUID(), "Perk " + number, ClearanceLevel.ALPHA, Set.of("core-rulebook"),
                    false, Set.of(), GROUP_SLUG, "", "", null);
            entries.add(new ResolvedEntry(perk, "perk-" + number));
        }
        // The port removes the fixed list from the applied criteria; the test double does the same.
        CatalogFilterCriteria applied = new CatalogFilterCriteria(criteria.query(), criteria.cosms(), Map.of(),
                criteria.sortKey(), criteria.direction(), criteria.publication(), criteria.tags());
        return new CatalogBrowseResult(CatalogArea.PERK, CatalogCategoryRegistry.forArea(CatalogArea.PERK), entries,
                entries.size(), List.of(), Map.of(), applied, new PublicationSelection.None());
    }

    private static int count(final Pattern pattern, final String html) {
        Matcher matcher = pattern.matcher(html);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }

    private static TorgMarkupService markupService() {
        var conditionalProcessor = new ConditionalBlockProcessor();
        var entityProcessor = new EntityReferenceProcessor();
        var rawHtmlProcessor = new RawHtmlProcessor();
        var gameTokenProcessor = new GameTokenProcessor();
        var markdownProcessor = new MarkdownProcessor();
        return new TorgMarkupService(conditionalProcessor, entityProcessor, rawHtmlProcessor,
                new EntityBlockProcessor((area, slug) -> Optional.empty(), conditionalProcessor,
                        entityProcessor, rawHtmlProcessor, gameTokenProcessor, markdownProcessor),
                gameTokenProcessor, markdownProcessor);
    }

    private record Page(String view, Object model, String html, MockHttpServletResponse response) {
    }
}
