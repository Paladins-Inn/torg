/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OperativeEntityLifecycleTest {
    private static final OffsetDateTime PAST = OffsetDateTime.of(2024, 8, 24, 0, 0, 0, 0, ZoneOffset.UTC);

    @Test
    void persistingAssignsIdAndTimestamps() {
        Operative operative = new Operative();

        operative.prePersist();

        assertThat(operative.getId()).isNotNull();
        assertThat(operative.getCreated()).isNotNull().isEqualTo(operative.getModified());
    }

    @Test
    void persistingKeepsGivenIdAndCreation() {
        UUID id = UUID.randomUUID();
        Operative operative = new Operative();
        operative.setId(id);
        operative.setCreated(PAST);

        operative.prePersist();

        assertThat(operative.getId()).isEqualTo(id);
        assertThat(operative.getCreated()).isEqualTo(PAST);
        assertThat(operative.getModified()).isAfter(PAST);
    }

    @Test
    void updatingTouchesModificationButKeepsCreation() {
        Operative operative = new Operative();
        operative.setCreated(PAST);

        operative.preUpdate();

        assertThat(operative.getCreated()).isEqualTo(PAST);
        assertThat(operative.getModified()).isAfter(PAST);
    }

    @Test
    void theCampaignEntitiesGetIdAndTimestampsLikeTheOperative() {
        List<DcisEntity> entities = List.of(new Mission(), new Briefing(), new Debrief(), new Report(),
                new NoteToOperatives());

        entities.forEach(DcisEntity::prePersist);

        assertThat(entities).allSatisfy(entity -> {
            assertThat(entity.getId()).isNotNull();
            assertThat(entity.getCreated()).isNotNull().isEqualTo(entity.getModified());
            assertThat(entity.getDeleted()).isNull();
        });

        entities.forEach(entity -> entity.setCreated(PAST));
        entities.forEach(DcisEntity::preUpdate);

        assertThat(entities).allSatisfy(entity -> {
            assertThat(entity.getCreated()).isEqualTo(PAST);
            assertThat(entity.getModified()).isAfter(PAST);
        });
    }

    @Test
    void equalityIsRestrictedToTheIdentity() {
        UUID id = UUID.randomUUID();
        Operative first = new Operative();
        first.setId(id);
        first.setName("first");
        Operative second = new Operative();
        second.setId(id);
        second.setName("second");

        assertThat(first).isEqualTo(second).hasSameHashCodeAs(second);
        assertThat(first.toString()).contains(id.toString());
    }
}
