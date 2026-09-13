/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.repository;

import de.paladinsinn.torg.codex.data.model.PowerList;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@SuppressWarnings("unused")
public interface PowerListRepository extends JpaRepository<PowerList, UUID> {

    Optional<PowerList> findByNameIgnoreCase(String name);

    @Query("SELECT p FROM PowerList p WHERE :cosm MEMBER OF p.cosms")
    List<PowerList> findByCosm(@Param("cosm") String cosm);

    @Query("SELECT p FROM PowerList p WHERE :perk MEMBER OF p.unlockingPerks")
    List<PowerList> findByUnlockingPerk(@Param("perk") String perkId);

    @Query("SELECT pl FROM PowerList pl WHERE :product MEMBER OF pl.products")
    List<PowerList> findByProduct(@Param("product") String product);

    List<PowerList> findByDisableIfIsNullOrDisableIfNot(String disableIfProduct);
}
