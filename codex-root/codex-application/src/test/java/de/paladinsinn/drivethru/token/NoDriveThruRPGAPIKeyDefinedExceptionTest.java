/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.token;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the message of {@link NoDriveThruRPGAPIKeyDefinedException}.
 */
class NoDriveThruRPGAPIKeyDefinedExceptionTest {

    @Test
    void namesTheUserWithoutAnApiKey() {
        assertThat(new NoDriveThruRPGAPIKeyDefinedException("alice"))
                .isInstanceOf(Exception.class)
                .hasMessage("User 'alice' has no DriveThruRPG API key defined.");
    }
}
