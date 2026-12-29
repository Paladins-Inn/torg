/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.paging;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class PageSizeTest {
    @Test
    void theValuesAreTheOnesOfTheSelectorInItsOrder() {
        assertThat(PageSize.VALUES).containsExactly("10", "25", "50", "75", "100", "150", "all");
        assertThat(PageSize.VALUES.stream().map(value -> new PageSize(value).limit()))
                .containsExactly(10, 25, 50, 75, 100, 150, PageSize.MAX_LIMIT);
    }

    @Test
    void onlySelectableValuesArePageSizes() {
        assertThat(PageSize.of(" ALL ")).contains(new PageSize(PageSize.ALL));
        assertThat(PageSize.of("50")).contains(new PageSize("50"));
        assertThat(PageSize.of(null)).isEmpty();
        assertThat(PageSize.of("")).isEmpty();
        assertThat(PageSize.of("11")).isEmpty();
        assertThatIllegalArgumentException().isThrownBy(() -> new PageSize("250"));
        assertThatIllegalArgumentException().isThrownBy(() -> new PageSize(null));
    }

    @Test
    void aLimitLeadsBackToItsPageSize() {
        assertThat(PageSize.VALUES.stream().map(PageSize::new))
                .allSatisfy(size -> assertThat(PageSize.ofLimit(size.limit())).contains(size));
        assertThat(PageSize.ofLimit(20)).isEmpty();
    }

    @Test
    void theRequestPrecedesTheSessionAndTheFallback() {
        assertThat(PageSize.resolve("10", "50", PageSize.LIST).value()).isEqualTo("10");
        assertThat(PageSize.resolve("nonsense", "50", PageSize.LIST).value()).isEqualTo("50");
        assertThat(PageSize.resolve(null, "nonsense", PageSize.LIST)).isEqualTo(PageSize.LIST);
        assertThat(PageSize.resolve(null, null, PageSize.HISTORY)).isEqualTo(PageSize.HISTORY);
    }

    @Test
    void theChoiceNeedsMoreEntriesThanTheSmallestPage() {
        assertThat(PageSize.isSelectable(10)).isFalse();
        assertThat(PageSize.isSelectable(11)).isTrue();
    }

    @Test
    void onlyAllShowsAllEntries() {
        assertThat(new PageSize(PageSize.ALL).isAll()).isTrue();
        assertThat(PageSize.LIST.isAll()).isFalse();
    }
}
