/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.Operative;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

/**
 * Spring Data repository of the operatives.
 */
public interface OperativeRepository extends JpaRepository<Operative, UUID>, JpaSpecificationExecutor<Operative> {
    /**
     * The order is the one in which every other statement locks several operatives, so two of them never wait for each
     * other.
     *
     * @param owner the id of the user profile that owns the operatives.
     * @return all operatives of the owner, by id.
     */
    @Query("SELECT o FROM Operative o WHERE o.owner = :owner ORDER BY o.id")
    List<Operative> findByOwner(@Param("owner") UUID owner);

    /**
     * @param owner    the id of the user profile that owns the operatives.
     * @param pageable the requested page.
     * @return a page of operatives of the owner.
     */
    Page<Operative> findByOwner(UUID owner, Pageable pageable);

    /**
     * @param owner the id of the user profile that owns the operatives.
     * @param name  the name, compared exactly like the unique constraint does.
     * @return {@code true} if the owner has an operative with this name.
     */
    boolean existsByOwnerAndName(UUID owner, String name);

    /**
     * @param owner the id of the user profile that owns the operatives.
     * @param name  the name, compared exactly like the unique constraint does.
     * @param id    the id of the operative that does not count.
     * @return {@code true} if the owner has another operative with this name.
     */
    boolean existsByOwnerAndNameAndIdNot(UUID owner, String name, UUID id);

    /**
     * @param factionSlug the slug of the faction.
     * @param owner       the id of the user profile that owns the operatives.
     * @param pageable    the requested page, with the order.
     * @return a page of the operatives of the owner in the faction that are not retired.
     */
    Page<Operative> findByFactionSlugAndOwnerAndDeletedIsNull(String factionSlug, UUID owner, Pageable pageable);

    /**
     * @param factionSlug the slug of the faction.
     * @return the number of operatives of the faction that are not retired.
     */
    long countByFactionSlugAndDeletedIsNull(String factionSlug);

    /**
     * @param url an image url.
     * @return {@code true} if a stored entry, deleted or not, uses the url as its image, in any case of the letters,
     *         so that an older spelling of an uploaded image counts as well (ADR-042).
     */
    boolean existsByPortraitUrlIgnoreCase(String url);

    /**
     * @param url an image url.
     * @param id  the id of the operative that does not count.
     * @return {@code true} if another stored operative, deleted or not, uses the url as its portrait, in any case of the
     *         letters (ADR-042).
     */
    boolean existsByPortraitUrlIgnoreCaseAndIdNot(String url, UUID id);

    /**
     * Removes the personal data of a deleted operative from its former states in the change log (ADR-041, ADR-066). The
     * other values and the owner stay, as in the operative itself.
     *
     * @param id        the id of the operative.
     * @param pseudonym the pseudonym that replaces every former name.
     * @return the number of changed rows.
     */
    @Modifying
    @Query(value = "UPDATE dcis_operative_aud SET name = :pseudonym, description = NULL, portrait_url = NULL"
            + " WHERE id = :id", nativeQuery = true)
    int eraseFormerValues(@Param("id") UUID id, @Param("pseudonym") String pseudonym);
}
