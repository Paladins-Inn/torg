/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.model.MiracleList;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * The part of a miracle list that may leave the Torg Codex: what an anonymous reader sees (ADR-003, ADR-019). An
 * explicit allow-list: a field of {@link MiracleList} that is not named here never leaves the Torg Codex. Every text passes the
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
 * @param unlockingPerks the slugs of the perks that unlock the list, sorted, or {@code null} if hidden
 * @param miracles the ids of the miracles that an anonymous reader may read, in the order of the list, or {@code null}
 *        if hidden
 * @param text the description as Markdown source, or {@code null} for none, if hidden, or if a condition on a product
 *        censors a part of it
 * @param notes the notes as Markdown source, or {@code null} for none, if hidden, or if a condition on a product
 *        censors a part of it
 * @param disableIf the codex id of the product that disables the list, or {@code null} if hidden
 */
public record PublicMiracleList(UUID id,
        String slug,
        String name,
        boolean restricted,
        List<String> publications,
        String clearance,
        List<String> cosms,
        List<String> unlockingPerks,
        List<UUID> miracles,
        String text,
        String notes,
        String disableIf) implements PublicEntry {

    /** Copies the lists. */
    public PublicMiracleList {
        publications = List.copyOf(publications);
        cosms = cosms == null ? null : List.copyOf(cosms);
        unlockingPerks = unlockingPerks == null ? null : List.copyOf(unlockingPerks);
        miracles = miracles == null ? null : List.copyOf(miracles);
    }

    /**
     * Reduces a miracle list to its public part.
     *
     * @param list the complete miracle list
     * @param policy the access rule of the readers
     * @param granted whether an anonymous reader may read a referenced entry
     * @return the public part; empty for a miracle list without publications, which no reader finds
     */
    public static Optional<PublicMiracleList> of(final MiracleList list, final CatalogAccessPolicy policy,
                                                 final Predicate<UUID> granted) {
        return PublicEntries.restricted(list, policy).map(restricted -> new PublicMiracleList(
                list.id(), list.slug(), list.name(), restricted, PublicEntries.publications(list),
                PublicEntries.clearance(restricted, list.clearanceLevel()),
                PublicEntries.sorted(restricted, list.cosms()),
                PublicEntries.sorted(restricted, list.unlockingPerks()),
                PublicEntries.granted(restricted, list.miracles(), granted),
                PublicEntries.text(restricted, list.text()),
                PublicEntries.text(restricted, list.notes()),
                PublicEntries.value(restricted, list.disableIf())));
    }
}
