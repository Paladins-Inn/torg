/*
 * Copyright (c) 2027 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.application.port.in.ArticleTeaser;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.i18n.time.UserTime;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** The AI label of the teaser tiles (ADR-071). All data is synthetic. */
class NewsTeaserAiLabelTest {
    private static TeaserView view(final boolean label) {
        ImageQuery images = mock(ImageQuery.class);
        NewsViews views = new NewsViews(new ArticleRenderer(List.of(new CenArticleImageResolver(images))),
                mock(UserTime.class), images);
        CenFrame frame = new CenFrame(WebTestTexts.texts().forLocale(Locale.UK), "/cen", "Title", "delphi-council",
                List.of(), List.of(), null, null, null);
        return views.teaser(frame, new ArticleTeaser(new UUID(0, 1), "delphi-council", SourceKind.MISSION, "en", false,
                "SYN", "SYN", null, "", null, null, null, label));
    }

    @Test
    void aTeaserOfAiOutputCarriesTheLabelWithItsText() {
        assertThat(view(true).aiLabel()).isEqualTo(new NewsArticleView.AiLabel("/cen/ai/eu-ai-icon-black.svg",
                "Written with the help of AI"));
        assertThat(view(false).aiLabel()).isNull();
    }
}
