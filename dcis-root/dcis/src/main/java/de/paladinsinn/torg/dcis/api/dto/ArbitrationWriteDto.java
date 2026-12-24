/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.List;

/**
 * The writable fields of an arbitration. A new arbitration takes name, subject, claim, and history entry; the use case
 * derives the parties from the subject, so {@code parties} is ignored. A change takes name, claim, parties, version, and
 * history entry; the subject is ignored.
 *
 * @param version      the version that the caller read; {@code null} skips the check of concurrent changes. Ignored at
 *                     creation.
 * @param name         the name.
 * @param subject      what the arbitration is about; only at creation.
 * @param claim        the statement of claim.
 * @param parties      the parties; they replace the stored parties; only at a change, where absent keeps them.
 * @param historyEntry the text of the history entry; absent or blank for the default text (ADR-053).
 */
public record ArbitrationWriteDto(
        Integer version,
        String name,
        ArbitrationSubjectDto subject,
        String claim,
        List<ArbitrationPartyDto> parties,
        String historyEntry
) {
}
