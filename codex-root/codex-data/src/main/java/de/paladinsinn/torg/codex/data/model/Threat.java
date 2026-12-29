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

import java.util.*;
import java.util.stream.Collectors;

/**
 * An NPC, creature, or antagonist (threat) in the Torg Eternity setting.
 */
@Entity
@Audited(withModifiedFlag = true)
@Table(name = "torg_threat")
@Access(AccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
public class Threat extends TorgEntity {

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "torg_threat_products", joinColumns = @JoinColumn(name = "threat_id"))
    @Column(name = "product")
    private Set<String> products = new HashSet<>();

    /** Slug id of the cosm this threat originates from. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "torg_threat_cosms", joinColumns = @JoinColumn(name = "threat_id"))
    @Column(name = "cosm", length = 128)
    private Set<String> cosms = new HashSet<>();

    /** Whether this is a unique named character (true) or a generic template (false). */
    // "unique" is a reserved SQL keyword; quoting keeps editorial inserts valid.
    @Column(name = "\"unique\"", nullable = false)
    private boolean unique = false;

    /** Subtitle or role (e.g. "High Concept Warrior"). */
    @Column(name = "sub_name")
    private String subName;

    /** In-world quote attributed to this character. */
    @Column(columnDefinition = "TEXT")
    private String quote;

    /** Full description including lore and tactics. */
    @Column(columnDefinition = "TEXT")
    private String text;

    // -------------------------------------------------------------------------
    // Attributes
    // -------------------------------------------------------------------------

    /**
     * Charisma attribute value; may contain non-numeric entries like {@code "-"} for
     * creatures without a normal attribute (e.g. undead).
     */
    @Column(name = "attr_charisma", length = 32)
    private String charisma;

    /**
     * Dexterity attribute value; may contain non-numeric entries like {@code "-"} or
     * qualified values like {@code "10 (-1)"}.
     */
    @Column(name = "attr_dexterity", length = 32)
    private String dexterity;

    /** Mind attribute value; may contain non-numeric entries like {@code "-"}. */
    @Column(name = "attr_mind", length = 32)
    private String mind;

    /** Spirit attribute value; may contain non-numeric entries like {@code "-"}. */
    @Column(name = "attr_spirit", length = 32)
    private String spirit;

    /**
     * Strength attribute value; may contain qualified values like {@code "8 (15)"}
     * or non-numeric entries like {@code "-"}.
     */
    @Column(name = "attr_strength", length = 32)
    private String strength;

    // -------------------------------------------------------------------------
    // Skills – key is the skill name (e.g. DODGE), value is the skill total
    // -------------------------------------------------------------------------

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "torg_threat_skills", joinColumns = @JoinColumn(name = "threat_id"))
    @MapKeyColumn(name = "skill")
    @Column(name = "value", length = 64)
    private Map<String, String> skills = new HashMap<>();

    // -------------------------------------------------------------------------
    // Movement
    // -------------------------------------------------------------------------

    /** Walking movement value; also used when movement is a single integer. */
    @Column(name = "move_walk", length = 8)
    private String moveWalk;

    @Column(name = "move_fly", length = 8)
    private String moveFly;

    @Column(name = "move_swim", length = 8)
    private String moveSwim;

    // -------------------------------------------------------------------------
    // Defences
    // -------------------------------------------------------------------------

    /**
     * Toughness value, optionally including armour in parentheses,
     * e.g. {@code "15 (3)"}.
     */
    @Column(length = 32)
    private String tough;

    /**
     * Shock threshold as a string; {@code null} means the threat is immune
     * to shock (originally represented as {@code "-"} in the YAML).
     */
    @Column(length = 32)
    private String shock;

    /**
     * Number of wound boxes as a string to accommodate special values like
     * {@code "Special"}, {@code "1 per vine cluster"}, etc.
     * {@code null} if not applicable.
     */
    @Column(length = 32)
    private String wounds;

    // -------------------------------------------------------------------------
    // Gear & perks
    // -------------------------------------------------------------------------

    /** Slug ids of equipped items, in the order of their rows. A set, because the change log cannot store a bag (ADR-066). */
    @SQLOrder("ctid")
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "torg_threat_equipment", joinColumns = @JoinColumn(name = "threat_id"))
    @Column(name = "item_id")
    private Set<String> equipment = new LinkedHashSet<>();

    /** Possessed perks as markup: entity references {@code <perk:slug>}, optionally followed by printed details. */
    @SQLOrder("ctid")
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "torg_threat_perks", joinColumns = @JoinColumn(name = "threat_id"))
    @Column(name = "perk_id")
    private Set<String> perks = new LinkedHashSet<>();

    // -------------------------------------------------------------------------
    // Other combat fields
    // -------------------------------------------------------------------------

    /**
     * Description of possibility ownership
     * (e.g. {@code "Never"}, {@code "Common (3)"}).
     */
    @Column(length = 64)
    private String possibilities;

    /**
     * Named special abilities.  Key = ability name, value = raw description.
     * Use {@link #getSpecialAbilities()} after calling {@link #withCensor} for rendered output.
     */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "torg_threat_special_abilities", joinColumns = @JoinColumn(name = "threat_id"))
    @MapKeyColumn(name = "ability_name", length = 128)
    @Column(name = "ability_description", columnDefinition = "TEXT")
    private Map<String, String> specialAbilities = new LinkedHashMap<>();

    /** Returns {@link #quote} rendered and product-gate-filtered by the injected censor. */
    public String getQuote() {
        return render(quote);
    }

    /** Returns {@link #text} rendered and product-gate-filtered by the injected censor. */
    public String getText() {
        return render(text);
    }

    /**
     * Returns a copy of {@link #specialAbilities} with every description rendered
     * and product-gate-filtered by the injected censor. Insertion order is preserved.
     */
    public Map<String, String> getSpecialAbilities() {
        return specialAbilities.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        e -> render(e.getValue()),
                        (_, b) -> b,
                        LinkedHashMap::new
                ));
    }

    /**
     * Returns the raw, un-rendered {@link #quote} without applying the censor.
     * Used by the entity&#8596;domain persistence mapper, which must preserve the
     * exact persisted value; product-gate rendering is a presentation concern.
     */
    public String getRawQuote() {
        return quote;
    }

    /**
     * Returns the raw, un-rendered {@link #text} without applying the censor.
     * Used by the entity&#8596;domain persistence mapper, which must preserve the
     * exact persisted value; product-gate rendering is a presentation concern.
     */
    public String getRawText() {
        return text;
    }

    /**
     * Returns the raw, un-rendered {@link #specialAbilities} without applying the censor.
     * Used by the entity&#8596;domain persistence mapper, which must preserve the
     * exact persisted value; product-gate rendering is a presentation concern.
     */
    public java.util.Map<String, String> getRawSpecialAbilities() {
        return specialAbilities;
    }
}
