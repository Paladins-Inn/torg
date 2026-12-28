/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.links;

import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The addresses of the links that readers of a news article can follow (ADR-065). */
class RenderedArticleLinksTest {
    private final RenderedArticleLinks links = new RenderedArticleLinks(new ArticleRenderer());

    @Test
    void onlyTheLinksOfTheRenderedTeaserAndTextCount() {
        assertThat(links.addresses(new ArticleVariant("en", "[no](https://title.example.org)",
                "[a](https://a.example.org/?x=1&y=2 \"title\") and `https://code.example.org`",
                """
                [b][ref], <https://auto.example.org/>, https://plain.example.org, href="https://quoted.example.org"
                <script>location = "https://script.example.org"</script> [no](javascript:alert)
                ![Alt](https://image.example.org/x.png)

                [ref]: https://b.example.org/%6F
                """))).containsExactly("https://a.example.org/?x=1&y=2", "https://b.example.org/%6F",
                        "https://auto.example.org/");
        assertThat(links.addresses(new ArticleVariant("en", "", "", ""))).isEmpty();
    }
}
