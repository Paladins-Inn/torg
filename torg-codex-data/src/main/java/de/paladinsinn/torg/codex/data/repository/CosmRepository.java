/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.repository;

import de.paladinsinn.torg.codex.data.model.Cosm;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@SuppressWarnings("unused")
public interface CosmRepository extends JpaRepository<Cosm, UUID> {

    Optional<Cosm> findByNameIgnoreCase(String name);

    /**
     * Looks up a cosm by its stable slug (e.g. {@code "living-land"}), which is the
     * value entity tables use to reference their cosm.
     *
     * @param slug the cosm slug
     * @return the matching cosm, if any
     */
    Optional<Cosm> findBySlug(String slug);

    List<Cosm> findByNameContainingIgnoreCase(String namePart);

    @Query("SELECT c FROM Cosm c WHERE :product MEMBER OF c.products")
    List<Cosm> findByProduct(@Param("product") String product);
}
