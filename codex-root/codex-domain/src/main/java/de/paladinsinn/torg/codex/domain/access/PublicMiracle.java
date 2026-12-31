/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.model.Miracle;

import java.util.List;
import java.util.Optional;
import java.util.SortedMap;
import java.util.UUID;

/**
 * The part of a miracle that may leave the Torg Codex: what an anonymous reader sees (ADR-003, ADR-019). An
 * explicit allow-list: a field of {@link Miracle} that is not named here never leaves the Torg Codex. Every text passes the
 * censoring of the free tier.
 *
 * @param id           the stable id
 * @param slug         the base of the reader slug
 * @param name         the name
 * @param restricted   whether an anonymous reader sees only the purchase teaser; every value below is then
 *                     {@code null} because it is hidden, not because it is empty
 * @param publications the codex ids of the publications, sorted
 * @param clearance    the name of the clearance level, or {@code null} for none or if hidden
 * @param axiom the axiom, or {@code null} for none, if hidden, or if a condition on a product censors a part of it
 * @param requiredSkills the required skills and their values, or {@code null} if hidden
 * @param castingTime the casting time, or {@code null} for none, if hidden, or if a condition on a product censors a
 *        part of it
 * @param difficultyLevel the level of the difficulty number, or {@code null} for none, if hidden, or if a condition on
 *        a product censors a part of it
 * @param difficultyText the text of the difficulty number, or {@code null} for none, if hidden, or if a condition on a
 *        product censors a part of it
 * @param range the range, or {@code null} for none, if hidden, or if a condition on a product censors a part of it
 * @param duration the duration, or {@code null} for none, if hidden, or if a condition on a product censors a part of
 *        it
 * @param text the description as Markdown source, or {@code null} for none, if hidden, or if a condition on a product
 *        censors a part of it
 */
public record PublicMiracle(UUID id,
        String slug,
        String name,
        boolean restricted,
        List<String> publications,
        String clearance,
        String axiom,
        SortedMap<String, Integer> requiredSkills,
        String castingTime,
        String difficultyLevel,
        String difficultyText,
        String range,
        String duration,
        String text) implements PublicEntry {

    /** Copies the publications. */
    public PublicMiracle {
        publications = List.copyOf(publications);
    }

    /**
     * Reduces a miracle to its public part.
     *
     * @param miracle the complete miracle
     * @param policy the access rule of the readers
     * @return the public part; empty for a miracle without publications, which no reader finds
     */
    public static Optional<PublicMiracle> of(final Miracle miracle, final CatalogAccessPolicy policy) {
        return PublicEntries.restricted(miracle, policy).map(restricted -> new PublicMiracle(
                miracle.id(), miracle.slug(), miracle.name(), restricted, PublicEntries.publications(miracle),
                PublicEntries.clearance(restricted, miracle.clearanceLevel()),
                PublicEntries.text(restricted, miracle.axiom()),
                PublicEntries.numbers(restricted, miracle.requiredSkills()),
                PublicEntries.text(restricted, miracle.castingTime()),
                PublicEntries.text(restricted, miracle.dn() == null ? null : miracle.dn().level()),
                PublicEntries.text(restricted, miracle.dn() == null ? null : miracle.dn().text()),
                PublicEntries.text(restricted, miracle.range()),
                PublicEntries.text(restricted, miracle.duration()),
                PublicEntries.text(restricted, miracle.text())));
    }
}
