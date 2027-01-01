/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.token;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the messages of {@link NoValidTokenException}.
 */
class NoValidTokenExceptionTest {

    @Test
    void describesTheMissingTokenGenericallyOrForAKey() {
        assertThat(new NoValidTokenException()).hasMessage("No valid token for DriveThruRPG.");
        assertThat(new NoValidTokenException("key-1")).hasMessage("No valid token for DriveThruRPG for apiKey: key-1");
    }
}
