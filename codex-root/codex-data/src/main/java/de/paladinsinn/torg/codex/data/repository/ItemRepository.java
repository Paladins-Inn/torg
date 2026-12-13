/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.repository;

import de.paladinsinn.torg.codex.data.model.ClearanceLevel;
import de.paladinsinn.torg.codex.data.model.Item;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@SuppressWarnings("unused")
public interface ItemRepository extends JpaRepository<Item, UUID> {

    Optional<Item> findByNameIgnoreCase(String name);

    List<Item> findByNameContainingIgnoreCase(String namePart);

    List<Item> findByType(String type);

    @Query("SELECT i FROM Item i WHERE :cosm MEMBER OF i.cosms")
    List<Item> findByCosm(@Param("cosm") String cosm);

    List<Item> findByClearanceLevel(ClearanceLevel clearanceLevel);

    @Query("SELECT i FROM Item i WHERE i.type = :type AND :cosm MEMBER OF i.cosms")
    List<Item> findByTypeAndCosm(@Param("type") String type, @Param("cosm") String cosm);

    @Query("SELECT i FROM Item i WHERE :product MEMBER OF i.products")
    List<Item> findByProduct(@Param("product") String product);

    @Query("SELECT i FROM Item i WHERE i.type = :type AND :product MEMBER OF i.products")
    List<Item> findByTypeAndProduct(@Param("type") String type,
                                    @Param("product") String product);
}
