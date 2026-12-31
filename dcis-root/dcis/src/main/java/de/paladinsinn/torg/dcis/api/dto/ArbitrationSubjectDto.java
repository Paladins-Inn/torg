/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubjectType;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * What an arbitration is about (ADR-060).
 *
 * @param type   the type of the subject.
 * @param id     the id of the subject: debrief, report, or the arbitration whose judge or blocklist entry is
 *               challenged.
 * @param first  one user profile of the challenged blocklist entry; only for {@code BLOCKLIST_ENTRY}.
 * @param second the other user profile of the challenged blocklist entry; only for {@code BLOCKLIST_ENTRY}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ArbitrationSubjectDto(
        @Nullable ArbitrationSubjectType type,
        @Nullable UUID id,
        @Nullable UUID first,
        @Nullable UUID second
) {
}
