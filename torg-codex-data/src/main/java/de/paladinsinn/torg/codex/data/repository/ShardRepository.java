/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.repository;

import de.paladinsinn.torg.codex.data.model.ClearanceLevel;
import de.paladinsinn.torg.codex.data.model.Shard;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@SuppressWarnings("unused")
public interface ShardRepository extends JpaRepository<Shard, UUID> {

    Optional<Shard> findByNameIgnoreCase(String name);

    List<Shard> findByNameContainingIgnoreCase(String namePart);

    @Query("SELECT s FROM Shard s WHERE :cosm MEMBER OF s.cosms")
    List<Shard> findByCosm(@Param("cosm") String cosm);

    List<Shard> findByClearanceLevel(ClearanceLevel clearanceLevel);

    @Query("SELECT s FROM Shard s WHERE :product MEMBER OF s.products")
    List<Shard> findByProduct(@Param("product") String product);
}
