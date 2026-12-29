/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.envers.Audited;

import java.util.HashSet;
import java.util.Set;

/**
 * A piece of equipment, weapon, or armour.
 */
@Entity
@Audited(withModifiedFlag = true)
@Table(name = "torg_item")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
public class Item extends TorgEntity {

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "torg_item_products", joinColumns = @JoinColumn(name = "item_id"))
    @Column(name = "product")
    private Set<String> products = new HashSet<>();

    @Column(length = 32)
    private String type;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "torg_item_cosms", joinColumns = @JoinColumn(name = "item_id"))
    @Column(name = "cosm", length = 128)
    private Set<String> cosms = new HashSet<>();

    @Column(name = "axiom_tech", length = 8)
    private String axiomTech;

    @Column(name = "axiom_magic", length = 8)
    private String axiomMagic;

    @Column(name = "price_money")
    private Long priceMoney;

    @Column(name = "price_influence")
    private Integer priceInfluence;

    @Column(length = 16)
    private String bonus;

    @Column(length = 64)
    private String ammo;

    @Column(length = 64)
    private String range;

    @Column(columnDefinition = "TEXT")
    private String features;

    @Column(name = "additional_features", columnDefinition = "TEXT")
    private String additionalFeatures;

    @Column(columnDefinition = "TEXT")
    private String text;

    /** Returns {@link #additionalFeatures} rendered and product-gate-filtered by the injected censor. */
    public String getAdditionalFeatures() {
        return render(additionalFeatures);
    }

    /** Returns {@link #text} rendered and product-gate-filtered by the injected censor. */
    public String getText() {
        return render(text);
    }

    /**
     * Returns the raw, un-rendered {@link #additionalFeatures} without applying the censor.
     * Used by the entity&#8596;domain persistence mapper, which must preserve the
     * exact persisted value; product-gate rendering is a presentation concern.
     */
    public String getRawAdditionalFeatures() {
        return additionalFeatures;
    }

    /**
     * Returns the raw, un-rendered {@link #text} without applying the censor.
     * Used by the entity&#8596;domain persistence mapper, which must preserve the
     * exact persisted value; product-gate rendering is a presentation concern.
     */
    public String getRawText() {
        return text;
    }
}
