/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The owner assignment of an operative without owner (ADR-041) and the version of operatives and factions for the
 * optimistic locking (to-do 37).
 */
class OperativeOwnerAndVersionTest {
    private static final Clock CREATED = Clock.fixed(Instant.parse("2026-12-12T10:15:30Z"), ZoneOffset.UTC);
    private static final Clock LATER = Clock.fixed(Instant.parse("2026-12-24T08:00:00Z"), ZoneOffset.UTC);
    private static final UUID OWNER = UUID.fromString("90000000-0000-4000-8000-000000000001");
    private static final UUID NEW_OWNER = UUID.fromString("90000000-0000-4000-8000-000000000002");

    @Test
    void onlyAnActiveOperativeWithoutOwnerIsAssignable() {
        Operative owned = Operative.newFor(OWNER, CREATED);
        Operative pseudonymized = owned.pseudonymize(CREATED);
        Operative reactivated = pseudonymized.reactivate(LATER);

        assertThat(owned.isAssignable()).as("owned").isFalse();
        assertThat(pseudonymized.isAssignable()).as("frozen").isFalse();
        assertThat(reactivated.isAssignable()).as("reactivated without owner").isTrue();
        assertThat(owned.retire(LATER).isAssignable()).as("retired with owner").isFalse();
        assertThat(owned.toBuilder().owner(null).build().retire(LATER).isAssignable())
                .as("retired without owner").isFalse();
    }

    @Test
    void assigningAnOwnerKeepsEverythingButOwnerAndTimeOfTheChange() {
        Operative reactivated = Operative.newFor(OWNER, CREATED).toBuilder().name("Syn Runner").xp(12)
                .version(4).build().pseudonymize(CREATED).reactivate(CREATED).toBuilder().ownerName("stale").build();

        Operative assigned = reactivated.assignOwner(NEW_OWNER, LATER);

        assertThat(assigned.getOwner()).isEqualTo(NEW_OWNER);
        assertThat(assigned.getOwnerName()).as("filled again when the operative is read").isNull();
        assertThat(assigned.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(assigned.getName()).as("keeps its pseudonym").isEqualTo(reactivated.getName());
        assertThat(assigned.getXp()).isEqualTo(12);
        assertThat(assigned.getVersion()).isEqualTo(4);
        assertThat(assigned.getCreated()).isEqualTo(reactivated.getCreated());
        assertThat(assigned.isRetired()).isFalse();
        assertThat(assigned.isPseudonymized()).as("an owner ends the pseudonymization").isFalse();
        assertThat(assigned.isOwnedBy(NEW_OWNER)).isTrue();
    }

    @Test
    void newObjectsHaveNoVersionAndTheChangesKeepIt() {
        assertThat(Operative.newFor(OWNER, CREATED).getVersion()).isNull();
        assertThat(Faction.newFor("syn-faction", "Syn", null, Faction.DEFAULT_COSM, Faction.DEFAULT_COSM_ID, null,
                CREATED).getVersion()).isNull();

        Operative operative = Operative.newFor(OWNER, CREATED).toBuilder().version(7).build();
        assertThat(operative.retire(LATER).getVersion()).isEqualTo(7);
        assertThat(operative.retire(LATER).reactivate(LATER).getVersion()).isEqualTo(7);
        assertThat(operative.pseudonymize(LATER).getVersion()).isEqualTo(7);

        Faction faction = Faction.newFor("syn-faction", "Syn", null, Faction.DEFAULT_COSM, Faction.DEFAULT_COSM_ID,
                null, CREATED).toBuilder().version(3).build();
        assertThat(faction.withDetails("Renamed", "text", null, LATER).getVersion()).isEqualTo(3);
        assertThat(faction.delete(LATER).getVersion()).isEqualTo(3);
    }
}
