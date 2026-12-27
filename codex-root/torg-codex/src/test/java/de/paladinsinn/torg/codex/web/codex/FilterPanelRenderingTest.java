/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.api.security.CurrentUserCensorFactory;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.FacetOption;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.PublicationSelection;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogCategoryRegistry;
import de.paladinsinn.torg.codex.domain.catalog.GroupingDimension;
import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import de.paladinsinn.torg.codex.web.codex.model.FilterPanelViewModel;
import de.paladinsinn.torg.codex.web.codex.model.TableViewModel;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Renders the collapsible catalog filter panel through the real mapper and the JTE templates: the native
 * {@code <details>} disclosure, its count badge, the facet order, and the out-of-band badge of htmx responses.
 */
class FilterPanelRenderingTest {

    private static final String COUNT_ID = "id=\"catalog-filter-count\"";

    @Test
    void panelWithoutActiveFacetsIsClosedAndHidesTheBadge() {
        String html = renderPanel(table(List.of(), List.of(), List.of(), ""));

        assertThat(html).contains("id=\"catalog-filter-form\"", "id=\"filter-q\"", "id=\"catalog-loading\"",
                "<noscript>", "Reset", "<details id=\"catalog-filter-facets\"", "Filters", COUNT_ID);
        assertThat(detailsTag(html)).doesNotContain(" open");
        assertThat(badge(html)).contains(" hidden", ">0<").doesNotContain("hx-swap-oob");
    }

    @Test
    void searchTextDoesNotOpenThePanelOrCount() {
        String html = renderPanel(table(List.of(), List.of(), List.of(), "realm"));

        assertThat(html).contains("value=\"realm\"");
        assertThat(detailsTag(html)).doesNotContain(" open");
        assertThat(badge(html)).contains(" hidden", ">0<");
    }

    @Test
    void searchResetAndLoadingIndicatorStayOutsideTheDisclosure() {
        String html = renderPanel(table(List.of(), List.of(), List.of(), ""));

        int details = html.indexOf("<details");
        assertThat(html.indexOf("id=\"filter-q\"")).isBetween(0, details);
        assertThat(html.indexOf("id=\"catalog-loading\"")).isBetween(0, details);
        assertThat(html.indexOf("<noscript>")).isBetween(0, details);
        assertThat(html.indexOf("bi-arrow-counterclockwise")).isBetween(0, details);
    }

    @Test
    void selectedCosmOpensThePanelAndCountsOne() {
        String html = renderPanel(table(List.of("aysle"), List.of(), List.of(), ""));

        assertThat(detailsTag(html)).contains(" open");
        assertThat(badge(html)).doesNotContain(" hidden").contains(">1<")
                .endsWith("<span class=\"visually-hidden\"> active filter");
    }

    @Test
    void selectedClearanceOpensThePanel() {
        String html = renderPanel(table(List.of(), List.of("alpha"), List.of(), ""));

        assertThat(detailsTag(html)).contains(" open");
        assertThat(badge(html)).contains(">1<");
    }

    @Test
    void countAddsEverySelectedCosmFacetAndTagValue() {
        String html = renderPanel(table(List.of("aysle", "orrorsh"), List.of("alpha", "beta"), List.of("magic"),
                "ignored search"));

        assertThat(badge(html)).contains(">5<").endsWith("<span class=\"visually-hidden\"> active filters");
    }

    @Test
    void clearanceComesFirstThenCosmThenOtherFacets() {
        String html = renderPanel(table(List.of(), List.of(), List.of(), ""));

        int clearance = html.indexOf("data-facet=\"clearance\"");
        int cosm = html.indexOf("data-facet=\"cosm\"");
        int race = html.indexOf("data-facet=\"race\"");
        int tag = html.indexOf("data-facet=\"tag\"");
        int perkGroup = html.indexOf("data-facet=\"perk-group\"");
        assertThat(clearance).isGreaterThan(html.indexOf("<summary"));
        assertThat(cosm).isGreaterThan(clearance);
        assertThat(race).isGreaterThan(cosm);
        assertThat(tag).isGreaterThan(race);
        assertThat(perkGroup).isGreaterThan(tag).isLessThan(html.indexOf("</details>"));
    }

    @Test
    void smallFacetsUseHalfTheWidthAndLargeFacetsUseSelects() {
        String html = renderPanel(table(List.of(), List.of(), List.of(), ""));

        assertThat(html).contains(
                "<fieldset class=\"col-12 col-md-6\" data-facet=\"clearance\">",
                "<fieldset class=\"col-12 col-md-6\" data-facet=\"cosm\">",
                "<fieldset class=\"col-12 col-md-6\" data-facet=\"race\">",
                "<fieldset class=\"col-12 col-md-6\" data-facet=\"tag\">",
                "<div class=\"col-12 col-sm-6 col-md-3\" data-facet=\"perk-group\">",
                "<select id=\"facet-perk-group\"")
                .doesNotContain("bg-white", "table-light", "text-bg-light");
    }

    @Test
    void manyTagsRenderAsSelectInsideTheDisclosure() {
        List<FacetOption> tags = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            tags.add(new FacetOption("tag-" + i, "Tag " + i, i == 3));
        }
        FilterPanelViewModel panel = new FilterPanelViewModel("/perks", "", List.of(), List.of(), "name", "asc",
                true, null, null, tags);

        String html = render("codex/fragments/filterPanel.jte", Map.of("filter", panel));

        assertThat(html.indexOf("<select id=\"facet-tag\"")).isGreaterThan(html.indexOf("<summary"));
        assertThat(detailsTag(html)).contains(" open");
        assertThat(badge(html)).contains(">1<");
    }

    @Test
    void panelWithoutFacetsRendersNoDisclosure() {
        String html = renderPanel(emptyTable());

        assertThat(html).contains("id=\"catalog-filter-form\"", "id=\"filter-q\"")
                .doesNotContain("<details", COUNT_ID);
    }

    @Test
    void fullPageRendersTheBadgeOnceAndWithoutOutOfBandSwap() {
        String html = render("codex/pages/category.jte", Map.of("model", table(List.of("aysle"), List.of(),
                List.of(), "")));

        assertThat(occurrences(html, COUNT_ID)).isEqualTo(1);
        assertThat(html).doesNotContain("hx-swap-oob");
    }

    @Test
    void htmxPartialAddsTheBadgeAsOutOfBandSwap() {
        String html = render("codex/fragments/categoryResultsPartial.jte", Map.of("model",
                table(List.of("aysle"), List.of("alpha"), List.of(), "")));

        assertThat(html).contains("data-announce=", "hx-swap-oob=\"true\"").doesNotContain("<form");
        assertThat(occurrences(html, COUNT_ID)).isEqualTo(1);
        assertThat(badge(html)).contains(">2<").doesNotContain(" hidden");
    }

    @Test
    void htmxPartialWithoutFacetsHasNoBadge() {
        String html = render("codex/fragments/categoryResultsPartial.jte", Map.of("model", emptyTable()));

        assertThat(html).contains("data-announce=").doesNotContain(COUNT_ID, "hx-swap-oob");
    }

    private static TableViewModel table(final List<String> cosms, final List<String> clearances,
                                        final List<String> tags, final String query) {
        List<FacetOption> cosmOptions = List.of(
                new FacetOption("aysle", "Aysle", cosms.contains("aysle")),
                new FacetOption("orrorsh", "Orrorsh", cosms.contains("orrorsh")));
        Map<GroupingDimension, List<FacetOption>> facets = new EnumMap<>(GroupingDimension.class);
        facets.put(GroupingDimension.CLEARANCE, List.of(
                new FacetOption("alpha", "α (Alpha)", clearances.contains("alpha")),
                new FacetOption("beta", "β (Beta)", clearances.contains("beta"))));
        facets.put(GroupingDimension.RACE, List.of(new FacetOption("human", "Human", false)));
        List<FacetOption> groups = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            groups.add(new FacetOption("group-" + i, "Group " + i, false));
        }
        facets.put(GroupingDimension.PERK_GROUP, groups);
        List<FacetOption> tagOptions = List.of(new FacetOption("magic", "Magic", tags.contains("magic")));
        CatalogFilterCriteria criteria = new CatalogFilterCriteria(query, java.util.Set.copyOf(cosms), Map.of(),
                "name", CatalogFilterCriteria.SortDirection.ASC);
        return mapper().toTableViewModel(new CatalogBrowseResult(CatalogArea.PERK,
                CatalogCategoryRegistry.forArea(CatalogArea.PERK), List.of(), 0, cosmOptions, facets, criteria,
                new PublicationSelection.None(), tagOptions), null);
    }

    private static TableViewModel emptyTable() {
        return mapper().toTableViewModel(new CatalogBrowseResult(CatalogArea.PERK,
                CatalogCategoryRegistry.forArea(CatalogArea.PERK), List.of(), 0, List.of(), Map.of(),
                CatalogFilterCriteria.empty()), null);
    }

    private static CodexViewMapper mapper() {
        return new CodexViewMapper(mock(CurrentUserCensorFactory.class));
    }

    private static String renderPanel(final TableViewModel model) {
        return render("codex/fragments/filterPanel.jte", Map.of("filter", model.filterPanel()));
    }

    private static String render(final String template, final Map<String, Object> params) {
        StringOutput output = new StringOutput();
        TemplateEngine.createPrecompiled(ContentType.Html).render(template, params, output);
        return output.toString();
    }

    private static String detailsTag(final String html) {
        int start = html.indexOf("<details");
        return html.substring(start, html.indexOf('>', start) + 1);
    }

    private static String badge(final String html) {
        int start = html.indexOf("<span " + COUNT_ID);
        assertThat(start).as("count badge").isGreaterThanOrEqualTo(0);
        return html.substring(start, html.indexOf("</span></span>", start));
    }

    private static int occurrences(final String html, final String needle) {
        int count = 0;
        for (int i = html.indexOf(needle); i >= 0; i = html.indexOf(needle, i + 1)) {
            count++;
        }
        return count;
    }
}
