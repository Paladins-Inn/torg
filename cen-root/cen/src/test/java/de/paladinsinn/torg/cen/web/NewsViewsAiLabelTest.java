/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.application.port.in.ArticleDetailView;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The AI label and the authors of an article page (ADR-071): the unchanged EU icon with an alternative text in the language
 * of the page, and the names of the authors.
 */
class NewsViewsAiLabelTest {
    private static final UUID ID = new UUID(0, 1);
    private static final Instant RELEASED = Instant.parse("2026-12-31T10:00:00Z");

    @Test
    void anArticleWithAiOutputShowsTheIconAndItsAuthors() {
        UserTime time = mock(UserTime.class);
        when(time.date(any(Instant.class))).thenReturn("31 Dec 2026");
        NewsViews views = new NewsViews(new ArticleRenderer(List.of()), time, mock(ImageQuery.class));
        CenFrame german = new CenFrame(WebTestTexts.texts().forLocale(Locale.GERMAN), "/cen", "Head",
                "delphi-council", List.of(), List.of(), null, null, null);

        NewsArticleView view = views.article(german, new ArticleDetailView(ID, "delphi-council", "delphi-council",
                SourceKind.DEBRIEF, "de", false, List.of("de"), "Head", "SYN", "SYN", null, "", List.of(), null, null,
                RELEASED, true, List.of("SYN Erste", "SYN Zweite"))).article();

        assertThat(view.aiLabel()).isEqualTo(new NewsArticleView.AiLabel("/cen/ai/eu-ai-icon-black.svg",
                "Mit Hilfe von KI geschrieben"));
        assertThat(view.authors()).isEqualTo("Geschrieben von SYN Erste, SYN Zweite");
        assertThat(view.kind()).isEqualTo("Debrief");
    }
}
