/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.ArticleState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/** The tabs of the work list: every state belongs to exactly one of them (ADR-065). */
class WorkListTabTest {
    @ParameterizedTest
    @EnumSource(ArticleState.class)
    void everyStateBelongsToOneTab(final ArticleState state) {
        assertThat(Arrays.stream(WorkListTab.values()).filter(tab -> tab.states().contains(state))).hasSize(1);
    }

    @Test
    void theValueOfTheAddressSelectsTheTab() {
        assertThat(WorkListTab.of("published")).isEqualTo(WorkListTab.PUBLISHED);
        assertThat(WorkListTab.PUBLISHED.states()).containsExactly(ArticleState.RELEASED);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"unpublished", "PUBLISHED", "unknown", ""})
    void theUnpublishedArticlesAreTheDefault(final String value) {
        assertThat(WorkListTab.of(value)).isEqualTo(WorkListTab.UNPUBLISHED);
    }
}
