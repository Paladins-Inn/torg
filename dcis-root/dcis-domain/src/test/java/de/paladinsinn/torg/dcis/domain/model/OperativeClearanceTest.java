/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import de.paladinsinn.torg.codex.domain.model.ClearanceLevel;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class OperativeClearanceTest {
    @ParameterizedTest(name = "{0} XP gives clearance {1}")
    @CsvSource({
            "-1,ALPHA", "0,ALPHA", "49,ALPHA",
            "50,BETA", "199,BETA",
            "200,GAMMA", "499,GAMMA",
            "500,DELTA", "999,DELTA",
            "1000,OMEGA", "100000,OMEGA"
    })
    void derivesTheClearanceFromTheXp(final long xp, final ClearanceLevel expected) {
        assertThat(OperativeClearance.forXp(xp)).isEqualTo(expected);
    }
}
