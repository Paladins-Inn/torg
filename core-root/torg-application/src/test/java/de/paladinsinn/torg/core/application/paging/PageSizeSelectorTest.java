/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.paging;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PageSizeSelectorTest {
    private static final PageSize ALL = new PageSize(PageSize.ALL);

    private static PageSizeSelector selector(final PageSize size, final long total) {
        return new PageSizeSelector(size, true, total, Map.of());
    }

    @Test
    void theSelectorShowsAlsoForASinglePage() {
        assertThat(selector(ALL, 11).isShown()).isTrue();
        assertThat(selector(ALL, 10).isShown()).isFalse();
    }

    @Test
    void onlyAllBeyondTheLimitIsCut() {
        assertThat(selector(ALL, PageSize.MAX_LIMIT + 1L).isCut()).isTrue();
        assertThat(selector(ALL, PageSize.MAX_LIMIT).isCut()).isFalse();
        assertThat(selector(PageSize.LIST, PageSize.MAX_LIMIT + 1L).isCut()).isFalse();
    }

    @Test
    void theStateKeepsItsOrderWithoutEmptyParameters() {
        Map<String, String> state = new LinkedHashMap<>();
        state.put("type", "private");
        state.put("role", null);
        state.put("sort", "name");

        var selector = new PageSizeSelector(PageSize.LIST, false, 11, state);

        assertThat(selector.state()).containsExactly(Map.entry("type", "private"), Map.entry("sort", "name"));
        assertThatThrownBy(() -> selector.state().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatNullPointerException().isThrownBy(() -> selector(null, 1));
    }
}
