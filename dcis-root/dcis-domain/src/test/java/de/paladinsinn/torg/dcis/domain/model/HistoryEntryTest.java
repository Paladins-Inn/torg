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
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class HistoryEntryTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T10:15:30Z"), ZoneOffset.UTC);

    @Test
    void newEntriesAreImmutableAndPublicByDefault() {
        UUID owner = UUID.randomUUID();
        UUID creator = UUID.randomUUID();

        HistoryEntry entry = HistoryEntry.of(HistoryOwnerType.OPERATIVE, owner, creator, HistoryType.PRIVATE,
                "Synthetic note", CLOCK);

        assertThat(entry.getId()).isNotNull();
        assertThat(entry.getOwnerType()).isEqualTo(HistoryOwnerType.OPERATIVE);
        assertThat(entry.getOwnerId()).isEqualTo(owner);
        assertThat(entry.getCreator()).isEqualTo(creator);
        assertThat(entry.getCreatorName()).isNull();
        assertThat(entry.getType()).isEqualTo(HistoryType.PRIVATE);
        assertThat(entry.getData()).isEqualTo("Synthetic note");
        assertThat(entry.getCreated()).isEqualTo(OffsetDateTime.now(CLOCK));
        assertThat(entry.getModified()).isEqualTo(entry.getCreated());
        assertThat(entry.getDeleted()).isNull();
        assertThat(HistoryEntry.builder().build().getType()).isEqualTo(HistoryType.PUBLIC);
        // only the pseudonymization of the data object changes an entry later
        OffsetDateTime later = entry.getCreated().plusDays(1);
        assertThat(entry.toBuilder().modified(later).build().getModified()).isEqualTo(later);
    }

    @Test
    void equalityIsBasedOnTheId() {
        HistoryEntry entry = HistoryEntry.builder().data("first").build();

        assertThat(entry)
                .isEqualTo(entry.toBuilder().data("changed").build())
                .isNotEqualTo(HistoryEntry.builder().data("first").build());
        assertThat(entry.toString()).contains(entry.getId().toString()).doesNotContain("first");
    }

    @Test
    void typesHaveSlugs() {
        assertThat(HistoryType.PUBLIC.getSlug()).isEqualTo("public");
        assertThat(HistoryType.fromSlug("secret")).isEqualTo(HistoryType.SECRET);
        assertThatIllegalArgumentException().isThrownBy(() -> HistoryType.fromSlug("SECRET"));
        assertThatIllegalArgumentException().isThrownBy(() -> HistoryType.fromSlug(null));
    }

    @Test
    void everyKindOfDataObjectOwnsAHistory() {
        assertThat(HistoryOwnerType.values()).hasSize(14);
        assertThat(HistoryOwnerType.OPERATIVE.getSlug()).isEqualTo("operative");
        assertThat(HistoryOwnerType.NOTE_TO_OPERATIVE.getSlug()).isEqualTo("note-to-operative");
    }

    @Test
    void aReaderWhoMayNotSeeTheCreatorGetsTheEntryWithoutIt() {
        HistoryEntry entry = HistoryEntry.of(HistoryOwnerType.REPORT, UUID.randomUUID(), UUID.randomUUID(),
                HistoryType.PUBLIC, "Synthetic note", CLOCK).toBuilder().creatorName("Synthetic Creator").build();

        HistoryEntry hidden = entry.withoutCreator();

        assertThat(hidden.getCreator()).isNull();
        assertThat(hidden.getCreatorName()).isNull();
        assertThat(hidden.getData()).isEqualTo("Synthetic note");
        assertThat(hidden).isEqualTo(entry);
        assertThat(entry.getCreatorName()).isEqualTo("Synthetic Creator");
    }
}
