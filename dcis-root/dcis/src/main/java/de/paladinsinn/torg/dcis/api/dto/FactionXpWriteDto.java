/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import org.jspecify.annotations.Nullable;

/**
 * A direct change of the XP balance of a faction (ADR-062).
 *
 * @param balance      the new balance, from {@code 0} to {@code 10000000}.
 * @param expectedBalance the balance that the caller read; mandatory. Another stored balance is refused.
 * @param historyEntry the text of the history entry; {@code null} or blank for the default text.
 */
public record FactionXpWriteDto(
        @Nullable Integer balance,
        @Nullable Integer expectedBalance,
        @Nullable String historyEntry
) {
}
