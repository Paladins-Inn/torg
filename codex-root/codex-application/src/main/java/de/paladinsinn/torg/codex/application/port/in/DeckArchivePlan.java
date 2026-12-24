/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import java.util.List;

/**
 * A fully-resolved, already-ownership-filtered plan for one deck archive download (ADR-032).
 * Produced by {@link DeckDownloadQuery#prepare} only after every planned entry has been verified
 * to exist, so the assembler that writes it never has to abort a response mid-stream for a missing
 * asset.
 *
 * @param deckSlug         the deck's slug
 * @param format           the requested archive flavor
 * @param downloadFileName the {@code Content-Disposition} file name
 * @param entries          the image entries, in the final order they will be written
 * @param manifestEntryName the manifest entry's name ({@code "README.txt"} or {@code "deck.yaml"})
 * @param manifestText     the manifest entry's content
 */
public record DeckArchivePlan(
        String deckSlug,
        DeckArchiveFormat format,
        String downloadFileName,
        List<PlannedEntry> entries,
        String manifestEntryName,
        String manifestText) {

    public DeckArchivePlan {
        entries = List.copyOf(entries);
    }

    /**
     * One image entry of the archive.
     *
     * @param entryName     the final zip entry name
     * @param assetPath the source asset path relative to the asset root (ADR-046)
     */
    public record PlannedEntry(String entryName, String assetPath) {
    }
}
