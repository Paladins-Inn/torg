/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The lifecycle callbacks and the equality of the JPA entity of the API keys (ADR-061).
 */
class ApiKeyEntityTest {
    private static final OffsetDateTime PAST = OffsetDateTime.of(2026, 12, 1, 0, 0, 0, 0, ZoneOffset.UTC);

    @Test
    void persistingAssignsAMissingIdAndCreationTime() {
        ApiKey entity = new ApiKey();

        entity.prePersist();

        assertThat(entity.getId()).isNotNull();
        assertThat(entity.getCreated()).isNotNull().isEqualTo(entity.getModified());
    }

    @Test
    void persistingKeepsAGivenIdAndCreationTime() {
        UUID id = UUID.randomUUID();
        ApiKey entity = new ApiKey();
        entity.setId(id);
        entity.setCreated(PAST);

        entity.prePersist();

        assertThat(entity.getId()).isEqualTo(id);
        assertThat(entity.getCreated()).isEqualTo(PAST);
        assertThat(entity.getModified()).isAfter(PAST);
    }

    @Test
    void updatingTouchesOnlyTheModification() {
        ApiKey entity = new ApiKey();
        entity.setCreated(PAST);

        entity.preUpdate();

        assertThat(entity.getCreated()).isEqualTo(PAST);
        assertThat(entity.getModified()).isAfter(PAST);
    }

    @Test
    void equalityUsesTheIdAndTheTextHidesTheHash() {
        UUID id = UUID.randomUUID();
        ApiKey first = new ApiKey();
        first.setId(id);
        first.setSecretHash("0".repeat(64));
        first.setPrefix("dcis_0000abcd");
        ApiKey second = new ApiKey();
        second.setId(id);

        assertThat(first).isEqualTo(second).hasSameHashCodeAs(second);
        assertThat(first.toString()).contains("dcis_0000abcd").doesNotContain("0".repeat(64));
    }
}
