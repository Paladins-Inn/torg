/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The writable fields of an arbitration. A new arbitration takes name, subject, claim, and history entry; the use case
 * derives the parties from the subject, so {@code parties} is ignored. A change takes name, claim, parties, and
 * history entry; the subject is ignored.
 *
 * @param name         the name.
 * @param subject      what the arbitration is about; only at creation.
 * @param claim        the statement of claim.
 * @param parties      the parties; they replace the stored parties; only at a change, where absent keeps them.
 * @param historyEntry the text of the history entry; absent or blank for the default text (ADR-053).
 */
public record ArbitrationWriteDto(
        @Nullable String name,
        @Nullable ArbitrationSubjectDto subject,
        @Nullable String claim,
        @Nullable List<ArbitrationPartyDto> parties,
        @Nullable String historyEntry
) {
}
