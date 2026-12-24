/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class FactionXpAccountLifecycleTest {
    private static final OffsetDateTime PAST = OffsetDateTime.of(2024, 8, 24, 0, 0, 0, 0, ZoneOffset.UTC);

    @Test
    void persistingSetsTheCreationOnlyIfItIsMissing() {
        FactionXpAccount fresh = new FactionXpAccount();
        FactionXpAccount given = new FactionXpAccount();
        given.setCreated(PAST);

        fresh.prePersist();
        given.prePersist();

        assertThat(fresh.getCreated()).isNotNull().isEqualTo(fresh.getModified());
        assertThat(given.getCreated()).isEqualTo(PAST);
        assertThat(given.getModified()).isAfter(PAST);
    }
}
