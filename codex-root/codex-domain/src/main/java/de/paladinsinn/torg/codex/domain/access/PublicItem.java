/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.model.Item;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The part of a item that may leave the Torg Codex: what an anonymous reader sees (ADR-003, ADR-019). An
 * explicit allow-list: a field of {@link Item} that is not named here never leaves the Torg Codex. Every text passes the
 * censoring of the free tier.
 *
 * @param id           the stable id
 * @param slug         the base of the reader slug
 * @param name         the name
 * @param restricted   whether an anonymous reader sees only the purchase teaser; every value below is then
 *                     {@code null} because it is hidden, not because it is empty
 * @param publications the codex ids of the publications, sorted
 * @param clearance    the name of the clearance level, or {@code null} for none or if hidden
 * @param type the type of the item, or {@code null} for none, if hidden, or if a condition on a product censors a part
 *        of it
 * @param cosms the cosms, sorted, or {@code null} if hidden
 * @param axiomTech the technology axiom, or {@code null} for none, if hidden, or if a condition on a product censors a
 *        part of it
 * @param axiomMagic the magic axiom, or {@code null} for none, if hidden, or if a condition on a product censors a
 *        part of it
 * @param priceMoney the price in money, or {@code null} if hidden
 * @param priceInfluence the price in influence, or {@code null} if hidden
 * @param bonus the bonus, or {@code null} for none, if hidden, or if a condition on a product censors a part of it
 * @param ammo the ammunition, or {@code null} for none, if hidden, or if a condition on a product censors a part of it
 * @param range the range, or {@code null} for none, if hidden, or if a condition on a product censors a part of it
 * @param features the features, or {@code null} for none, if hidden, or if a condition on a product censors a part of
 *        it
 * @param additionalFeatures the additional features, or {@code null} for none, if hidden, or if a condition on a
 *        product censors a part of it
 * @param text the description as Markdown source, or {@code null} for none, if hidden, or if a condition on a product
 *        censors a part of it
 */
public record PublicItem(UUID id,
        String slug,
        String name,
        boolean restricted,
        List<String> publications,
        String clearance,
        String type,
        List<String> cosms,
        String axiomTech,
        String axiomMagic,
        Long priceMoney,
        Integer priceInfluence,
        String bonus,
        String ammo,
        String range,
        String features,
        String additionalFeatures,
        String text) implements PublicEntry {

    /** Copies the lists. */
    public PublicItem {
        publications = List.copyOf(publications);
        cosms = cosms == null ? null : List.copyOf(cosms);
    }

    /**
     * Reduces a item to its public part.
     *
     * @param item the complete item
     * @param policy the access rule of the readers
     * @return the public part; empty for a item without publications, which no reader finds
     */
    public static Optional<PublicItem> of(final Item item, final CatalogAccessPolicy policy) {
        return PublicEntries.restricted(item, policy).map(restricted -> new PublicItem(
                item.id(), item.slug(), item.name(), restricted, PublicEntries.publications(item),
                PublicEntries.clearance(restricted, item.clearanceLevel()),
                PublicEntries.text(restricted, item.type()),
                PublicEntries.sorted(restricted, item.cosms()),
                PublicEntries.text(restricted, item.axiomTech()),
                PublicEntries.text(restricted, item.axiomMagic()),
                PublicEntries.value(restricted, item.priceMoney()),
                PublicEntries.value(restricted, item.priceInfluence()),
                PublicEntries.text(restricted, item.bonus()),
                PublicEntries.text(restricted, item.ammo()),
                PublicEntries.text(restricted, item.range()),
                PublicEntries.text(restricted, item.features()),
                PublicEntries.text(restricted, item.additionalFeatures()),
                PublicEntries.text(restricted, item.text())));
    }
}
