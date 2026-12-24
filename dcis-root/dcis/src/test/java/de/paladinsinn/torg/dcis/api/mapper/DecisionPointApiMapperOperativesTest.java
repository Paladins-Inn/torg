/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.dcis.api.dto.OutcomeOperativePageDto;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeOperative;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeRow;
import de.paladinsinn.torg.dcis.application.port.in.OutcomeSource;
import de.paladinsinn.torg.dcis.domain.model.CampaignOutcome;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The operatives of an evaluation: an operative without a written level has no success slug (ADR-062).
 */
class DecisionPointApiMapperOperativesTest {
    @Test
    void theSuccessOfAnOperativeIsItsSlugOrMissing() {
        OutcomeRow row = new OutcomeRow(OutcomeSource.REPORT, UUID.randomUUID(), UUID.randomUUID(), null, "SYN R",
                "syn-faction", OffsetDateTime.of(2099, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC), CampaignOutcome.GOOD);
        OutcomeOperative written = new OutcomeOperative(UUID.randomUUID(), "SYN A", "syn-faction",
                CampaignOutcome.GOOD, row);
        OutcomeOperative missing = new OutcomeOperative(UUID.randomUUID(), "SYN B", "syn-faction", null, row);

        OutcomeOperativePageDto page = new DecisionPointApiMapperImpl()
                .toOperativePage(new Page<>(List.of(written, missing), 0, 10, 2));

        assertThat(page.content()).extracting("success").containsExactly("good", null);
        assertThat(page.totalElements()).isEqualTo(2);
    }
}
