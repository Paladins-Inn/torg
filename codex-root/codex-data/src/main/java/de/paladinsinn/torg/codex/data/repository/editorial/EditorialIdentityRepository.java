/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.repository.editorial;

import de.paladinsinn.torg.codex.data.model.EditorialIdentity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EditorialIdentityRepository extends JpaRepository<EditorialIdentity, UUID> {
    Optional<EditorialIdentity> findByIssuerAndSubject(String issuer, String subject);

    boolean existsByDisplayName(String displayName);

    boolean existsByDisplayNameAndIdNot(String displayName, UUID id);

    List<EditorialIdentity> findAllByClosedAtIsNullOrderByDisplayNameAscIdAsc();

    @Modifying
    @Query("""
            update EditorialIdentity i set i.closedAt=coalesce(i.closedAt,:now),
            i.purgeAfter=coalesce(i.purgeAfter,:deadline) where i.id=:account
            """)
    int close(UUID account, Instant now, Instant deadline);

    @Modifying
    @Query("update EditorialIdentity i set i.retentionHold=:held where i.id=:account")
    int setHold(UUID account, boolean held);

    @Modifying
    @Query("delete EditorialIdentity i where i.retentionHold=false and i.closedAt is not null and i.purgeAfter <= :now")
    int purge(Instant now);
}
