/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.DecisionPoint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data repository of the decision points (ADR-062); the searches use {@link DecisionPointSpecifications}.
 */
public interface DecisionPointRepository extends JpaRepository<DecisionPoint, UUID>,
        JpaSpecificationExecutor<DecisionPoint> {
    /**
     * @param image the id of an image of the shared image function (ADR-042).
     * @return {@code true} if a decision point, deleted ones included, uses the image.
     */
    boolean existsByImage(UUID image);

    /** @return the decision points that are not deleted, in the order of their ids. */
    List<DecisionPoint> findAllByDeletedIsNullOrderById();
}
