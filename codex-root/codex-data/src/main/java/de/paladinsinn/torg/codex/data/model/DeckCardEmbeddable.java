/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One card row of a {@link Deck} (ADR-032).
 */
@Embeddable
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
public class DeckCardEmbeddable {

    /** Printed card code, original case (e.g. {@code "01"}, {@code "IE-AY01"}). */
    @Column(name = "card_code", length = 32, nullable = false)
    private String cardCode;

    /** Codex id of the publication this card comes from. */
    @Column(name = "publication_codex_id", length = 255, nullable = false)
    private String publicationCodexId;

    /** Deck-wide sort position. */
    @Column(name = "card_order", nullable = false)
    private int cardOrder;
}
