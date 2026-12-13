/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the invariants of {@link DriveThruLibraryBatch}.
 */
class DriveThruLibraryBatchTest {

    private static final int FIRST_ID = 910_001;
    private static final int SECOND_ID = 910_002;
    private static final int NEGATIVE_ID = -5;

    @Test
    void keepsOnlyDistinctPositiveIdsInUpstreamOrderAsAnImmutableList() {
        DriveThruLibraryBatch batch = new DriveThruLibraryBatch(
                1, Arrays.asList(SECOND_ID, null, 0, NEGATIVE_ID, FIRST_ID, SECOND_ID), "777001");

        assertThat(batch.pageNumber()).isEqualTo(1);
        assertThat(batch.productIds()).containsExactly(SECOND_ID, FIRST_ID);
        assertThat(batch.customerId()).isEqualTo("777001");
        assertThatThrownBy(() -> batch.productIds().add(FIRST_ID)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsNonPositivePageNumbersAndMissingIdLists() {
        assertThatThrownBy(() -> new DriveThruLibraryBatch(0, List.of(), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("pageNumber must be >= 1.");
        assertThatThrownBy(() -> new DriveThruLibraryBatch(1, null, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("productIds");
    }
}
