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

class DebriefTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T10:15:30Z"), ZoneOffset.UTC);
    private static final Clock LATER = Clock.fixed(Instant.parse("2026-12-22T08:00:00Z"), ZoneOffset.UTC);
    private static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);
    private static final UUID BRIEFING = UUID.fromString("30000000-0000-4000-8000-000000000001");
    private static final UUID ALPHA = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID BRAVO = UUID.fromString("00000000-0000-4000-8000-000000000002");

    static OperativeDebrief entry(final UUID operative, final DebriefSuccess success) {
        return OperativeDebrief.builder().operative(operative).description("Synthetic performance.").success(success)
                .build();
    }

    static Debrief draft() {
        return Debrief.builder()
                .success(DebriefSuccess.GOOD)
                .description("Synthetic outcome.")
                .operativeDebrief(entry(ALPHA, DebriefSuccess.OUTSTANDING))
                .build();
    }

    @Test
    void asNewForGivesAFreshIdTheBriefingAndTheCreationTime() {
        Debrief stored = draft().toBuilder().id(UUID.randomUUID()).version(2).briefing(UUID.randomUUID())
                .deleted(NOW).build();

        Debrief created = stored.asNewFor(BRIEFING, LATER);

        assertThat(created.getId()).isNotNull().isNotEqualTo(stored.getId());
        assertThat(created.getVersion()).isNull();
        assertThat(created.getBriefing()).isEqualTo(BRIEFING);
        assertThat(created.getCreated()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(created.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(created.isDeleted()).isFalse();
        assertThat(created.getSuccess()).isEqualTo(DebriefSuccess.GOOD);
        assertThat(created.getTeam()).containsExactly(entry(ALPHA, DebriefSuccess.OUTSTANDING));
        assertThat(created.toString()).contains("GOOD");
    }

    @Test
    void detailsChangeSuccessDescriptionAndTeamOnly() {
        Debrief stored = draft().asNewFor(BRIEFING, CLOCK).toBuilder().version(1).build();
        Debrief changes = Debrief.builder().id(UUID.randomUUID()).briefing(UUID.randomUUID())
                .success(DebriefSuccess.SUCCESS).description("Changed.")
                .operativeDebrief(entry(BRAVO, DebriefSuccess.SUCCESS)).build();

        Debrief changed = stored.withDetailsOf(changes, LATER);

        assertThat(changed.getId()).isEqualTo(stored.getId());
        assertThat(changed.getVersion()).isEqualTo(1);
        assertThat(changed.getBriefing()).isEqualTo(BRIEFING);
        assertThat(changed.getSuccess()).isEqualTo(DebriefSuccess.SUCCESS);
        assertThat(changed.getDescription()).isEqualTo("Changed.");
        assertThat(changed.getTeam()).extracting(OperativeDebrief::getOperative).containsExactly(BRAVO);
        assertThat(changed.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(changed).isEqualTo(stored).hasSameHashCodeAs(stored);
    }

    @Test
    void theDebriefOfAnOperativeIsFoundByItsId() {
        Debrief debrief = draft();

        assertThat(debrief.of(ALPHA)).map(OperativeDebrief::getSuccess).contains(DebriefSuccess.OUTSTANDING);
        assertThat(debrief.of(BRAVO)).isEmpty();
        assertThat(entry(ALPHA, DebriefSuccess.SUCCESS)).isEqualTo(entry(ALPHA, DebriefSuccess.GOOD))
                .hasSameHashCodeAs(entry(ALPHA, DebriefSuccess.GOOD))
                .isNotEqualTo(entry(BRAVO, DebriefSuccess.SUCCESS));
        assertThat(entry(ALPHA, DebriefSuccess.SUCCESS).toString()).contains("SUCCESS");
        assertThat(entry(ALPHA, DebriefSuccess.SUCCESS).toBuilder().description("x").build().getDescription())
                .isEqualTo("x");
    }

    @Test
    void deleteAndRestoreChangeOnlyTheLifecycle() {
        Debrief stored = draft().asNewFor(BRIEFING, CLOCK);

        Debrief deleted = stored.delete(LATER);
        Debrief restored = deleted.restore(CLOCK);

        assertThat(deleted.isDeleted()).isTrue();
        assertThat(deleted.getDeleted()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(restored.isDeleted()).isFalse();
        assertThat(restored.getModified()).isEqualTo(NOW);
        assertThat(DebriefSuccess.valueOf("OUTSTANDING")).isEqualTo(DebriefSuccess.OUTSTANDING);
    }
}
