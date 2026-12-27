/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.account;

import de.paladinsinn.torg.codex.application.port.out.FormerIdentityPort;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Deletes the rows of {@code torg_editorial_identity} of purged user profiles (ADR-064) in native SQL, so the account
 * jobs need no entity of the catalog; for the same reason, the adapter stands apart from the catalog persistence. The
 * statements name no schema; the configuration of the data source sets it (ADR-047).
 */
@Repository
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaFormerIdentityAdapter implements FormerIdentityPort {
    private static final String FORMER = "torg_editorial_identity";
    private static final String PROFILES = "torg_user_profile";

    private final EntityManager entities;

    @Override
    @Transactional
    public int delete(final UUID profile) {
        return exists(FORMER) ? entities.createNativeQuery("DELETE FROM torg_editorial_identity WHERE id = :profile")
                .setParameter("profile", profile).executeUpdate() : 0;
    }

    @Override
    @Transactional
    public int deleteExpired(final Instant now) {
        return exists(FORMER) && exists(PROFILES) ? entities.createNativeQuery(
                "DELETE FROM torg_editorial_identity f WHERE f.closed_at IS NOT NULL AND NOT f.retention_hold"
                        + " AND f.purge_after <= :now AND NOT EXISTS (SELECT 1 FROM torg_user_profile p"
                        + " WHERE p.id = f.id OR (p.issuer = f.issuer AND p.subject = f.subject))")
                .setParameter("now", now).executeUpdate() : 0;
    }

    private boolean exists(final String table) {
        return (Boolean) entities.createNativeQuery("SELECT to_regclass(:table) IS NOT NULL", Boolean.class)
                .setParameter("table", table).getSingleResult();
    }
}
