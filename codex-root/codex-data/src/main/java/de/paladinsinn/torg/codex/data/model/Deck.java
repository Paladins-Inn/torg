/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A physical card deck (ADR-032).
 *
 * <p>Deliberately does not extend {@code TorgEntity}: a deck carries no censored prose and no
 * clearance level, and is not editorially authored, so {@code TorgEntity}'s
 * {@code editorial_revision}/{@code clearance_level}/{@code slug_seed} columns would be dead
 * weight (also kept out of {@code EditorialSchemaIT}'s per-table column counts, which must stay at
 * the 17 editorially-managed catalog tables).
 */
@Entity
@Table(name = "torg_deck")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
public class Deck {

    @Id
    private UUID id;

    @Column(name = "slug", length = 128, nullable = false, unique = true)
    private String slug;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "deck_type", length = 32, nullable = false)
    private String deckType;

    @Column(name = "cosm_slug", length = 128, nullable = false)
    private String cosmSlug;

    @Column(name = "cosm_name", nullable = false)
    private String cosmName;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "torg_deck_card", joinColumns = @JoinColumn(name = "deck_id"))
    @OrderBy("cardOrder")
    private List<DeckCardEmbeddable> cards = new ArrayList<>();
}
