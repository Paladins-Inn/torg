/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.repository;

import de.paladinsinn.torg.codex.data.model.Publication;
import de.paladinsinn.torg.codex.application.port.in.CatalogPublicationReference;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Spring Data JPA repository for {@link Publication} entities.
 */
public interface PublicationRepository extends JpaRepository<Publication, UUID> {

    /** Find by the stable codex identifier (e.g. {@code "core-rulebook"}). */
    Optional<Publication> findByCodexId(String codexId);

    /** Find by name (case-insensitive exact match). */
    Optional<Publication> findByNameIgnoreCase(String name);

    /** Find all publications whose product-id list contains the given product id. */
    @Query("SELECT p FROM Publication p WHERE :productId MEMBER OF p.productIds")
    List<Publication> findByProductId(@Param("productId") int productId);

    /** Resolves all matching references in one query without loading eager product-id collections. */
    @Query("""
            SELECT DISTINCT new de.paladinsinn.torg.codex.application.port.in.CatalogPublicationReference(
                p.id, p.name, p.codexId)
            FROM Publication p JOIN p.productIds productId
            WHERE productId IN :productIds
            """)
    List<CatalogPublicationReference> findReferencesByProductIds(@Param("productIds") Set<Integer> productIds);

    /** Find by the canonical (primary) product id. */
    Optional<Publication> findByPrimaryProductId(int primaryProductId);

    /** Find all third-party publications by author name. */
    List<Publication> findByThirdParty(String thirdParty);

    /** Find all first-party publications (no third-party author). */
    List<Publication> findByThirdPartyIsNull();
}
