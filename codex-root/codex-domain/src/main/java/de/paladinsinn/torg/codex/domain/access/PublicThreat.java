/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.model.Threat;

import java.util.List;
import java.util.Optional;
import java.util.SortedMap;
import java.util.UUID;

/**
 * The part of a threat that may leave the Torg Codex: what an anonymous reader sees (ADR-003, ADR-019). An
 * explicit allow-list: a field of {@link Threat} that is not named here never leaves the Torg Codex. Every text passes the
 * censoring of the free tier.
 *
 * @param id           the stable id
 * @param slug         the base of the reader slug
 * @param name         the name
 * @param restricted   whether an anonymous reader sees only the purchase teaser; every value below is then
 *                     {@code null} because it is hidden, not because it is empty
 * @param publications the codex ids of the publications, sorted
 * @param clearance    the name of the clearance level, or {@code null} for none or if hidden
 * @param cosms the cosms, sorted, or {@code null} if hidden
 * @param unique whether the threat is unique, or {@code null} if hidden
 * @param subName the second name, or {@code null} for none, if hidden, or if a condition on a product censors a part
 *        of it
 * @param quote the quote, or {@code null} for none, if hidden, or if a condition on a product censors a part of it
 * @param text the description as Markdown source, or {@code null} for none, if hidden, or if a condition on a product
 *        censors a part of it
 * @param charisma the charisma, or {@code null} for none, if hidden, or if a condition on a product censors a part of
 *        it
 * @param dexterity the dexterity, or {@code null} for none, if hidden, or if a condition on a product censors a part
 *        of it
 * @param mind the mind, or {@code null} for none, if hidden, or if a condition on a product censors a part of it
 * @param spirit the spirit, or {@code null} for none, if hidden, or if a condition on a product censors a part of it
 * @param strength the strength, or {@code null} for none, if hidden, or if a condition on a product censors a part of
 *        it
 * @param skills the skills and their values, or {@code null} if hidden
 * @param moveWalk the walking movement, or {@code null} for none, if hidden, or if a condition on a product censors a
 *        part of it
 * @param moveFly the flying movement, or {@code null} for none, if hidden, or if a condition on a product censors a
 *        part of it
 * @param moveSwim the swimming movement, or {@code null} for none, if hidden, or if a condition on a product censors a
 *        part of it
 * @param tough the toughness, or {@code null} for none, if hidden, or if a condition on a product censors a part of it
 * @param shock the shock, or {@code null} for none, if hidden, or if a condition on a product censors a part of it
 * @param wounds the wounds, or {@code null} for none, if hidden, or if a condition on a product censors a part of it
 * @param equipment the equipment, in its order, or {@code null} if hidden
 * @param perks the perks, in their order, or {@code null} if hidden
 * @param possibilities the possibilities, or {@code null} for none, if hidden, or if a condition on a product censors
 *        a part of it
 * @param specialAbilities the special abilities and their texts, or {@code null} if hidden
 */
public record PublicThreat(UUID id,
        String slug,
        String name,
        boolean restricted,
        List<String> publications,
        String clearance,
        List<String> cosms,
        Boolean unique,
        String subName,
        String quote,
        String text,
        String charisma,
        String dexterity,
        String mind,
        String spirit,
        String strength,
        SortedMap<String, String> skills,
        String moveWalk,
        String moveFly,
        String moveSwim,
        String tough,
        String shock,
        String wounds,
        List<String> equipment,
        List<String> perks,
        String possibilities,
        SortedMap<String, String> specialAbilities) implements PublicEntry {

    /** Copies the lists. */
    public PublicThreat {
        publications = List.copyOf(publications);
        cosms = cosms == null ? null : List.copyOf(cosms);
        equipment = equipment == null ? null : List.copyOf(equipment);
        perks = perks == null ? null : List.copyOf(perks);
    }

    /**
     * Reduces a threat to its public part.
     *
     * @param threat the complete threat
     * @param policy the access rule of the readers
     * @return the public part; empty for a threat without publications, which no reader finds
     */
    public static Optional<PublicThreat> of(final Threat threat, final CatalogAccessPolicy policy) {
        return PublicEntries.restricted(threat, policy).map(restricted -> new PublicThreat(
                threat.id(), threat.slug(), threat.name(), restricted, PublicEntries.publications(threat),
                PublicEntries.clearance(restricted, threat.clearanceLevel()),
                PublicEntries.sorted(restricted, threat.cosms()),
                PublicEntries.value(restricted, threat.unique()),
                PublicEntries.text(restricted, threat.subName()),
                PublicEntries.text(restricted, threat.quote()),
                PublicEntries.text(restricted, threat.text()),
                PublicEntries.text(restricted, threat.charisma()),
                PublicEntries.text(restricted, threat.dexterity()),
                PublicEntries.text(restricted, threat.mind()),
                PublicEntries.text(restricted, threat.spirit()),
                PublicEntries.text(restricted, threat.strength()),
                PublicEntries.textMap(restricted, threat.skills()),
                PublicEntries.text(restricted, threat.moveWalk()),
                PublicEntries.text(restricted, threat.moveFly()),
                PublicEntries.text(restricted, threat.moveSwim()),
                PublicEntries.text(restricted, threat.tough()),
                PublicEntries.text(restricted, threat.shock()),
                PublicEntries.text(restricted, threat.wounds()),
                PublicEntries.texts(restricted, threat.equipment()),
                PublicEntries.texts(restricted, threat.perks()),
                PublicEntries.text(restricted, threat.possibilities()),
                PublicEntries.textMap(restricted, threat.specialAbilities())));
    }
}
