/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.application.port.out.UserProfileSearch;
import de.paladinsinn.torg.dcis.data.model.UserProfile;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

/**
 * The search for user profiles as JPA criteria (ADR-056).
 */
public final class UserProfileSpecifications {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private UserProfileSpecifications() {
    }

    /**
     * @param search the role, the visibility, and whether deactivated profiles are found.
     * @return the specification.
     */
    public static Specification<UserProfile> matching(final UserProfileSearch search) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (search.role() != null) {
                predicates.add(builder.isMember(search.role(), root.get("roles")));
            }
            if (!search.everyone()) {
                Predicate visible = builder.isTrue(root.get("publiclyVisible"));
                if (search.ownIssuer() != null && search.ownSubject() != null) {
                    visible = builder.or(visible, builder.and(
                            builder.equal(root.get("issuer"), search.ownIssuer()),
                            builder.equal(root.get("subject"), search.ownSubject())));
                }
                predicates.add(visible);
            }
            // Only the managers of every profile see deactivated ones (ADR-056).
            if (!(search.everyone() && search.includeDeleted())) {
                predicates.add(builder.isNull(root.get("deleted")));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }
}
