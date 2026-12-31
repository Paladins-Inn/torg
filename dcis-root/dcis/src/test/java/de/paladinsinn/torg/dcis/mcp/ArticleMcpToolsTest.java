/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.core.application.article.ArticleQuery;
import de.paladinsinn.torg.core.domain.article.Article;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import de.paladinsinn.torg.dcis.mcp.dto.ArticleMcpDto;
import de.paladinsinn.torg.dcis.mcp.dto.ArticleMcpSummaryDto;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The article tools read the articles in the asked language, English by default.
 */
class ArticleMcpToolsTest {
    private final ArticleQuery articles = mock(ArticleQuery.class);
    private final ArticleMcpTools tools = new ArticleMcpTools(articles);
    private final Article about = new Article(UUID.randomUUID(), "about", "About", "SYN text", Locale.GERMAN);
    private final Article untagged = new Article(UUID.randomUUID(), "home", "Home", "SYN text", null);

    @Test
    void theArticlesAreListedInTheLanguage() {
        when(articles.findAll(Locale.ENGLISH)).thenReturn(List.of(untagged));
        when(articles.findAll(Locale.GERMAN)).thenReturn(List.of(about));

        assertThat(tools.articlesList(null)).containsExactly(new ArticleMcpSummaryDto("home", "Home", "en"));
        assertThat(tools.articlesList(" de ")).containsExactly(new ArticleMcpSummaryDto("about", "About", "de"));
    }

    @Test
    void anArticleIsShownOrNotFound() {
        when(articles.findBySlug("about", Locale.ENGLISH)).thenReturn(Optional.of(about));

        assertThat(tools.articleGet("about", "")).isEqualTo(new ArticleMcpDto("about", "About", "de", "SYN text"));
        assertThatThrownBy(() -> tools.articleGet("missing", null)).isInstanceOf(McpToolException.class);
    }
}
