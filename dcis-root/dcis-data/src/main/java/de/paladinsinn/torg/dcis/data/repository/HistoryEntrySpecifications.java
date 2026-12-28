/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * JPA specifications of the history entries (ADR-053). The application service decides which entries a caller reads;
 * the specification only translates that decision into SQL.
 */
public final class HistoryEntrySpecifications {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private HistoryEntrySpecifications() {
    }

    /**
     * @param ownerType      the kind of the data object.
     * @param ownerId        the id of the data object.
     * @param types          the types whose entries are all returned; may be empty.
     * @param privateCreator additionally the {@code private} entries of this creator (the id of a user profile);
     *                       {@code null} for none.
     * @param includeDeleted whether deleted entries are returned too.
     * @return the specification; it matches nothing if neither types nor a creator are given.
     */
    public static Specification<HistoryEntry> visible(
            final HistoryOwnerType ownerType,
            final UUID ownerId,
            final Set<HistoryType> types,
            final UUID privateCreator,
            final boolean includeDeleted) {
        return visible(ownerType, ownerId, types, privateCreator, null, includeDeleted);
    }

    /**
     * @param ownerType      the kind of the data object.
     * @param ownerId        the id of the data object.
     * @param types          the types whose entries are all returned; may be empty.
     * @param privateCreator additionally the {@code private} entries of this creator; {@code null} for none.
     * @param privateSince   additionally the {@code private} entries of everybody from this time on, and the {@code
     *                       private} legal entries of any time; {@code null} for none.
     * @param includeDeleted whether deleted entries are returned too.
     * @return the specification; it matches nothing if neither types nor a creator nor a time are given.
     */
    public static Specification<HistoryEntry> visible(
            final HistoryOwnerType ownerType,
            final UUID ownerId,
            final Set<HistoryType> types,
            final UUID privateCreator,
            final OffsetDateTime privateSince,
            final boolean includeDeleted) {
        return (root, query, cb) -> {
            List<Predicate> readable = new ArrayList<>();
            if (!types.isEmpty()) {
                readable.add(root.get("type").in(types));
            }
            if (privateCreator != null) {
                readable.add(cb.and(cb.equal(root.get("type"), HistoryType.PRIVATE),
                        cb.equal(root.get("creator"), privateCreator)));
            }
            if (privateSince != null) {
                readable.add(cb.and(cb.equal(root.get("type"), HistoryType.PRIVATE),
                        cb.or(cb.greaterThanOrEqualTo(root.get("created"), privateSince),
                                cb.isTrue(root.get("legal")))));
            }

            List<Predicate> all = new ArrayList<>(List.of(
                    cb.equal(root.get("ownerType"), ownerType),
                    cb.equal(root.get("ownerId"), ownerId),
                    cb.or(readable.toArray(Predicate[]::new))));
            if (!includeDeleted) {
                all.add(cb.isNull(root.get("deleted")));
            }
            return cb.and(all.toArray(Predicate[]::new));
        };
    }
}
