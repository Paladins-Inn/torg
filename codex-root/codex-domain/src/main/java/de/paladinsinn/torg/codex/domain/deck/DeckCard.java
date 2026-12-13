/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.deck;

import java.util.Locale;
import java.util.Objects;

/**
 * One printed card within a {@link Deck} (ADR-032).
 *
 * @param code                 the printed card code, original case (e.g. {@code "01"},
 *                             {@code "01-A"}, {@code "IE-AY01"})
 * @param publicationCodexId   the codex id of the publication this card comes from
 * @param order                the sort position within the deck
 */
public record DeckCard(String code, String publicationCodexId, int order) {

    public DeckCard {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(publicationCodexId, "publicationCodexId");
    }

    /**
     * Returns the lowercased card code used to look up the card's asset file, independent of the
     * current platform default locale (a dotted uppercase I must not turn into a dotless i).
     *
     * @return the lowercased asset file base name, without extension
     */
    public String assetFileName() {
        return code.toLowerCase(Locale.ROOT);
    }
}
