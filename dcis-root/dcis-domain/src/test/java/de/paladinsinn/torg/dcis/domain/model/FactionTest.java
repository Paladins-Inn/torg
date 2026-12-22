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

class FactionTest {
    private static final UUID TH = UUID.fromString("59e13c3d-c815-4c40-af50-8b788ecb43ff");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T10:15:30Z"), ZoneOffset.UTC);
    private static final Clock LATER = Clock.fixed(Instant.parse("2026-12-22T08:00:00Z"), ZoneOffset.UTC);
    private static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);

    @Test
    void newFactionHasAnIdAndTheCreationTime() {
        Faction faction = Faction.newFor("syn-faction", "SYN Faction", "Synthetic faction.", "tharkold", TH, "SYN System", CLOCK);

        assertThat(faction.getId()).isNotNull();
        assertThat(faction.getSlug()).isEqualTo("syn-faction");
        assertThat(faction.getName()).isEqualTo("SYN Faction");
        assertThat(faction.getDescription()).isEqualTo("Synthetic faction.");
        assertThat(faction.getCosm()).isEqualTo("tharkold");
        assertThat(faction.getCosmId()).isEqualTo(TH);
        assertThat(faction.getSystemName()).isEqualTo("SYN System");
        assertThat(faction.getCreated()).isEqualTo(NOW);
        assertThat(faction.getModified()).isEqualTo(NOW);
        assertThat(faction.getDeleted()).isNull();
        assertThat(faction.isDeleted()).isFalse();
    }

    @Test
    void newFactionsGetDifferentIds() {
        assertThat(Faction.newFor("syn-a", "A", null, "core-earth", Faction.DEFAULT_COSM_ID, null, CLOCK).getId())
                .isNotEqualTo(Faction.newFor("syn-a", "A", null, "core-earth", Faction.DEFAULT_COSM_ID, null, CLOCK).getId());
    }

    @Test
    void detailsChangeNameDescriptionAndSystemNameButNeverSlugAndCosm() {
        Faction faction = Faction.newFor("syn-faction", "SYN Faction", "Old text.", "tharkold", TH, null, CLOCK);

        Faction changed = faction.withDetails("SYN Renamed", "New text.", "New System", LATER);

        assertThat(changed.getId()).isEqualTo(faction.getId());
        assertThat(changed.getSlug()).isEqualTo("syn-faction");
        assertThat(changed.getCosm()).isEqualTo("tharkold");
        assertThat(changed.getCosmId()).isEqualTo(TH);
        assertThat(changed.getSystemName()).isEqualTo("New System");
        assertThat(changed.getName()).isEqualTo("SYN Renamed");
        assertThat(changed.getDescription()).isEqualTo("New text.");
        assertThat(changed.getCreated()).isEqualTo(NOW);
        assertThat(changed.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(changed.isDeleted()).isFalse();
        assertThat(faction.getName()).as("the original stays unchanged").isEqualTo("SYN Faction");
    }

    @Test
    void deleteSetsTheDeletionTime() {
        Faction faction = Faction.newFor("syn-faction", "SYN Faction", null, "tharkold", TH, null, CLOCK);

        Faction deleted = faction.delete(LATER);

        assertThat(deleted.isDeleted()).isTrue();
        assertThat(deleted.getDeleted()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(deleted.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(deleted.getSlug()).isEqualTo("syn-faction");
        assertThat(faction.isDeleted()).as("the original stays unchanged").isFalse();
    }

    @Test
    void equalityUsesTheIdOnly() {
        UUID id = UUID.randomUUID();
        Faction one = Faction.builder().id(id).slug("syn-a").name("A").build();
        Faction other = Faction.builder().id(id).slug("syn-b").name("B").build();

        assertThat(one).isEqualTo(other).hasSameHashCodeAs(other);
        assertThat(one).isNotEqualTo(Faction.builder().id(UUID.randomUUID()).slug("syn-a").build());
        assertThat(one.toString()).contains("syn-a").contains(id.toString());
    }

    @Test
    void aBlankSystemNameIsNoSystemNameAndTheDefaultApplies() {
        Faction blank = Faction.newFor("syn-a", "A", null, "core-earth", Faction.DEFAULT_COSM_ID, "  ", CLOCK);
        Faction none = Faction.newFor("syn-a", "A", null, "core-earth", Faction.DEFAULT_COSM_ID, null, CLOCK);
        Faction set = none.withDetails("A", null, "Own System", CLOCK);

        assertThat(blank.getSystemName()).isNull();
        assertThat(blank.displaySystemName("DCIS")).isEqualTo("DCIS");
        assertThat(none.displaySystemName("DCIS")).isEqualTo("DCIS");
        assertThat(Faction.builder().systemName(" ").build().displaySystemName("DCIS")).isEqualTo("DCIS");
        assertThat(set.displaySystemName("DCIS")).isEqualTo("Own System");
        assertThat(set.withDetails("A", null, "", CLOCK).getSystemName()).isNull();
    }
}
