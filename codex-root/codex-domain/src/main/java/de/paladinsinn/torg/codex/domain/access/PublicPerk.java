/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.model.Perk;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The part of a perk that may leave the Torg Codex: what an anonymous reader sees (ADR-003, ADR-019). An
 * explicit allow-list: a field of {@link Perk} that is not named here never leaves the Torg Codex. Every text passes the
 * censoring of the free tier.
 *
 * @param id           the stable id
 * @param slug         the base of the reader slug
 * @param name         the name
 * @param restricted   whether an anonymous reader sees only the purchase teaser; every value below is then
 *                     {@code null} because it is hidden, not because it is empty
 * @param publications the codex ids of the publications, sorted
 * @param clearance    the name of the clearance level, or {@code null} for none or if hidden
 * @param contradiction whether the perk causes a contradiction, or {@code null} if hidden
 * @param cosms the cosms, sorted, or {@code null} if hidden
 * @param group the perk group, or {@code null} for none, if hidden, or if a condition on a product censors a part of
 *        it
 * @param prerequisites the prerequisites as Markdown source, or {@code null} for none, if hidden, or if a condition on
 *        a product censors a part of it
 * @param text the description as Markdown source, or {@code null} for none, if hidden, or if a condition on a product
 *        censors a part of it
 */
public record PublicPerk(UUID id,
        String slug,
        String name,
        boolean restricted,
        List<String> publications,
        String clearance,
        Boolean contradiction,
        List<String> cosms,
        String group,
        String prerequisites,
        String text) implements PublicEntry {

    /** Copies the lists. */
    public PublicPerk {
        publications = List.copyOf(publications);
        cosms = cosms == null ? null : List.copyOf(cosms);
    }

    /**
     * Reduces a perk to its public part.
     *
     * @param perk the complete perk
     * @param policy the access rule of the readers
     * @return the public part; empty for a perk without publications, which no reader finds
     */
    public static Optional<PublicPerk> of(final Perk perk, final CatalogAccessPolicy policy) {
        return PublicEntries.restricted(perk, policy).map(restricted -> new PublicPerk(
                perk.id(), perk.slug(), perk.name(), restricted, PublicEntries.publications(perk),
                PublicEntries.clearance(restricted, perk.clearanceLevel()),
                PublicEntries.value(restricted, perk.contradiction()),
                PublicEntries.sorted(restricted, perk.cosms()),
                PublicEntries.text(restricted, perk.group()),
                PublicEntries.text(restricted, perk.prerequisites()),
                PublicEntries.text(restricted, perk.text())));
    }
}
