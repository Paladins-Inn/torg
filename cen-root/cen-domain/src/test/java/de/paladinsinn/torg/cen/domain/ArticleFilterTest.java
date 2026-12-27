/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The filter of the work list always names a faction (ADR-065). */
class ArticleFilterTest {
    @Test
    void theFilterNeedsAFactionOnly() {
        assertThat(new ArticleFilter("synthetic-faction", null, null, false).faction()).isEqualTo("synthetic-faction");
        assertThatThrownBy(() -> new ArticleFilter(null, ArticleState.DRAFT, SourceKind.MISSION, true))
                .isInstanceOf(NullPointerException.class).hasMessage("faction");
    }
}
