/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.editor;

import de.paladinsinn.torg.cen.application.port.in.SeenArticle;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** One value of the form names an article with its shown state and notice (ADR-065). */
class SelectedArticleTest {
    private static final UUID ID = new UUID(0, 1);

    @Test
    void theValueComesBackUnchanged() {
        for (SourceNotice notice : new SourceNotice[] {null, SourceNotice.SOURCE_DELETED}) {
            SelectedArticle article = new SelectedArticle(ID, new SeenArticle(ArticleState.RELEASED, notice));
            assertThat(SelectedArticle.read(article.value())).contains(article);
        }
    }

    @Test
    void anUnknownStateFitsNoArticle() {
        assertThat(SelectedArticle.read(ID + ":x:y")).get().extracting(SelectedArticle::seen)
                .isEqualTo(new SeenArticle(null, null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "x", "x:DRAFT:", "00000000-0000-0000-0000-000000000001",
        "00000000-0000-0000-0000-000000000001:DRAFT", "00000000-0000-0000-0000-000000000001:DRAFT::"})
    void aValueThatNoPageSendsIsNoArticle(final String value) {
        assertThat(SelectedArticle.read(value)).isEmpty();
    }
}
