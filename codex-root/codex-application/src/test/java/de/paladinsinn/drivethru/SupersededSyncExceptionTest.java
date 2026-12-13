/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SupersededSyncException}.
 */
class SupersededSyncExceptionTest {

    @Test
    void isAnUncheckedExceptionCarryingTheDiagnosticReason() {
        SupersededSyncException exception = new SupersededSyncException("logout");

        assertThat(exception).isInstanceOf(RuntimeException.class).hasMessage("logout").hasNoCause();
    }
}
