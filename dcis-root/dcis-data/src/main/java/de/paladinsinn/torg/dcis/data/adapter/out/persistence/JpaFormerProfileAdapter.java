/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.out.FormerProfilePort;
import jakarta.persistence.EntityManager;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * JPA implementation of the {@link FormerProfilePort} in native SQL: no entity maps the former tables anymore. The
 * roles and the API keys go with the row of the profile ({@code ON DELETE CASCADE}). The statements name no schema; the
 * configuration of the data source sets it (ADR-047).
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 *
 * @author klenkes74
 * @since 4.1.0
 */
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaFormerProfileAdapter implements FormerProfilePort {
    private static final String FORMER = "dcis_user_profile";
    private static final String PROFILES = "torg_user_profile";

    @NonNull
    private final EntityManager entityManager;

    @Override
    @Transactional
    public int delete(final UUID profileId) {
        return exists(FORMER) ? entityManager.createNativeQuery("DELETE FROM dcis_user_profile WHERE id = :profile")
                .setParameter("profile", profileId).executeUpdate() : 0;
    }

    @Override
    @Transactional
    public int deleteExpired(final Instant now) {
        return exists(FORMER) && exists(PROFILES) ? entityManager.createNativeQuery(
                "DELETE FROM dcis_user_profile f WHERE f.deleted + interval '3 years' <= :now AND NOT EXISTS"
                        + " (SELECT 1 FROM torg_user_profile p WHERE p.id = f.id"
                        + " OR (p.issuer = f.issuer AND p.subject = f.subject))")
                .setParameter("now", now).executeUpdate() : 0;
    }

    private boolean exists(final String table) {
        return (Boolean) entityManager.createNativeQuery("SELECT to_regclass(:table) IS NOT NULL", Boolean.class)
                .setParameter("table", table).getSingleResult();
    }
}
