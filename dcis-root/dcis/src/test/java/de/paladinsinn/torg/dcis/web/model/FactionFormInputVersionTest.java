/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The hidden version of the faction form (to-do 37): a missing or malformed version counts as none.
 */
class FactionFormInputVersionTest {
    @Test
    void theVersionIsANumberOrNone() {
        assertThat(new FactionFormInput("s", "n", null, null, null, null, " 7 ").versionNumber()).isEqualTo(7);
        assertThat(new FactionFormInput("s", "n", null, null, null, null, "x").versionNumber()).isNull();
        assertThat(new FactionFormInput("s", "n", null, null, null, null, " ").versionNumber()).isNull();
        assertThat(new FactionFormInput("s", "n", null, null, null, null).versionNumber()).isNull();
        assertThat(new FactionFormInput("s", "n", null, null, null, null).version()).isNull();
    }
}
