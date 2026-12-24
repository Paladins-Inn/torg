/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.content.article.ArticleImage;
import de.paladinsinn.torg.core.content.article.ArticleImageReference;
import de.paladinsinn.torg.core.content.article.ArticleRenderContext;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The faction image references of the articles (ADR-042, ADR-054): {@code faction:symbol} names the image of the
 * selected faction, {@code faction:<slug>:symbol} and {@code faction:<slug>:logo} the image of a named faction. All
 * names and ids are synthetic.
 */
class FactionArticleImagesTest {
    private static final UUID SYMBOL_A = UUID.fromString("00000000-0000-4000-8000-00000000c001");
    private static final UUID LOGO_A = UUID.fromString("00000000-0000-4000-8000-00000000c002");
    private static final UUID SYMBOL_B = UUID.fromString("00000000-0000-4000-8000-00000000c003");

    private final FactionQuery factions = mock(FactionQuery.class);
    private final FactionArticleImages resolver = new FactionArticleImages(factions);
    private final ArticleRenderer renderer = new ArticleRenderer(List.of(resolver));

    @BeforeEach
    void setUp() {
        when(factions.findBySlug(anyString())).thenReturn(Optional.empty());
        when(factions.findBySlug("syn-alpha")).thenReturn(Optional.of(Faction.builder().slug("syn-alpha")
                .symbol(new FactionImage(SYMBOL_A, null, "SYN alpha symbol"))
                .logo(new FactionImage(LOGO_A, null, null)).build()));
        when(factions.findBySlug("syn-beta")).thenReturn(Optional.of(Faction.builder().slug("syn-beta")
                .symbol(new FactionImage(SYMBOL_B, "https://example.org/b.png", null)).build()));
        when(factions.findBySlug("syn-plain")).thenReturn(Optional.of(Faction.builder().slug("syn-plain").build()));
    }

    private static ArticleRenderContext selected(final String faction) {
        return new ArticleRenderContext("/ctx", Map.of(FactionArticleImages.FACTION, faction));
    }

    @Test
    void theSymbolOfTheSelectedFactionFollowsTheSelection() {
        assertThat(renderer.render("![Symbol](faction:symbol)", selected("syn-alpha")))
                .contains("<img src=\"/ctx/images/" + SYMBOL_A + "\" alt=\"Symbol\" />");
        assertThat(renderer.render("![Symbol](faction:symbol)", selected("syn-beta")))
                .contains("/ctx/images/" + SYMBOL_B).doesNotContain(SYMBOL_A.toString(), "example.org");
        assertThat(renderer.render("![](faction:logo)", selected("syn-alpha"))).contains("/ctx/images/" + LOGO_A);
    }

    @Test
    void aNamedFactionIsTheSameOnEveryPage() {
        assertThat(renderer.render("![x](faction:syn-beta:symbol)", selected("syn-alpha")))
                .contains("/ctx/images/" + SYMBOL_B);
        assertThat(renderer.render("![x](faction:syn-alpha:logo)", ArticleRenderContext.EMPTY))
                .contains("src=\"/images/" + LOGO_A + "\"");
    }

    @Test
    void theStoredAlternativeTextDescribesAnImageWithoutOne() {
        assertThat(renderer.render("![](faction:symbol)", selected("syn-alpha"))).contains("alt=\"SYN alpha symbol\"");
    }

    @Test
    void anUnresolvableReferenceKeepsOnlyTheAlternativeText() {
        for (String markdown : List.of("![SYN text](faction:symbol)", "![SYN text](faction:syn-plain:symbol)",
                "![SYN text](faction:syn-unknown:symbol)", "![SYN text](faction:syn-alpha:favicon)",
                "![SYN text](faction:syn-alpha:banner)", "![SYN text](faction:Not_A_Slug:symbol)",
                "![SYN text](faction:)")) {
            assertThat(renderer.render(markdown, selected("syn-plain"))).as(markdown)
                    .doesNotContain("<img").contains("SYN text");
        }
        assertThat(renderer.render("![SYN text](faction:symbol)", ArticleRenderContext.EMPTY))
                .doesNotContain("<img");
    }

    @Test
    void supportsOnlyItsSchemeAndAnswersAnImageOfTheImageFunction() {
        assertThat(resolver.supports("faction")).isTrue();
        assertThat(resolver.supports("image")).isFalse();
        assertThat(resolver.resolve(new ArticleImageReference("faction", "syn-alpha:symbol"),
                ArticleRenderContext.EMPTY)).contains(new ArticleImage(SYMBOL_A, "SYN alpha symbol"));
    }

    @Test
    void theContextOfARequestCarriesTheContextPathAndTheFaction() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContextPath("/dcis");

        assertThat(FactionArticleImages.context(request, "syn-alpha"))
                .isEqualTo(new ArticleRenderContext("/dcis", Map.of("faction", "syn-alpha")));
        assertThat(FactionArticleImages.context(request, null).attributes()).isEmpty();
    }
}
