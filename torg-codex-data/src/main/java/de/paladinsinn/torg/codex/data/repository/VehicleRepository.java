/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.repository;

import de.paladinsinn.torg.codex.data.model.ClearanceLevel;
import de.paladinsinn.torg.codex.data.model.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@SuppressWarnings("unused")
public interface VehicleRepository extends JpaRepository<Vehicle, UUID> {

    Optional<Vehicle> findByNameIgnoreCase(String name);

    List<Vehicle> findByNameContainingIgnoreCase(String namePart);

    List<Vehicle> findByType(String type);

    @Query("SELECT v FROM Vehicle v WHERE :cosm MEMBER OF v.cosms")
    List<Vehicle> findByCosm(@Param("cosm") String cosm);

    List<Vehicle> findBySize(String size);

    List<Vehicle> findByUnique(boolean unique);

    List<Vehicle> findByClearanceLevel(ClearanceLevel clearanceLevel);

    @Query("SELECT v FROM Vehicle v WHERE :product MEMBER OF v.products")
    List<Vehicle> findByProduct(@Param("product") String product);
}
