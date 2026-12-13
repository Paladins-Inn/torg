/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class PageTest {
    @Test
    void calculatesTheNumberOfPages() {
        assertThat(new Page<>(List.of(), 0, 50, 0).totalPages()).isZero();
        assertThat(new Page<>(List.of("a"), 0, 50, 50).totalPages()).isEqualTo(1);
        assertThat(new Page<>(List.of("a"), 1, 50, 51).totalPages()).isEqualTo(2);
    }

    @Test
    void copiesTheContentAndTreatsMissingContentAsEmpty() {
        List<String> content = new ArrayList<>(List.of("a"));
        Page<String> page = new Page<>(content, 0, 10, 1);
        content.add("b");

        assertThat(page.content()).containsExactly("a");
        assertThat(new Page<String>(null, 0, 10, 0).content()).isEmpty();
    }

    @Test
    void mapsTheElementsAndKeepsThePagingData() {
        Page<Integer> mapped = new Page<>(List.of("a", "bb"), 2, 2, 6).map(String::length);

        assertThat(mapped).isEqualTo(new Page<>(List.of(1, 2), 2, 2, 6));
    }

    @Test
    void rejectsInvalidPagingData() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Page<>(List.of(), -1, 10, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> new Page<>(List.of(), 0, 0, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> new Page<>(List.of(), 0, 10, -1))
                .withMessageContaining("totalElements");
    }
}
