/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.repository;

import de.paladinsinn.torg.codex.data.model.CatalogListEntity;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * Base of the repositories of the spell, miracle, and power lists.
 *
 * @param <E> the list entity type
 */
@NoRepositoryBean
public interface CatalogListRepository<E extends CatalogListEntity> extends NamedCatalogRepository<E> {

    @Query("SELECT l FROM #{#entityName} l WHERE :cosm MEMBER OF l.cosms")
    List<E> findByCosm(@Param("cosm") String cosm);

    @Query("SELECT l FROM #{#entityName} l WHERE :perk MEMBER OF l.unlockingPerks")
    List<E> findByUnlockingPerk(@Param("perk") String perkId);

    @Query("SELECT l FROM #{#entityName} l WHERE :product MEMBER OF l.products")
    List<E> findByProduct(@Param("product") String product);

    /**
     * Returns lists not disabled by the given product.
     * A list is excluded when its {@code disableIf} equals the given product id.
     */
    List<E> findByDisableIfIsNullOrDisableIfNot(String disableIfProduct);
}
