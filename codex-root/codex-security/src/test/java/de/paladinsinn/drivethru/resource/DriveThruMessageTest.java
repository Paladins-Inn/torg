/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.resource;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DriveThruMessage#getData()}.
 */
class DriveThruMessageTest {

    @Test
    void wrapsTheOptionalPayload() {
        DriveThruMessage<String> message = new DriveThruMessage<>();
        assertThat(message.getData()).isEmpty();

        message.setMessage("payload");

        assertThat(message.getData()).contains("payload");
    }
}
