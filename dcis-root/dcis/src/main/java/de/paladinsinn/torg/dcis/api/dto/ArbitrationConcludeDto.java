/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * The judgment of an arbitration.
 *
 * @param judgment     the judgment; mandatory.
 * @param expected     the claim, the parties, and the judgment that the caller read; another stored state is refused.
 * @param historyEntry the text of the history entry; absent or blank for the default text (ADR-053).
 */
public record ArbitrationConcludeDto(
        @Nullable String judgment,
        @Nullable Expected expected,
        @Nullable String historyEntry
) {
    /**
     * What the caller read of the arbitration before the judgment.
     *
     * @param claim    the statement of claim.
     * @param parties  the user profiles of the parties.
     * @param judgment the present judgment; {@code null} for an open arbitration.
     */
    public record Expected(@Nullable String claim, @Nullable List<UUID> parties, @Nullable String judgment) {
    }
}
