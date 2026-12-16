/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.web.codex.mapper.CodexViewMapper;
import de.paladinsinn.torg.codex.web.codex.model.AttributeGroupViewModel;
import de.paladinsinn.torg.codex.web.codex.model.AttributeGroupViewModel.AttributeItem;
import de.paladinsinn.torg.codex.web.codex.model.HomeViewModel;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Publication overview as tiles like on the homepage: publisher logo (Ulisses Spiele / Infiniverse), the
 * DriveThruRPG "owned" marker, no visible codex id, and the clickable store link on the detail page. The publications
 * are synthetic base data of {@code codex-data-test} (ADR-047): a Ulisses publication with the store product of the
 * library fixtures, and a third-party publication.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class PublicationOverviewTilesTest {

    private static final RequestPostProcessor LIVING_LAND_OWNER = user("tiles-living-land-owner")
            .authorities(List.of(new SimpleGrantedAuthority("ROLE_sourcebook-living-land")));

    private static final String LIVING_LAND = "SYN Living Land Sourcebook";
    private static final String BONEYARD = "SYN Third Product";

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private CodexViewMapper viewMapper;

    @Autowired
    private TemplateEngine templateEngine;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    @Test
    void overviewRendersTilesWithPublisherLogosInsteadOfATable() throws Exception {
        String html = render(get("/publications"));

        assertThat(html).doesNotContain("<table").contains("publication-tile");
        assertThat(tile(html, LIVING_LAND))
                .contains("publication-tile-logo-ulisses")
                .contains("aria-label=\"Ulisses Spiele\"")
                .doesNotContain("publication-tile-logo-infiniverse")
                .contains("href=\"/publications/sourcebook-living-land\"")
                .contains("href=\"https://www.drivethrurpg.com/product/247246\"");
        assertThat(tile(html, BONEYARD))
                .contains("publication-tile-logo-infiniverse")
                .contains("aria-label=\"Infiniverse\"")
                .contains("SYN Third Party Press")
                .doesNotContain("publication-tile-logo-ulisses");
    }

    @Test
    void overviewDoesNotDisplayTheCodexId() throws Exception {
        String html = render(get("/publications"));

        assertThat(html).doesNotContain("Codex ID");
        assertThat(visibleText(html))
                .doesNotContain("sourcebook-living-land")
                .doesNotContain("syn-third-product");
    }

    @Test
    void ownedMarkerDiffersBetweenAnonymousAndTheDriveThruRpgOwner() throws Exception {
        String anonymous = render(get("/publications"));
        String owner = render(get("/publications").with(LIVING_LAND_OWNER));

        assertThat(anonymous).doesNotContain("publication-owned-marker");
        assertThat(tile(owner, LIVING_LAND)).contains("publication-owned-marker").contains("Owned");
        assertThat(tile(owner, BONEYARD)).doesNotContain("publication-owned-marker");
        assertThat(tile(anonymous, LIVING_LAND)).isNotEqualTo(tile(owner, LIVING_LAND));
    }

    @Test
    void htmxSearchUpdatesRenderTilesToo() throws Exception {
        String html = render(get("/publications").param("q", "Third Product").header("HX-Request", "true")
                .header("HX-Target", "catalog-results"));

        assertThat(html).doesNotContain("<html").contains("publication-tile").contains(BONEYARD)
                .doesNotContain(LIVING_LAND);
    }

    @Test
    void emptyOverviewOffersToResetTheFilters() throws Exception {
        String html = render(get("/publications").param("q", "no-such-publication-anywhere"));

        assertThat(html).contains("No matching entries found").doesNotContain("publication-tile\"");
    }

    @Test
    void detailPageLinksTheDriveThruRpgStore() throws Exception {
        String html = render(get("/publications/sourcebook-living-land"));

        assertThat(html).containsPattern(
                "<a href=\"https://www\\.drivethrurpg\\.com/product/247246\" target=\"_blank\" "
                        + "rel=\"noopener noreferrer\"[^>]*>\\s*<i [^>]*></i>https://www\\.drivethrurpg\\.com/product/247246");
    }

    @Test
    void attributesWithoutLinkStayPlainText() {
        StringOutput output = new StringOutput();
        templateEngine.render("codex/fragments/attributeGroupCard.jte", Map.of("group", new AttributeGroupViewModel(
                "Meta", List.of(new AttributeItem("Plain", "javascript:alert(1)", null)))), output);

        assertThat(output.toString()).contains("javascript:alert(1)").doesNotContain("<a ");
    }

    @Test
    void homepageTilesShareTheTileWithLogoAndOwnedMarker() {
        HomeViewModel.PublicationCard infiniverse = new HomeViewModel.PublicationCard(
                "infiniverse-x", "Infiniverse X", "/publications/infiniverse-x", "Somebody",
                null, null, null, true, true);
        HomeViewModel model = new HomeViewModel(
                viewMapper.toNavContext(CatalogArea.PUBLICATION, null), List.of(), List.of(), List.of(infiniverse), 0);

        StringOutput output = new StringOutput();
        templateEngine.render("codex/pages/home.jte", model, output);

        assertThat(tile(output.toString(), "Infiniverse X"))
                .contains("publication-tile-logo-infiniverse")
                .contains("publication-owned-marker");
    }

    private String render(final org.springframework.test.web.servlet.RequestBuilder request) throws Exception {
        return mockMvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private static String tile(final String html, final String title) {
        int titleIdx = html.indexOf(">" + title + "<");
        assertThat(titleIdx).as("tile of %s", title).isGreaterThanOrEqualTo(0);
        int start = html.lastIndexOf("<div class=\"card h-100", titleIdx);
        int next = html.indexOf("<div class=\"card h-100", titleIdx);
        return next > start ? html.substring(start, next) : html.substring(start);
    }

    /** The text content of the page without tags and attribute values. */
    private static String visibleText(final String html) {
        return html.replaceAll("(?s)<script.*?</script>", "").replaceAll("(?s)<[^>]*>", " ");
    }
}
