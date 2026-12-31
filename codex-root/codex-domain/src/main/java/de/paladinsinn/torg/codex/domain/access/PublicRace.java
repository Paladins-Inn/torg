/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.model.Race;

import java.util.List;
import java.util.Optional;
import java.util.SortedMap;
import java.util.UUID;

/**
 * The part of a race that may leave the Torg Codex: what an anonymous reader sees (ADR-003, ADR-019). An
 * explicit allow-list: a field of {@link Race} that is not named here never leaves the Torg Codex. Every text passes the
 * censoring of the free tier.
 *
 * @param id           the stable id
 * @param slug         the base of the reader slug
 * @param name         the name
 * @param restricted   whether an anonymous reader sees only the purchase teaser; every value below is then
 *                     {@code null} because it is hidden, not because it is empty
 * @param publications the codex ids of the publications, sorted
 * @param clearance    the name of the clearance level, or {@code null} for none or if hidden
 * @param major whether the race is a major race, or {@code null} if hidden
 * @param attributeLimits the attribute limits by attribute, or {@code null} if hidden
 * @param abilities the abilities as Markdown source, or {@code null} for none, if hidden, or if a condition on a
 *        product censors a part of it
 * @param text the description as Markdown source, or {@code null} for none, if hidden, or if a condition on a product
 *        censors a part of it
 * @param perkText the text of the perks as Markdown source, or {@code null} for none, if hidden, or if a condition on
 *        a product censors a part of it
 */
public record PublicRace(UUID id,
        String slug,
        String name,
        boolean restricted,
        List<String> publications,
        String clearance,
        Boolean major,
        SortedMap<String, Integer> attributeLimits,
        String abilities,
        String text,
        String perkText) implements PublicEntry {

    /** Copies the publications. */
    public PublicRace {
        publications = List.copyOf(publications);
    }

    /**
     * Reduces a race to its public part.
     *
     * @param race the complete race
     * @param policy the access rule of the readers
     * @return the public part; empty for a race without publications, which no reader finds
     */
    public static Optional<PublicRace> of(final Race race, final CatalogAccessPolicy policy) {
        return PublicEntries.restricted(race, policy).map(restricted -> new PublicRace(
                race.id(), race.slug(), race.name(), restricted, PublicEntries.publications(race),
                PublicEntries.clearance(restricted, race.clearanceLevel()),
                PublicEntries.value(restricted, race.major()),
                PublicEntries.numbers(restricted, race.attributeLimits()),
                PublicEntries.text(restricted, race.abilities()),
                PublicEntries.text(restricted, race.text()),
                PublicEntries.text(restricted, race.perkText())));
    }
}
