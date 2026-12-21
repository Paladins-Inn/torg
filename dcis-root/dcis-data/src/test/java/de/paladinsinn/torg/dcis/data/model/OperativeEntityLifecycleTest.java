/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.model;

import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OperativeEntityLifecycleTest {
    private static final OffsetDateTime PAST = OffsetDateTime.of(2024, 8, 24, 0, 0, 0, 0, ZoneOffset.UTC);

    @Test
    void persistingAssignsIdAndTimestamps() {
        OperativeHistoryEntry entry = new OperativeHistoryEntry();
        Operative operative = new Operative();
        operative.setHistory(new ArrayList<>(List.of(entry)));

        operative.prePersist();

        assertThat(operative.getId()).isNotNull();
        assertThat(operative.getCreated()).isNotNull().isEqualTo(operative.getModified());
        assertThat(entry.getCreated()).isNotNull().isEqualTo(entry.getModified());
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
        OperativeHistoryEntry entry = new OperativeHistoryEntry();
        entry.setCreated(PAST);
        Operative operative = new Operative();
        operative.setCreated(PAST);
        operative.setHistory(new ArrayList<>(List.of(entry)));

        operative.preUpdate();

        assertThat(operative.getCreated()).isEqualTo(PAST);
        assertThat(operative.getModified()).isAfter(PAST);
        assertThat(entry.getCreated()).isEqualTo(PAST);
        assertThat(entry.getModified()).isAfter(PAST);
    }

    @Test
    void persistingAndUpdatingTouchTheReportsLikeTheMissions() {
        OperativeReportEntry entry = new OperativeReportEntry();
        Operative operative = new Operative();
        operative.setReports(new ArrayList<>(List.of(entry)));

        operative.prePersist();

        assertThat(entry.getCreated()).isNotNull().isEqualTo(entry.getModified());

        entry.setCreated(PAST);
        operative.preUpdate();

        assertThat(entry.getCreated()).isEqualTo(PAST);
        assertThat(entry.getModified()).isAfter(PAST);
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
