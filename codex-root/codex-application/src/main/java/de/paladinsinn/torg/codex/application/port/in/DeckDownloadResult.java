/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import java.util.SortedSet;

/**
 * Outcome of {@link DeckDownloadQuery#prepare} (ADR-032). The ownership decision is fully resolved
 * -- and, for {@link Ready}, every referenced asset verified to exist -- before this result is
 * returned, so the controller can choose {@code 404}/{@code 403}/stream without ever starting to
 * write a response body it might have to abandon.
 */
public sealed interface DeckDownloadResult permits DeckDownloadResult.Absent,
        DeckDownloadResult.Denied, DeckDownloadResult.Ready {

    /** Unknown deck slug or id. */
    record Absent() implements DeckDownloadResult {
    }

    /**
     * The deck exists but the caller owns none of its source publications.
     *
     * @param requiredProducts the sorted source publications that would unlock the deck
     */
    record Denied(SortedSet<String> requiredProducts) implements DeckDownloadResult {
    }

    /**
     * The archive is ready to stream.
     *
     * @param plan the fully-resolved archive plan
     */
    record Ready(DeckArchivePlan plan) implements DeckDownloadResult {
    }
}
