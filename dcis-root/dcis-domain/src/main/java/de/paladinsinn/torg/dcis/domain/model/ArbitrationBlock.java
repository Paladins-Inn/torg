/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.util.Objects;
import java.util.UUID;

/**
 * One entry of the arbitration-blocklist: a pair of user profiles that may not share a gaming session (ADR-060). The
 * entry belongs to the arbitration that holds it. The restriction applies in either order, so the pair is stored with
 * the smaller id first, and two entries are equal when they name the same pair; the profile that added the entry does
 * not count for the equality.
 *
 * @param first   the id of the user profile with the smaller id; {@code null} only in invalid data.
 * @param second  the id of the user profile with the greater id; {@code null} only in invalid data.
 * @param addedBy the id of the user profile of the judge or admin who added the entry; {@code null} if unknown.
 * @author klenkes74
 * @since 2.2.0
 */
public record ArbitrationBlock(UUID first, UUID second, UUID addedBy) {
    /**
     * Orders the pair: the smaller id by {@link UUID#compareTo(UUID)} comes first.
     *
     * @param first   one user profile of the pair.
     * @param second  the other user profile of the pair.
     * @param addedBy the user profile that added the entry.
     */
    public ArbitrationBlock {
        if (first != null && second != null && first.compareTo(second) > 0) {
            UUID swap = first;
            first = second;
            second = swap;
        }
    }

    /**
     * @param one     one user profile of the pair.
     * @param other   the other user profile of the pair.
     * @param addedBy the user profile that adds the entry.
     * @return the entry, in canonical order.
     */
    public static ArbitrationBlock of(final UUID one, final UUID other, final UUID addedBy) {
        return new ArbitrationBlock(one, other, addedBy);
    }

    /**
     * @param profile the id of a user profile.
     * @return {@code true} if the profile is one of the pair.
     */
    public boolean involves(final UUID profile) {
        return profile != null && (profile.equals(first) || profile.equals(second));
    }

    /**
     * @param profile the id of a user profile of the pair.
     * @return the other user profile of the pair; {@code null} if the profile is not one of the pair.
     */
    public UUID other(final UUID profile) {
        if (!involves(profile)) {
            return null;
        }
        return profile.equals(first) ? second : first;
    }

    /**
     * @param one   one user profile.
     * @param other the other user profile.
     * @return {@code true} if the entry names exactly this pair, in either order.
     */
    public boolean isPair(final UUID one, final UUID other) {
        return equals(new ArbitrationBlock(one, other, null));
    }

    @Override
    public boolean equals(final Object other) {
        return other instanceof ArbitrationBlock block
                && Objects.equals(first, block.first) && Objects.equals(second, block.second);
    }

    @Override
    public int hashCode() {
        return Objects.hash(first, second);
    }
}
