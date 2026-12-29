/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The filter of the work list always names a faction (ADR-065). */
class ArticleFilterTest {
    @Test
    void theFilterNeedsAFactionOnly() {
        assertThat(new ArticleFilter("synthetic-faction", null, null, false).faction()).isEqualTo("synthetic-faction");
        assertThatThrownBy(() -> new ArticleFilter(null, Set.of(ArticleState.DRAFT), SourceKind.MISSION, true))
                .isInstanceOf(NullPointerException.class).hasMessage("faction");
    }

    @Test
    void noStateMeansEveryState() {
        for (Set<ArticleState> none : Arrays.<Set<ArticleState>>asList(null, Set.of())) {
            assertThat(new ArticleFilter("synthetic-faction", none, null, false).states())
                    .containsExactlyInAnyOrder(ArticleState.values());
        }
        Set<ArticleState> some = EnumSet.of(ArticleState.DRAFT, ArticleState.WITHDRAWN);
        ArticleFilter filter = new ArticleFilter("synthetic-faction", some, null, false);
        some.clear();
        assertThat(filter.states()).containsExactlyInAnyOrder(ArticleState.DRAFT, ArticleState.WITHDRAWN);
    }
}
