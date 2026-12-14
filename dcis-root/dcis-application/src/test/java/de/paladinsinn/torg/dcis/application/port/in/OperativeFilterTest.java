/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OperativeFilterTest {
    @Test
    void allMatchesActiveOperativesWithoutCriteria() {
        assertThat(OperativeFilter.all()).isEqualTo(new OperativeFilter(null, null, null, false));
    }
}
