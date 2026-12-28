/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class GroupingDimensionTest {

    @Test
    void tagIsTheKeyOfTheDimension() {
        assertThat(GroupingDimension.PERK_GROUP.getTag()).isEqualTo("perk-group");
        assertThat(GroupingDimension.TAG.getTag()).isEqualTo("tag");
        assertThat(GroupingDimension.RACE.getTag()).isEqualTo("race");
    }
}
