/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the invariants and factory of {@link DriveThruLibrarySnapshot}.
 */
class DriveThruLibrarySnapshotTest {

    private static final int FIRST_ID = 910_001;
    private static final int SECOND_ID = 910_002;
    private static final Instant LOADED_AT = Instant.parse("2026-12-12T10:15:30Z");

    @Test
    void keepsOnlyDistinctPositiveIdsAsAnImmutableList() {
        DriveThruLibrarySnapshot snapshot = new DriveThruLibrarySnapshot(
                Arrays.asList(SECOND_ID, null, 0, -1, FIRST_ID, SECOND_ID), "777001", LOADED_AT);

        assertThat(snapshot.productIds()).containsExactly(SECOND_ID, FIRST_ID);
        assertThat(snapshot.customerId()).isEqualTo("777001");
        assertThat(snapshot.loadedAt()).isEqualTo(LOADED_AT);
        assertThatThrownBy(() -> snapshot.productIds().add(FIRST_ID)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void factoryCopiesCollectionsAndTreatsMissingIdsAsAnEmptyLibrary() {
        LinkedHashSet<Integer> collected = new LinkedHashSet<>(List.of(FIRST_ID, SECOND_ID));

        DriveThruLibrarySnapshot snapshot = DriveThruLibrarySnapshot.of(collected, null, LOADED_AT);
        collected.clear();

        assertThat(snapshot.productIds()).containsExactly(FIRST_ID, SECOND_ID);
        assertThat(snapshot.customerId()).isNull();
        assertThat(DriveThruLibrarySnapshot.of(null, null, LOADED_AT).productIds()).isEmpty();
    }

    @Test
    void rejectsMissingIdListsAndTimestamps() {
        assertThatThrownBy(() -> new DriveThruLibrarySnapshot(null, null, LOADED_AT))
                .isInstanceOf(NullPointerException.class).hasMessage("productIds");
        assertThatThrownBy(() -> new DriveThruLibrarySnapshot(List.of(), null, null))
                .isInstanceOf(NullPointerException.class).hasMessage("loadedAt");
    }
}
