/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.article;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The image references of an article (ADR-054): a Markdown image with a URL scheme is resolved by the
 * {@link ArticleImageResolver}s to an image of the shared image function; everything else renders as its alternative
 * text, never as a broken or external image.
 */
class ArticleRendererImageReferencesTest {
    private static final UUID SYMBOL = UUID.fromString("5e000000-0000-4000-8000-0000000000a1");
    private static final UUID OTHER = UUID.fromString("5e000000-0000-4000-8000-0000000000a2");

    /** A synthetic resolver: {@code test:current} answers the image named by the attribute "image" of the context. */
    private static final ArticleImageResolver TEST = new ArticleImageResolver() {
        @Override
        public boolean supports(final String scheme) {
            return "test".equals(scheme);
        }

        @Override
        public Optional<ArticleImage> resolve(final ArticleImageReference reference,
                                              final ArticleRenderContext context) {
            return switch (reference.path()) {
                case "current" -> context.attribute("image").map(id -> new ArticleImage(UUID.fromString(id), null));
                case "described" -> Optional.of(new ArticleImage(OTHER, "SYN stored description"));
                case "blank" -> Optional.of(new ArticleImage(OTHER, " "));
                default -> Optional.empty();
            };
        }
    };

    /** A resolver for the same scheme that is asked second. */
    private static final ArticleImageResolver SECOND = new ArticleImageResolver() {
        @Override
        public boolean supports(final String scheme) {
            return "test".equals(scheme);
        }

        @Override
        public Optional<ArticleImage> resolve(final ArticleImageReference reference,
                                              final ArticleRenderContext context) {
            return Optional.of(new ArticleImage(SYMBOL, null));
        }
    };

    private final ArticleRenderer renderer = new ArticleRenderer(List.of(TEST));

    @Test
    void aResolvedReferenceBecomesTheLocalImageUrlBelowTheContextPath() {
        String html = renderer.render("![SYN symbol](test:current)\n",
                new ArticleRenderContext("/dcis", Map.of("image", SYMBOL.toString())));

        assertThat(html).contains("<img src=\"/dcis/images/" + SYMBOL + "\" alt=\"SYN symbol\" />");
    }

    @Test
    void theResultDependsOnTheContext() {
        String first = renderer.render("![x](test:current)", new ArticleRenderContext("", Map.of("image",
                SYMBOL.toString())));
        String second = renderer.render("![x](test:current)", new ArticleRenderContext("", Map.of("image",
                OTHER.toString())));

        assertThat(first).contains("/images/" + SYMBOL).doesNotContain(OTHER.toString());
        assertThat(second).contains("/images/" + OTHER).doesNotContain(SYMBOL.toString());
    }

    @Test
    void anUnresolvedReferenceKeepsOnlyTheAlternativeText() {
        String html = renderer.render("Before ![SYN *missing* image](test:unknown) after\n", ArticleRenderContext.EMPTY);

        assertThat(html).isEqualTo("<p>Before SYN <em>missing</em> image after</p>\n").doesNotContain("img");
    }

    @Test
    void aReferenceWithoutResolverForItsSchemeKeepsTheAlternativeText() {
        assertThat(renderer.render("![SYN alt](faction:symbol)")).doesNotContain("<img").contains("SYN alt");
    }

    @Test
    void externalAndRelativeImagesNeverRender() {
        String html = renderer.render("![ext](https://example.org/x.png) ![rel](/images/" + SYMBOL + ") ![none]()\n");

        assertThat(html).doesNotContain("<img", "example.org").contains("ext", "rel", "none");
    }

    @Test
    void rawHtmlImagesOnlyKeepALocalSource() {
        String html = renderer.render("<img src=\"https://example.org/x.png\" alt=\"ext\">\n\n"
                + "<img src=\"/images/" + SYMBOL + "\" alt=\"local\" onerror=\"x()\">\n");

        assertThat(html).doesNotContain("example.org", "onerror", "alt=\"ext\"")
                .contains("<img src=\"/images/" + SYMBOL + "\" alt=\"local\" />");
    }

    @Test
    void theStoredAlternativeTextDescribesAnImageWithoutOne() {
        assertThat(renderer.render("![](test:described)")).contains("alt=\"SYN stored description\"");
        assertThat(renderer.render("![SYN own](test:described)")).contains("alt=\"SYN own\"")
                .doesNotContain("stored description");
        assertThat(renderer.render("![](test:blank)")).contains("alt=\"\"");
    }

    @Test
    void anImageWithoutAnyAlternativeTextStaysWithoutOne() {
        String html = renderer.render("![](test:current)", new ArticleRenderContext("", Map.of("image",
                SYMBOL.toString())));

        assertThat(html).contains("<img src=\"/images/" + SYMBOL + "\" alt=\"\" />");
    }

    @Test
    void theFirstResolverThatFindsTheImageWins() {
        ArticleRenderer both = new ArticleRenderer(List.of(TEST, SECOND));

        assertThat(both.render("![x](test:described)")).contains("/images/" + OTHER);
        assertThat(both.render("![x](test:unknown)")).contains("/images/" + SYMBOL);
    }

    @Test
    void aMissingContextCountsAsTheEmptyContext() {
        assertThat(renderer.render("![x](test:described)", null)).contains("src=\"/images/" + OTHER + "\"");
        assertThat(renderer.render(null, null)).isEmpty();
    }
}
