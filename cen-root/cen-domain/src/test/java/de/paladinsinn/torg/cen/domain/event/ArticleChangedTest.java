/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain.event;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class ArticleChangedTest {
    @Test
    void theEventNamesTheArticleAndTheKindOfTheChange() {
        ArticleChanged event = new ArticleChanged(new UUID(0, 1), ArticleChanged.Change.RELEASED);

        assertThat(event.article()).isEqualTo(new UUID(0, 1));
        assertThat(event.change()).isEqualTo(ArticleChanged.Change.RELEASED);
        assertThatNullPointerException().isThrownBy(() -> new ArticleChanged(null, ArticleChanged.Change.SAVED))
                .withMessage("article");
        assertThatNullPointerException().isThrownBy(() -> new ArticleChanged(new UUID(0, 1), null))
                .withMessage("change");
    }
}
