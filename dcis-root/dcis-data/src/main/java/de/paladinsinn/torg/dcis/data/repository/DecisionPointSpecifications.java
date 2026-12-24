/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.application.port.in.DecisionPointFilter;
import de.paladinsinn.torg.dcis.data.model.DecisionPoint;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Builds the search of decision points (ADR-062). A decision point spans factions, so the faction is a filter. The
 * state {@code open} or {@code due} follows from the target time and the current time; {@code rated} from the time of
 * the rating.
 */
public final class DecisionPointSpecifications {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private DecisionPointSpecifications() {
    }

    /**
     * @param filter    the search criteria.
     * @param ratedOnly {@code true} to return rated decision points only.
     * @param now       the current time, the limit between {@code open} and {@code due}.
     * @return the specification.
     */
    public static Specification<DecisionPoint> search(
            final DecisionPointFilter filter, final boolean ratedOnly, final OffsetDateTime now) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (filter.faction() != null) {
                Subquery<UUID> spans = query.subquery(UUID.class);
                Root<DecisionPoint> point = spans.from(DecisionPoint.class);
                Join<Object, Object> faction = point.join("factions");
                spans.select(point.get("id")).where(
                        builder.equal(point.get("id"), root.get("id")),
                        builder.equal(faction.get("faction"), filter.faction()));
                predicates.add(builder.exists(spans));
            }
            if (filter.text() != null && !filter.text().isBlank()) {
                String pattern = "%" + filter.text().trim().toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                predicates.add(builder.like(builder.lower(root.get("name")), pattern, '\\'));
            }
            if (!filter.includeDeleted()) {
                predicates.add(builder.isNull(root.get("deleted")));
            }
            if (ratedOnly) {
                predicates.add(builder.isNotNull(root.get("rated")));
            }
            if (filter.state() != null) {
                switch (filter.state()) {
                    case OPEN -> predicates.add(builder.and(builder.isNull(root.get("rated")),
                            builder.greaterThan(root.get("target"), now)));
                    case DUE -> predicates.add(builder.and(builder.isNull(root.get("rated")),
                            builder.lessThanOrEqualTo(root.get("target"), now)));
                    default -> predicates.add(builder.isNotNull(root.get("rated")));
                }
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }
}
