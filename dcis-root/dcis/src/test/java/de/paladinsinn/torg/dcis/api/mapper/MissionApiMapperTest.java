/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.dcis.api.dto.MissionDetailDto;
import de.paladinsinn.torg.dcis.api.dto.MissionPageDto;
import de.paladinsinn.torg.dcis.api.dto.MissionSummaryDto;
import de.paladinsinn.torg.dcis.api.dto.MissionWriteDto;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.InvalidMissionException;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.Period;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The mapping of missions to the DTOs of the REST API: timestamps in UTC, the period as ISO 8601 text, sorted faction
 * slugs, the title image with the context path, and the fields of a body that keep their value when absent.
 */
class MissionApiMapperTest {
    private static final UUID ID = UUID.fromString("30000000-0000-4000-8000-0000000000b1");
    private static final OffsetDateTime START = OffsetDateTime.parse("2027-01-15T19:00:00+01:00");

    private final MissionApiMapper mapper = new MissionApiMapperImpl();

    private static Mission mission() {
        return Mission.builder().id(ID).version(2).name("SYN Mission").description("Synthetic.")
                .faction("zeta-faction").faction("alpha-faction").start(START).period(Period.ofMonths(3))
                .published(true).driveThruUrl("https://example.invalid/m").successCriteria("One")
                .goodSuccessCriteria("Two").outstandingSuccessCriteria("Three").imageUrl("/images/" + ID)
                .created(START).modified(START.plusHours(1)).build();
    }

    @Test
    void theDetailIsInUtcWithSortedFactionsAndTheContextPath() {
        MissionDetailDto detail = mapper.toDetail(mission(), "/ctx");

        assertThat(detail.id()).isEqualTo(ID);
        assertThat(detail.version()).isEqualTo(2);
        assertThat(detail.factions()).containsExactly("alpha-faction", "zeta-faction");
        assertThat(detail.start()).isEqualTo(Instant.parse("2027-01-15T18:00:00Z"));
        assertThat(detail.end()).isEqualTo(Instant.parse("2027-04-15T18:00:00Z"));
        assertThat(detail.period()).isEqualTo("P3M");
        assertThat(detail.created()).isEqualTo(Instant.parse("2027-01-15T18:00:00Z"));
        assertThat(detail.modified()).isEqualTo(Instant.parse("2027-01-15T19:00:00Z"));
        assertThat(detail.imageUrl()).isEqualTo("/ctx/images/" + ID);
        assertThat(detail.driveThruUrl()).isEqualTo("https://example.invalid/m");
        assertThat(detail.successCriteria()).isEqualTo("One");
        assertThat(detail.goodSuccessCriteria()).isEqualTo("Two");
        assertThat(detail.outstandingSuccessCriteria()).isEqualTo("Three");
        assertThat(detail.published()).isTrue();
        assertThat(detail.deleted()).isFalse();
        assertThat(detail.deletedAt()).isNull();
    }

    @Test
    void aDeletedMissionWithoutStartAndPeriodHasNoEnd() {
        Mission deleted = mission().toBuilder().start(null).period(null).imageUrl(null)
                .deleted(OffsetDateTime.parse("2027-02-01T12:00:00+02:00")).build();

        MissionSummaryDto summary = mapper.toSummary(deleted, "");
        assertThat(summary.start()).isNull();
        assertThat(summary.end()).isNull();
        assertThat(summary.period()).isNull();
        assertThat(summary.imageUrl()).isNull();
        assertThat(summary.deleted()).isTrue();
        assertThat(summary.deletedAt()).isEqualTo(Instant.parse("2027-02-01T10:00:00Z"));
        assertThat(mapper.toDetail(deleted, "").deletedAt()).isEqualTo(Instant.parse("2027-02-01T10:00:00Z"));
    }

    @Test
    void aPageKeepsItsNumbers() {
        MissionPageDto page = mapper.toPage(new Page<>(List.of(mission()), 2, 5, 11), "");

        assertThat(page.content()).extracting(MissionSummaryDto::id).containsExactly(ID);
        assertThat(page.page()).isEqualTo(2);
        assertThat(page.size()).isEqualTo(5);
        assertThat(page.totalElements()).isEqualTo(11);
        assertThat(page.totalPages()).isEqualTo(3);
    }

    @Test
    void aFullBodyReplacesEveryFieldAndStoresTheStartInUtc() {
        MissionWriteDto body = new MissionWriteDto(7, "New", "New text.", List.of("beta-faction"),
                OffsetDateTime.parse("2027-03-01T10:00:00-05:00"), " P6W ", false, null, "A", "B", "C",
                "/ctx/images/" + ID, "entry", null);

        Mission applied = mapper.apply(body, mission(), "/ctx");

        assertThat(applied.getId()).isEqualTo(ID);
        assertThat(applied.getVersion()).isEqualTo(7);
        assertThat(applied.getName()).isEqualTo("New");
        assertThat(applied.getDescription()).isEqualTo("New text.");
        assertThat(applied.getFactions()).containsExactly("beta-faction");
        assertThat(applied.getStart()).isEqualTo(OffsetDateTime.parse("2027-03-01T15:00:00Z"));
        assertThat(applied.getStart().getOffset().getTotalSeconds()).isZero();
        assertThat(applied.getPeriod()).isEqualTo(Period.ofWeeks(6));
        assertThat(applied.isPublished()).isFalse();
        assertThat(applied.getDriveThruUrl()).isNull();
        assertThat(applied.getSuccessCriteria()).isEqualTo("A");
        assertThat(applied.getGoodSuccessCriteria()).isEqualTo("B");
        assertThat(applied.getOutstandingSuccessCriteria()).isEqualTo("C");
        assertThat(applied.getImageUrl()).isEqualTo("/images/" + ID);
    }

    @Test
    void absentOptionalFieldsKeepTheirValueAndABadPeriodIsAViolation() {
        MissionWriteDto minimal = new MissionWriteDto(null, "Only a name", null, null, null, null, null, null, null,
                null, null, null, null, null);

        Mission applied = mapper.apply(minimal, mission(), "");
        assertThat(applied.getVersion()).isNull();
        assertThat(applied.getFactions()).containsExactlyInAnyOrder("alpha-faction", "zeta-faction");
        assertThat(applied.getStart()).isEqualTo(START);
        assertThat(applied.getPeriod()).isEqualTo(Period.ofMonths(3));
        assertThat(applied.isPublished()).isTrue();
        assertThat(applied.getDescription()).isNull();

        MissionWriteDto bad = new MissionWriteDto(null, "X", null, null, null, "soon", null, null, null, null, null,
                null, null, null);
        assertThatThrownBy(() -> mapper.apply(bad, mission(), ""))
                .isInstanceOfSatisfying(InvalidMissionException.class, exception ->
                        assertThat(exception.violationCodes()).containsExactly(
                                Violation.of("period", Violation.PERIOD)));
    }
}
