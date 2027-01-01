/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.publishers;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the id-normalizing accessors of {@link Publisher}.
 */
class PublisherTest {

    private static final int PUBLISHER_ID = 9_100;

    @Test
    void normalizesMissingPublisherIdsToZeroAndStoresAssignedIds() {
        Publisher publisher = new Publisher();
        assertThat(publisher.getPublisherId()).isZero();

        publisher.setPublisherId(PUBLISHER_ID);

        assertThat(publisher.getPublisherId()).isEqualTo(PUBLISHER_ID);
        assertThat(publisher.getPublisherIdValue()).isEqualTo(PUBLISHER_ID);
    }
}
