/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp;

import de.paladinsinn.torg.cen.mcp.dto.InfoArticleMcpDto;
import de.paladinsinn.torg.cen.mcp.dto.InfoArticleMcpSummaryDto;
import de.paladinsinn.torg.core.application.article.ArticleQuery;
import de.paladinsinn.torg.core.domain.article.Article;
import de.paladinsinn.torg.core.mcp.api.McpErrorCode;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The information articles come from the file-based articles in the wanted language, English by default.
 */
class InfoArticleMcpToolsTest {
    private final ArticleQuery query = mock(ArticleQuery.class);
    private final InfoArticleMcpTools tools = new InfoArticleMcpTools(query);

    @Test
    void theArticlesAreListedAndShownInTheirLanguage() {
        Article about = mock(Article.class);
        when(about.slug()).thenReturn("about");
        when(about.title()).thenReturn("SYN About");
        when(about.language()).thenReturn(Locale.GERMAN);
        when(about.text()).thenReturn("SYN text");
        when(query.findAll(Locale.ENGLISH)).thenReturn(List.of(about));
        when(query.findBySlug("about", Locale.GERMAN)).thenReturn(Optional.of(about));

        assertThat(tools.infoArticlesList(null)).containsExactly(new InfoArticleMcpSummaryDto("about", "SYN About",
                "de"));
        assertThat(tools.infoArticleGet("about", "de")).isEqualTo(new InfoArticleMcpDto("about", "SYN About", "de",
                "SYN text"));
        assertThat(catchThrowableOfType(McpToolException.class, () -> tools.infoArticleGet("gone", null)).getCode())
                .isEqualTo(McpErrorCode.NOT_FOUND);
    }
}
