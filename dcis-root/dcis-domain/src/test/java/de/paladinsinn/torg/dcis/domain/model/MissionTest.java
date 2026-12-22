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

class MissionTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T10:15:30Z"), ZoneOffset.UTC);
    private static final Clock LATER = Clock.fixed(Instant.parse("2026-12-22T08:00:00Z"), ZoneOffset.UTC);
    private static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);

    static Mission draft() {
        return Mission.builder()
                .name("SYN Mission")
                .description("Synthetic mission.")
                .faction("syn-faction")
                .start(NOW)
                .successCriteria("Synthetic success.")
                .goodSuccessCriteria("Synthetic good success.")
                .outstandingSuccessCriteria("Synthetic outstanding success.")
                .build();
    }

    @Test
    void aDraftHasTheDefaultPeriodAndIsNotPublished() {
        Mission draft = draft();

        assertThat(draft.getPeriod()).isEqualTo(Period.ofMonths(3)).isEqualTo(Mission.DEFAULT_PERIOD);
        assertThat(draft.isPublished()).isFalse();
        assertThat(draft.getEnd()).isEqualTo(NOW.plusMonths(3));
        assertThat(draft.toString()).contains("SYN Mission").contains("syn-faction");
    }

    @Test
    void asNewGivesAFreshIdNoVersionAndTheCreationTime() {
        Mission stored = draft().toBuilder().id(UUID.randomUUID()).version(4).deleted(NOW).build();

        Mission created = stored.asNew(LATER);

        assertThat(created.getId()).isNotNull().isNotEqualTo(stored.getId());
        assertThat(created.getVersion()).isNull();
        assertThat(created.getCreated()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(created.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(created.isDeleted()).isFalse();
        assertThat(created.getName()).isEqualTo("SYN Mission");
        assertThat(created.getFactions()).containsExactly("syn-faction");
    }

    @Test
    void detailsChangeTheEditableDataButNeitherTheFactionsNorTheIdentity() {
        Mission stored = draft().asNew(CLOCK).toBuilder().version(2).build();
        Mission changes = Mission.builder()
                .id(UUID.randomUUID())
                .version(7)
                .name("SYN Renamed")
                .description("Changed.")
                .faction("syn-other")
                .start(NOW.plusDays(1))
                .period(Period.ofWeeks(2))
                .published(true)
                .driveThruUrl("https://www.drivethrurpg.com/syn")
                .successCriteria("S")
                .goodSuccessCriteria("G")
                .outstandingSuccessCriteria("O")
                .build();

        Mission changed = stored.withDetailsOf(changes, LATER);

        assertThat(changed.getId()).isEqualTo(stored.getId());
        assertThat(changed.getVersion()).isEqualTo(2);
        assertThat(changed.getCreated()).isEqualTo(NOW);
        assertThat(changed.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(changed.getFactions()).containsExactly("syn-faction");
        assertThat(changed.getName()).isEqualTo("SYN Renamed");
        assertThat(changed.getDescription()).isEqualTo("Changed.");
        assertThat(changed.getStart()).isEqualTo(NOW.plusDays(1));
        assertThat(changed.getPeriod()).isEqualTo(Period.ofDays(14));
        assertThat(changed.isPublished()).isTrue();
        assertThat(changed.getDriveThruUrl()).isEqualTo("https://www.drivethrurpg.com/syn");
        assertThat(changed.getSuccessCriteria()).isEqualTo("S");
        assertThat(changed.getGoodSuccessCriteria()).isEqualTo("G");
        assertThat(changed.getOutstandingSuccessCriteria()).isEqualTo("O");
        assertThat(changed).isEqualTo(stored).hasSameHashCodeAs(stored);
    }

    @Test
    void factionsAreReplacedAsAWhole() {
        Mission stored = draft().asNew(CLOCK);

        Mission changed = stored.withFactions(Set.of("syn-a", "syn-b"), LATER);

        assertThat(changed.getFactions()).containsExactlyInAnyOrder("syn-a", "syn-b");
        assertThat(changed.isAssignedTo("syn-a")).isTrue();
        assertThat(changed.isAssignedTo("syn-faction")).isFalse();
        assertThat(changed.isAssignedTo(null)).isFalse();
        assertThat(changed.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(stored.getFactions()).as("the original stays unchanged").containsExactly("syn-faction");
    }

    @Test
    void theEndIsMissingWithoutStartOrPeriod() {
        assertThat(draft().toBuilder().start(null).build().getEnd()).isNull();
        assertThat(draft().toBuilder().period(null).build().getEnd()).isNull();
    }

    @Test
    void deleteAndRestoreChangeOnlyTheLifecycle() {
        Mission stored = draft().asNew(CLOCK);

        Mission deleted = stored.delete(LATER);
        Mission restored = deleted.restore(CLOCK);

        assertThat(deleted.isDeleted()).isTrue();
        assertThat(deleted.getDeleted()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(deleted.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(restored.isDeleted()).isFalse();
        assertThat(restored.getModified()).isEqualTo(NOW);
        assertThat(restored.getName()).isEqualTo("SYN Mission");
    }
}
