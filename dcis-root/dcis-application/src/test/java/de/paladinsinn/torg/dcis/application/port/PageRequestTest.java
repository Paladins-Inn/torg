/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class PageRequestTest {
    @Test
    void acceptsTheFirstPage() {
        assertThat(new PageRequest(0, 1)).extracting(PageRequest::page, PageRequest::size).containsExactly(0, 1);
    }

    @Test
    void rejectsNegativePages() {
        assertThatIllegalArgumentException().isThrownBy(() -> new PageRequest(-1, 50)).withMessageContaining("page");
    }

    @Test
    void rejectsEmptyPages() {
        assertThatIllegalArgumentException().isThrownBy(() -> new PageRequest(0, 0)).withMessageContaining("size");
    }
}
