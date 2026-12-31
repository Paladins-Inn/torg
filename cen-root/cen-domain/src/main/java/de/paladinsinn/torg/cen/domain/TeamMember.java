/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * A member of the team of a debrief or report in the copy of Core Earth News (ADR-065): an operative with its personal
 * debrief. Core Earth News stores a member only while the handler of the operative consents to its naming (ADR-041).
 *
 * @param operative   the DCIS id of the operative.
 * @param description the personal debrief, or {@code null}.
 * @param outcome     the personal outcome, for example {@code GOOD}, or {@code null}.
 */
public record TeamMember(UUID operative, String description, String outcome) {
    /**
     * Checks the operative.
     *
     * @param operative   the DCIS id of the operative.
     * @param description the personal debrief, or {@code null}.
     * @param outcome     the personal outcome, or {@code null}.
     */
    public TeamMember {
        Objects.requireNonNull(operative, "operative");
    }

    /**
     * @return the key of the copy of the operative.
     */
    public SourceRef ref() {
        return new SourceRef(SourceKind.OPERATIVE, operative);
    }
}
