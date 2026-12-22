/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.dcis.application.port.in.OperativeFilter;
import de.paladinsinn.torg.dcis.data.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeClearance;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Builds the tenant-scoped operative search.
 */
public final class OperativeSpecifications {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private OperativeSpecifications() {
    }

    /**
     * @param faction the faction (tenant) slug; always applied.
     * @param filter  the search criteria: name contains text (case-insensitive), cosm, clearance (as XP range) and
     *                whether retired operatives are included.
     * @return the specification.
     */
    public static Specification<Operative> matching(final String faction, final OperativeFilter filter) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(builder.equal(root.get("factionSlug"), faction));

            if (filter.text() != null && !filter.text().isBlank()) {
                String pattern = "%" + escape(filter.text().trim().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(builder.like(builder.lower(root.get("name")), pattern, '\\'));
            }
            if (filter.cosm() != null && !filter.cosm().isBlank()) {
                predicates.add(builder.equal(root.get("cosmSlug"), filter.cosm()));
            }
            if (filter.clearance() != null) {
                long min = minXp(filter.clearance());
                predicates.add(builder.greaterThanOrEqualTo(root.<Long>get("xp"), min));
                maxXp(filter.clearance()).ifPresent(max -> predicates.add(builder.lessThan(root.<Long>get("xp"), max)));
            }
            if (!filter.includeDeleted()) {
                predicates.add(builder.isNull(root.get("deleted")));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static String escape(final String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** The lowest XP of the clearance (inclusive). */
    static long minXp(final ClearanceLevel level) {
        return switch (level) {
            case ALPHA -> Long.MIN_VALUE;
            case BETA -> OperativeClearance.BETA_XP;
            case GAMMA -> OperativeClearance.GAMMA_XP;
            case DELTA -> OperativeClearance.DELTA_XP;
            case OMEGA -> OperativeClearance.OMEGA_XP;
        };
    }

    /** The XP the next clearance starts at (exclusive upper bound); empty for the highest clearance. */
    static java.util.OptionalLong maxXp(final ClearanceLevel level) {
        return switch (level) {
            case ALPHA -> java.util.OptionalLong.of(OperativeClearance.BETA_XP);
            case BETA -> java.util.OptionalLong.of(OperativeClearance.GAMMA_XP);
            case GAMMA -> java.util.OptionalLong.of(OperativeClearance.DELTA_XP);
            case DELTA -> java.util.OptionalLong.of(OperativeClearance.OMEGA_XP);
            case OMEGA -> java.util.OptionalLong.empty();
        };
    }
}
