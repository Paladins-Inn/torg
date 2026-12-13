/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

/**
 * Driving port for preparing an on-the-fly deck archive download (ADR-032).
 */
public interface DeckDownloadQuery {

    /**
     * Resolves the deck, decides ownership, and -- when granted -- builds and pre-flights the
     * archive plan, all before any byte of a response may be written.
     *
     * @param slugOrId the deck's slug or UUID
     * @param format   the requested archive flavor
     * @return the outcome
     */
    DeckDownloadResult prepare(String slugOrId, DeckArchiveFormat format);
}
