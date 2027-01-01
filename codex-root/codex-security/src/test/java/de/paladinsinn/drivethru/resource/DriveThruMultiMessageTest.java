/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.resource;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DriveThruMultiMessage#getData()}.
 */
class DriveThruMultiMessageTest {

    @Test
    void returnsAnEmptyListUntilAPayloadIsSet() {
        DriveThruMultiMessage<String> message = new DriveThruMultiMessage<>();
        assertThat(message.getData()).isEmpty();

        message.setMessage(List.of("a", "b"));

        assertThat(message.getData()).containsExactly("a", "b");
    }
}
