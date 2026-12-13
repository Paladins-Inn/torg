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

class DcisEntityTest {
    private static final OffsetDateTime PAST = OffsetDateTime.of(2024, 8, 24, 0, 0, 0, 0, ZoneOffset.UTC);

    /** A subclass without own lifecycle behaviour, so the default hook of the base class runs. */
    private static final class PlainEntity extends DcisEntity {
    }

    @Test
    void persistingAssignsIdAndTimestampsWithTheDefaultHook() {
        PlainEntity entity = new PlainEntity();

        entity.prePersist();

        assertThat(entity.getId()).isNotNull();
        assertThat(entity.getCreated()).isNotNull().isEqualTo(entity.getModified());
        assertThat(entity.getDeleted()).isNull();
    }

    @Test
    void updatingOnlyTouchesTheModificationWithTheDefaultHook() {
        UUID id = UUID.randomUUID();
        PlainEntity entity = new PlainEntity();
        entity.setId(id);
        entity.setCreated(PAST);

        entity.preUpdate();

        assertThat(entity.getId()).isEqualTo(id);
        assertThat(entity.getCreated()).isEqualTo(PAST);
        assertThat(entity.getModified()).isAfter(PAST);
    }

    @Test
    void entitiesOfDifferentTypesWithTheSameIdAreNotEqual() {
        UUID id = UUID.randomUUID();
        PlainEntity plain = new PlainEntity();
        plain.setId(id);
        Operative operative = new Operative();
        operative.setId(id);

        assertThat(operative).isNotEqualTo(plain);
        assertThat(plain.toString()).contains(id.toString());
    }
}
