/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp;

import de.paladinsinn.torg.cen.application.port.in.ArticleDetailView;
import de.paladinsinn.torg.cen.application.port.in.ArticleTeaser;
import de.paladinsinn.torg.cen.application.port.in.CategoryView;
import de.paladinsinn.torg.cen.application.port.in.MainPageView;
import de.paladinsinn.torg.cen.application.port.in.NewsQuery;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.core.mcp.api.McpErrorCode;
import de.paladinsinn.torg.core.mcp.api.McpToolException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The news tools read the released articles through the query of the public pages; an unknown faction or article
 * answers {@code not_found}.
 */
class NewsMcpToolsTest {
    private static final String FACTION = "delphi-council";
    private static final UUID ID = UUID.fromString("5e0e0000-0003-4000-8000-000000000031");

    private final NewsQuery news = mock(NewsQuery.class);
    private final NewsMcpTools tools = new NewsMcpTools(news);

    private static ArticleTeaser teaser() {
        return new ArticleTeaser(ID, FACTION, SourceKind.MISSION, "en", false, "SYN", "SYN teaser", null, "",
                LocalDate.of(2018, 3, 24), null, Instant.parse("2026-12-31T10:00:00Z"));
    }

    @Test
    void theFactionsAndTheDateOfTheCampaignArePublic() {
        when(news.factions()).thenReturn(List.of(FACTION));
        when(news.currentCed()).thenReturn(LocalDate.of(2018, 4, 1));

        assertThat(tools.newsFactions()).containsExactly(FACTION);
        assertThat(tools.newsCurrentCed()).isEqualTo("2018-04-01");
    }

    @Test
    void theMainPageAndTheCategoriesOfAFaction() {
        MainPageView main = new MainPageView(FACTION, List.of(), List.of(), teaser(), List.of(), List.of(), Set.of(),
                false);
        CategoryView category = new CategoryView(List.of(teaser()), 2, 3, 41);
        when(news.mainPage(FACTION, "de")).thenReturn(Optional.of(main));
        when(news.category(FACTION, SourceKind.DECISION_POINT, "en", 2, 20)).thenReturn(Optional.of(category));

        assertThat(tools.newsMainPage(FACTION, "de")).isSameAs(main);
        assertThat(tools.newsCategory(FACTION, "decision-point", null, 2, null)).isSameAs(category);
        assertThat(catchThrowableOfType(McpToolException.class, () -> tools.newsMainPage("gone", null)).getCode())
                .isEqualTo(McpErrorCode.NOT_FOUND);
        assertThat(catchThrowableOfType(McpToolException.class,
                () -> tools.newsCategory("gone", "mission", null, null, null)).getCode())
                .isEqualTo(McpErrorCode.NOT_FOUND);
    }

    @Test
    void theCalendarTakesIsoDates() {
        LocalDate from = LocalDate.of(2018, 3, 1);
        LocalDate to = LocalDate.of(2018, 4, 1);
        when(news.calendar(FACTION, SourceKind.MISSION, "en", from, to)).thenReturn(Optional.of(List.of(teaser())));

        assertThat(tools.newsCalendar(FACTION, "mission", null, "2018-03-01", " 2018-04-01 ")).hasSize(1);
        assertThat(catchThrowableOfType(McpToolException.class,
                () -> tools.newsCalendar("gone", "mission", null, "2018-03-01", "2018-04-01")).getCode())
                .isEqualTo(McpErrorCode.NOT_FOUND);
        assertThat(catchThrowableOfType(McpToolException.class,
                () -> tools.newsCalendar(FACTION, "mission", null, "March", "2018-04-01")).getViolations())
                .containsExactly(NewsMcpTools.DATE);
        assertThat(catchThrowableOfType(McpToolException.class,
                () -> tools.newsCalendar(FACTION, "mission", null, "2018-03-01", null)).getViolations())
                .containsExactly(NewsMcpTools.DATE);
    }

    @Test
    void anArticleNamesItsAuthorsAndTheAiLabel() {
        ArticleDetailView article = new ArticleDetailView(ID, FACTION, FACTION, SourceKind.MISSION, "en", false,
                List.of("en"), "SYN", "SYN teaser", "SYN text", null, "", List.of(), null, null,
                Instant.parse("2026-12-31T10:00:00Z"), true, List.of("SYN Editor"));
        when(news.article(ID, null, "en")).thenReturn(Optional.of(article));

        assertThat(tools.newsArticle(ID, " ", null)).isSameAs(article)
                .satisfies(found -> assertThat(found.authors()).containsExactly("SYN Editor"))
                .satisfies(found -> assertThat(found.aiLabel()).isTrue());
        assertThat(catchThrowableOfType(McpToolException.class, () -> tools.newsArticle(ID, FACTION, "fr"))
                .getCode()).isEqualTo(McpErrorCode.NOT_FOUND);
    }
}
