/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * An arbitration with parties and arbitration-blocklist (ADR-060). All timestamps are UTC.
 *
 * @param id              the id.
 * @param version         the stored version; a change sends it back.
 * @param name            the name.
 * @param subject         what the arbitration is about.
 * @param claim           the statement of claim.
 * @param judgment        the judgment; only for concluded arbitrations.
 * @param judge           the user profile of the preceding judge, if one is assigned.
 * @param judgeName       the name of the preceding judge, if known.
 * @param judgeAssignedAt when the current judge was assigned.
 * @param startedBy       the user profile that started the arbitration.
 * @param startedByName   the name of that user profile, if known.
 * @param concluded       whether the arbitration has a judgment.
 * @param parties         the parties, sorted by profile id.
 * @param blocklist       the arbitration-blocklist, sorted.
 * @param created         when the arbitration was started.
 * @param modified        when the arbitration was changed last.
 * @param deleted         whether the arbitration is deleted.
 * @param deletedAt       when the arbitration was deleted; only for deleted arbitrations.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ArbitrationDetailDto(
        UUID id,
        Integer version,
        String name,
        ArbitrationSubjectDto subject,
        String claim,
        String judgment,
        UUID judge,
        String judgeName,
        Instant judgeAssignedAt,
        UUID startedBy,
        String startedByName,
        boolean concluded,
        List<ArbitrationPartyDto> parties,
        List<ArbitrationBlockDto> blocklist,
        Instant created,
        Instant modified,
        boolean deleted,
        Instant deletedAt
) {
}
