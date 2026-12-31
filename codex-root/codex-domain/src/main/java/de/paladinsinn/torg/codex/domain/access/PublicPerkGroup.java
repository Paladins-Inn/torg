/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.model.PerkGroup;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The part of a perk group that may leave the Torg Codex: what an anonymous reader sees (ADR-003, ADR-019). An
 * explicit allow-list: a field of {@link PerkGroup} that is not named here never leaves the Torg Codex. Every text passes the
 * censoring of the free tier.
 *
 * @param id           the stable id
 * @param slug         the base of the reader slug
 * @param name         the name
 * @param restricted   whether an anonymous reader sees only the purchase teaser; every value below is then
 *                     {@code null} because it is hidden, not because it is empty
 * @param publications the codex ids of the publications, sorted
 * @param clearance    the name of the clearance level, or {@code null} for none or if hidden
 * @param text the description as Markdown source, or {@code null} for none, if hidden, or if a condition on a product
 *        censors a part of it
 * @param infos the additional information as Markdown source, or {@code null} for none, if hidden, or if a condition
 *        on a product censors a part of it
 */
public record PublicPerkGroup(UUID id,
        String slug,
        String name,
        boolean restricted,
        List<String> publications,
        String clearance,
        String text,
        String infos) implements PublicEntry {

    /** Copies the publications. */
    public PublicPerkGroup {
        publications = List.copyOf(publications);
    }

    /**
     * Reduces a perk group to its public part.
     *
     * @param group the complete perk group
     * @param policy the access rule of the readers
     * @return the public part; empty for a perk group without publications, which no reader finds
     */
    public static Optional<PublicPerkGroup> of(final PerkGroup group, final CatalogAccessPolicy policy) {
        return PublicEntries.restricted(group, policy).map(restricted -> new PublicPerkGroup(
                group.id(), group.slug(), group.name(), restricted, PublicEntries.publications(group),
                PublicEntries.clearance(restricted, group.clearanceLevel()),
                PublicEntries.text(restricted, group.text()),
                PublicEntries.text(restricted, group.infos())));
    }
}
