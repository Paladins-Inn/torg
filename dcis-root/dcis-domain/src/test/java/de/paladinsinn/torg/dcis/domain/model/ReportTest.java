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

class ReportTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T10:15:30Z"), ZoneOffset.UTC);
    private static final Clock LATER = Clock.fixed(Instant.parse("2026-12-22T08:00:00Z"), ZoneOffset.UTC);
    private static final OffsetDateTime NOW = OffsetDateTime.now(CLOCK);
    private static final UUID ALPHA = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID BRAVO = UUID.fromString("00000000-0000-4000-8000-000000000002");
    /** The synthetic user profile of the commander. */
    static final UUID COMMANDER = UUID.fromString("90000000-0000-4000-8000-000000000001");
    /** The synthetic user profile of another user. */
    static final UUID SOMEONE = UUID.fromString("90000000-0000-4000-8000-000000000002");

    static Report draft() {
        return Report.builder()
                .name("SYN Report")
                .faction("syn-faction")
                .date(NOW.minusDays(1))
                .success(ReportSuccess.FAILED)
                .build();
    }

    @Test
    void asNewGivesAFreshIdTheCommanderAndAnEmptyTeam() {
        Report stored = draft().toBuilder().id(UUID.randomUUID()).version(3).commander(SOMEONE)
                .member(OperativeReportDebrief.tentative(ALPHA)).deleted(NOW).build();

        Report created = stored.asNew(COMMANDER, LATER);

        assertThat(created.getId()).isNotNull().isNotEqualTo(stored.getId());
        assertThat(created.getVersion()).isNull();
        assertThat(created.getCommander()).isEqualTo(COMMANDER);
        assertThat(created.getTeam()).isEmpty();
        assertThat(created.getCreated()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(created.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(created.isDeleted()).isFalse();
        assertThat(created.getSuccess()).isEqualTo(ReportSuccess.FAILED);
        assertThat(created.toString()).contains("SYN Report");
    }

    @Test
    void detailsChangeNameFactionDateAndSuccessOnly() {
        Report stored = draft().asNew(COMMANDER, CLOCK)
                .withMember(OperativeReportDebrief.tentative(ALPHA), CLOCK).toBuilder().version(1).build();
        UUID note = UUID.randomUUID();
        Report changes = Report.builder().id(UUID.randomUUID()).name("SYN Renamed").commander(SOMEONE)
                .faction("syn-other").note(note).date(NOW).success(ReportSuccess.OUTSTANDING).build();

        Report changed = stored.withDetailsOf(changes, LATER);

        assertThat(changed.getId()).isEqualTo(stored.getId());
        assertThat(changed.getVersion()).isEqualTo(1);
        assertThat(changed.getCommander()).isEqualTo(COMMANDER);
        assertThat(changed.getTeam()).containsExactly(OperativeReportDebrief.tentative(ALPHA));
        assertThat(changed.getName()).isEqualTo("SYN Renamed");
        assertThat(changed.getFaction()).isEqualTo("syn-other");
        assertThat(changed.getNote()).isEqualTo(note);
        assertThat(changed.getDate()).isEqualTo(NOW);
        assertThat(changed.getSuccess()).isEqualTo(ReportSuccess.OUTSTANDING);
        assertThat(changed.getModified()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(changed).isEqualTo(stored).hasSameHashCodeAs(stored);
    }

    @Test
    void theTeamHoldsOneEntryPerOperative() {
        Report report = draft().asNew(COMMANDER, CLOCK)
                .withMember(OperativeReportDebrief.tentative(ALPHA), CLOCK)
                .withMember(OperativeReportDebrief.tentative(BRAVO), CLOCK);

        Report debriefed = report.withMember(OperativeReportDebrief.tentative(ALPHA)
                .withStatus(ParticipationStatus.CONFIRMED).withDebrief("Synthetic.", ReportSuccess.GOOD), LATER);

        assertThat(debriefed.getTeam()).hasSize(2);
        assertThat(debriefed.member(ALPHA)).hasValueSatisfying(member -> {
            assertThat(member.getStatus()).isEqualTo(ParticipationStatus.CONFIRMED);
            assertThat(member.getDescription()).isEqualTo("Synthetic.");
            assertThat(member.getSuccess()).isEqualTo(ReportSuccess.GOOD);
            assertThat(member.toString()).contains("GOOD");
        });
        assertThat(debriefed.member(BRAVO)).map(OperativeReportDebrief::getStatus)
                .contains(ParticipationStatus.TENTATIVE);
        assertThat(debriefed.member(UUID.randomUUID())).isEmpty();
        assertThat(report.member(ALPHA)).as("the original stays unchanged")
                .map(OperativeReportDebrief::getStatus).contains(ParticipationStatus.TENTATIVE);
        assertThat(OperativeReportDebrief.tentative(ALPHA)).isEqualTo(debriefed.member(ALPHA).orElseThrow())
                .hasSameHashCodeAs(debriefed.member(ALPHA).orElseThrow())
                .isNotEqualTo(OperativeReportDebrief.tentative(BRAVO));

        Report removed = debriefed.withoutMember(ALPHA, CLOCK);
        assertThat(removed.getTeam()).extracting(OperativeReportDebrief::getOperative).containsExactly(BRAVO);
        assertThat(removed.getModified()).isEqualTo(NOW);
    }

    @Test
    void onlyTheProfileOfTheCommanderCommands() {
        Report report = draft().asNew(COMMANDER, CLOCK);

        assertThat(report.isCommandedBy(COMMANDER)).isTrue();
        assertThat(report.isCommandedBy(SOMEONE)).isFalse();
        assertThat(report.isCommandedBy(UUID.randomUUID())).isFalse();
        assertThat(report.isCommandedBy(null)).isFalse();
        assertThat(draft().isCommandedBy(null)).as("nobody commands a report of the organisation").isFalse();
        assertThat(draft().isCommandedBy(COMMANDER)).isFalse();
    }

    @Test
    void deleteAndRestoreChangeOnlyTheLifecycle() {
        Report stored = draft().asNew(COMMANDER, CLOCK);

        Report deleted = stored.delete(LATER);
        Report restored = deleted.restore(CLOCK);

        assertThat(deleted.isDeleted()).isTrue();
        assertThat(deleted.getDeleted()).isEqualTo(OffsetDateTime.now(LATER));
        assertThat(restored.isDeleted()).isFalse();
        assertThat(restored.getModified()).isEqualTo(NOW);
        assertThat(ReportSuccess.valueOf("FAILED")).isEqualTo(ReportSuccess.FAILED);
    }
}
