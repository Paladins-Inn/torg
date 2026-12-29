/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.dcis.api.dto.BriefingPageDto;
import de.paladinsinn.torg.dcis.api.dto.BriefingSummaryDto;
import de.paladinsinn.torg.dcis.api.dto.ReportPageDto;
import de.paladinsinn.torg.dcis.api.dto.ReportSummaryDto;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.Activity;
import de.paladinsinn.torg.dcis.application.port.in.ActivityType;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The briefings and reports of a commander as DTOs of the user profile resource.
 */
class UserProfileActivityApiMapperTest {
    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 1, 10, 30, 0, 0, ZoneOffset.UTC);

    private final UserProfileActivityApiMapper mapper = new UserProfileActivityApiMapperImpl();

    @Test
    void aBriefingKeepsMissionLocationAndDeletionTime() {
        UUID id = UUID.randomUUID();
        Activity activity = new Activity(ActivityType.BRIEFING, id, "SYN Mission", "delphi-council", NOW,
                "SYN location", null, false, null, NOW, null);

        BriefingSummaryDto dto = mapper.toBriefing(activity);

        assertThat(dto).isEqualTo(new BriefingSummaryDto(id, "SYN Mission", "delphi-council", NOW, "SYN location",
                NOW, null));
    }

    @Test
    void aReportKeepsNameAndSuccess() {
        UUID id = UUID.randomUUID();
        Activity activity = new Activity(ActivityType.REPORT, id, "SYN Report", "delphi-council", NOW, null, null,
                false, "GOOD", null, null);

        ReportSummaryDto dto = mapper.toReport(activity);

        assertThat(dto).isEqualTo(new ReportSummaryDto(id, "SYN Report", "delphi-council", NOW, "GOOD", null, null));
    }

    @Test
    void thePagesCarryTheirPaging() {
        Activity briefing = new Activity(ActivityType.BRIEFING, UUID.randomUUID(), "SYN Mission", "f", NOW, null,
                null, false, null, null, null);
        Activity report = new Activity(ActivityType.REPORT, UUID.randomUUID(), "SYN Report", "f", NOW, null, null,
                false, null, null, null);

        BriefingPageDto briefings = mapper.toBriefingPage(new Page<>(List.of(briefing), 1, 1, 3));
        ReportPageDto reports = mapper.toReportPage(new Page<>(List.of(report), 0, 5, 1));

        assertThat(briefings.content()).hasSize(1);
        assertThat(briefings.page()).isEqualTo(1);
        assertThat(briefings.totalPages()).isEqualTo(3);
        assertThat(briefings.totalElements()).isEqualTo(3);
        assertThat(reports.content()).hasSize(1);
        assertThat(reports.size()).isEqualTo(5);
        assertThat(reports.totalPages()).isEqualTo(1);
    }
}
