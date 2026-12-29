/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.SQLOrder;
import org.hibernate.envers.Audited;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * A vehicle (aircraft, car, ship, etc.) that characters can operate or ride.
 */
@Entity
@Audited(withModifiedFlag = true)
@Table(name = "torg_vehicle")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
public class Vehicle extends TorgEntity {

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "torg_vehicle_products", joinColumns = @JoinColumn(name = "vehicle_id"))
    @Column(name = "product")
    private Set<String> products = new HashSet<>();

    /**
     * Vehicle category (e.g. {@code "AIRCRAFT"}, {@code "CAR"}, {@code "BOAT"}).
     */
    @Column(length = 32)
    private String type;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "torg_vehicle_cosms", joinColumns = @JoinColumn(name = "vehicle_id"))
    @Column(name = "cosm", length = 128)
    private Set<String> cosms = new HashSet<>();

    /** Minimum Tech Axiom required. */
    @Column(name = "axiom_tech", length = 8)
    private String axiomTech;

    /** Whether this is a unique named vehicle. */
    // "unique" is a reserved SQL keyword; quoting keeps editorial inserts valid.
    @Column(name = "\"unique\"", nullable = false)
    private boolean unique = false;

    /** Real-world top speed in km/h (or relevant units). */
    // The default name speed_mod of the flag in the change log is the column of the speed modifier.
    @Audited(withModifiedFlag = true, modifiedColumnName = "speed_changed")
    @Column(length = 16)
    private String speed;

    /** Game-abstracted speed value used in combat. */
    @Column(name = "speed_value", length = 16)
    private String speedValue;

    /**
     * Speed modifier category:
     * {@code "SLOW"}, {@code "FAST"}, {@code "VERY_FAST"}, etc.
     */
    @Column(name = "speed_mod", length = 16)
    private String speedMod;

    /**
     * Size category: {@code "SMALL"}, {@code "LARGE"}, {@code "VERY_LARGE"}, etc.
     */
    @Column(length = 16)
    private String size;

    /** Maximum number of occupants. */
    @Column(length = 8)
    private String passengers;

    /**
     * Maneuverability rating modifier (positive or negative integer).
     */
    @Column(name = "maneuver_rating", length = 8)
    private String maneuverRating;

    /** Number of wound boxes the vehicle can absorb before being destroyed. */
    @Column(length = 8)
    private String wounds;

    /**
     * Toughness with optional armour value in parentheses, e.g. {@code "24 (4)"}.
     */
    @Column(length = 32)
    private String tough;

    /** Money value of the vehicle's price. */
    @Column(name = "price_money")
    private Long priceMoney;

    /** Wealth-level/influence value of the vehicle's price. */
    @Column(name = "price_influence")
    private Integer priceInfluence;

    /**
     * Weapon mounts on this vehicle.
     * Each entry references an {@link Item} by slug id. They are in the order of their rows; a set, because the change log
     * cannot store a bag (ADR-066).
     */
    @SQLOrder("ctid")
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "torg_vehicle_weaponry", joinColumns = @JoinColumn(name = "vehicle_id"))
    private Set<VehicleWeapon> weaponry = new LinkedHashSet<>();

    @Column(columnDefinition = "TEXT")
    private String text;

    /** Returns {@link #text} rendered and product-gate-filtered by the injected censor. */
    public String getText() {
        return render(text);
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
