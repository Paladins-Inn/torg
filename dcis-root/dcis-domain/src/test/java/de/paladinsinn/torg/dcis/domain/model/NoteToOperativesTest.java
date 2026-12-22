/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class NoteToOperativesTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T10:15:30Z"), ZoneOffset.UTC);
    private static final Clock LATER = Clock.fixed(Instant.parse("2026-12-22T08:00:00Z"), ZoneOffset.UTC);
    private static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);

    static NoteToOperatives draft() {
        return NoteToOperatives.builder()
                .name("SYN Rumour")
                .faction("syn-faction")
                .description("Synthetic rumour.")
                .internalNote("Synthetic internal note.")
                .publishDate(NOW)
                .start(NOW)
                .build();
    }

    @Test
    void aDraftHasTheDefaultPeriod() {
        NoteToOperatives draft = draft();

        assertThat(draft.getPeriod()).isEqualTo(Period.ofMonths(1)).isEqualTo(NoteToOperatives.DEFAULT_PERIOD);
        assertThat(draft.getEnd()).isEqualTo(NOW.plusMonths(1));
        assertThat(draft.toString()).contains("SYN Rumour");
        assertThat(draft.toBuilder().start(null).build().getEnd()).isNull();
        assertThat(draft.toBuilder().period(null).build().getEnd()).isNull();
    }

    @Test
    void asNewGivesAFreshIdNoVersionAndTheCreationTime() {
        NoteToOperatives stored = draft().toBuilder().id(UUID.randomUUID()).version(2).deleted(NOW).build();

        NoteToOperatives created = stored.asNew(LATER);

        assertThat(created.getId()).isNotNull().isNotEqualTo(stored.getId());
        assertThat(created.getVersion()).isNull();
        assertThat(created.getCreated()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(created.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(created.isDeleted()).isFalse();
    }

    @Test
    void detailsChangeTheEditableDataButNeitherTheFactionsNorTheIdentity() {
        NoteToOperatives stored = draft().asNew(CLOCK).toBuilder().version(3).build();
        NoteToOperatives changes = NoteToOperatives.builder().id(UUID.randomUUID()).version(9).name("SYN Renamed")
                .faction("syn-other").description("Changed.").internalNote(null).publishDate(NOW.plusDays(1))
                .start(NOW.plusDays(2)).period(Period.ofDays(1)).build();

        NoteToOperatives changed = stored.withDetailsOf(changes, LATER);

        assertThat(changed.getId()).isEqualTo(stored.getId());
        assertThat(changed.getVersion()).isEqualTo(3);
        assertThat(changed.getFactions()).containsExactly("syn-faction");
        assertThat(changed.getName()).isEqualTo("SYN Renamed");
        assertThat(changed.getDescription()).isEqualTo("Changed.");
        assertThat(changed.getInternalNote()).isNull();
        assertThat(changed.getPublishDate()).isEqualTo(NOW.plusDays(1));
        assertThat(changed.getStart()).isEqualTo(NOW.plusDays(2));
        assertThat(changed.getPeriod()).isEqualTo(Period.ofDays(1));
        assertThat(changed.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(changed).isEqualTo(stored).hasSameHashCodeAs(stored);
    }

    @Test
    void factionsAreReplacedAsAWhole() {
        NoteToOperatives changed = draft().asNew(CLOCK).withFactions(Set.of("syn-a", "syn-b"), LATER);

        assertThat(changed.getFactions()).containsExactlyInAnyOrder("syn-a", "syn-b");
        assertThat(changed.isAssignedTo("syn-a")).isTrue();
        assertThat(changed.isAssignedTo("syn-faction")).isFalse();
        assertThat(changed.isAssignedTo(null)).isFalse();
        assertThat(changed.getModified()).isEqualTo(OffsetDateTime.now(LATER));
    }

    @Test
    void aNoteIsPublishedFromItsPublishDate() {
        assertThat(draft().isPublished(CLOCK)).isTrue();
        assertThat(draft().isPublished(LATER)).isTrue();
        assertThat(draft().toBuilder().publishDate(NOW.plusSeconds(1)).build().isPublished(CLOCK)).isFalse();
        assertThat(draft().toBuilder().publishDate(null).build().isPublished(CLOCK)).isFalse();
    }

    @Test
    void deleteAndRestoreChangeOnlyTheLifecycle() {
        NoteToOperatives stored = draft().asNew(CLOCK);

        NoteToOperatives deleted = stored.delete(LATER);
        NoteToOperatives restored = deleted.restore(CLOCK);

        assertThat(deleted.isDeleted()).isTrue();
        assertThat(deleted.getDeleted()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(restored.isDeleted()).isFalse();
        assertThat(restored.getModified()).isEqualTo(NOW);
        assertThat(restored.getFactions()).containsExactly("syn-faction");
    }
}
