/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.repository;

import de.paladinsinn.torg.codex.data.model.MiracleList;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@SuppressWarnings("unused")
public interface MiracleListRepository extends JpaRepository<MiracleList, UUID> {

    Optional<MiracleList> findByNameIgnoreCase(String name);

    @Query("SELECT m FROM MiracleList m WHERE :cosm MEMBER OF m.cosms")
    List<MiracleList> findByCosm(@Param("cosm") String cosm);

    @Query("SELECT m FROM MiracleList m WHERE :perk MEMBER OF m.unlockingPerks")
    List<MiracleList> findByUnlockingPerk(@Param("perk") String perkId);

    @Query("SELECT ml FROM MiracleList ml WHERE :product MEMBER OF ml.products")
    List<MiracleList> findByProduct(@Param("product") String product);

    List<MiracleList> findByDisableIfIsNullOrDisableIfNot(String disableIfProduct);
}
