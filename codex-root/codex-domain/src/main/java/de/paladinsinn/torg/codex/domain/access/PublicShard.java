/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.model.Shard;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The part of a shard that may leave the Torg Codex: what an anonymous reader sees (ADR-003, ADR-019). An
 * explicit allow-list: a field of {@link Shard} that is not named here never leaves the Torg Codex. Every text passes the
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
 * @param possibilities the possibilities, or {@code null} for none, if hidden, or if a condition on a product censors
 *        a part of it
 * @param tappingDifficulty the tapping difficulty, or {@code null} for none, if hidden, or if a condition on a product
 *        censors a part of it
 * @param purpose the purpose, or {@code null} for none, if hidden, or if a condition on a product censors a part of it
 * @param text the description as Markdown source, or {@code null} for none, if hidden, or if a condition on a product
 *        censors a part of it
 * @param powers the powers as Markdown source, or {@code null} for none, if hidden, or if a condition on a product
 *        censors a part of it
 * @param restrictions the restrictions as Markdown source, or {@code null} for none, if hidden, or if a condition on a
 *        product censors a part of it
 */
public record PublicShard(UUID id,
        String slug,
        String name,
        boolean restricted,
        List<String> publications,
        String clearance,
        List<String> cosms,
        String possibilities,
        String tappingDifficulty,
        String purpose,
        String text,
        String powers,
        String restrictions) implements PublicEntry {

    /** Copies the lists. */
    public PublicShard {
        publications = List.copyOf(publications);
        cosms = cosms == null ? null : List.copyOf(cosms);
    }

    /**
     * Reduces a shard to its public part.
     *
     * @param shard the complete shard
     * @param policy the access rule of the readers
     * @return the public part; empty for a shard without publications, which no reader finds
     */
    public static Optional<PublicShard> of(final Shard shard, final CatalogAccessPolicy policy) {
        return PublicEntries.restricted(shard, policy).map(restricted -> new PublicShard(
                shard.id(), shard.slug(), shard.name(), restricted, PublicEntries.publications(shard),
                PublicEntries.clearance(restricted, shard.clearanceLevel()),
                PublicEntries.sorted(restricted, shard.cosms()),
                PublicEntries.text(restricted, shard.possibilities()),
                PublicEntries.text(restricted, shard.tappingDifficulty()),
                PublicEntries.text(restricted, shard.purpose()),
                PublicEntries.text(restricted, shard.text()),
                PublicEntries.text(restricted, shard.powers()),
                PublicEntries.text(restricted, shard.restrictions())));
    }
}
