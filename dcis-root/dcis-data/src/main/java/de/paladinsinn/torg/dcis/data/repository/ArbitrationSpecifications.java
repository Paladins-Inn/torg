/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.application.port.in.ArbitrationFilter;
import de.paladinsinn.torg.dcis.data.model.Arbitration;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Specifications of the arbitration search (ADR-060).
 */
public final class ArbitrationSpecifications {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private ArbitrationSpecifications() {
    }

    /**
     * @param filter the search criteria: concluded and deleted arbitrations only on request.
     * @param viewer the user profile the result is restricted to: the arbitrations it is a party of or started;
     *               {@code null} for no restriction.
     * @return the specification of the matching arbitrations.
     */
    public static Specification<Arbitration> arbitrations(final ArbitrationFilter filter, final UUID viewer) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (!filter.includeDeleted()) {
                predicates.add(builder.isNull(root.get("deleted")));
            }
            if (!filter.includeConcluded()) {
                predicates.add(builder.isNull(root.get("judgment")));
            }
            if (viewer != null) {
                Subquery<Integer> party = query.subquery(Integer.class);
                Root<Arbitration> inner = party.from(Arbitration.class);
                party.select(builder.literal(1)).where(
                        builder.equal(inner.get("id"), root.get("id")),
                        builder.equal(inner.join("parties").get("profile"), viewer));
                predicates.add(builder.or(builder.equal(root.get("startedBy"), viewer), builder.exists(party)));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }
}
