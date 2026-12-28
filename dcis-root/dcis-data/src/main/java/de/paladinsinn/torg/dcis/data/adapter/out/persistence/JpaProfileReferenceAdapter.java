/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.in.ProfilePurgeCommand.ReleasedReferences;
import de.paladinsinn.torg.dcis.application.port.out.ProfileReferencePort;
import jakarta.persistence.EntityManager;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * JPA implementation of the {@link ProfileReferencePort}: bulk statements in native SQL, because the entities map the
 * creator and the commanders as not updatable and the parties and blocklist entries as element collections. The
 * statements name no schema; the configuration of the data source sets it (ADR-047). They flush the persistence
 * context first and clear it afterwards, so no stale entity overwrites a released reference.
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 *
 * @author klenkes74
 * @since 4.1.0
 */
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaProfileReferenceAdapter implements ProfileReferencePort {
    /** The owner types of the history entries that belong to a user profile (ADR-053). */
    private static final String PROFILE_OWNER_TYPES = "('USER_PROFILE', 'HANDLER', 'COMMANDER', 'JUDGE', 'ORGA')";

    @NonNull
    private final EntityManager entityManager;

    @Override
    @Transactional
    public ReleasedReferences release(final UUID profileId, final String data, final OffsetDateTime modified) {
        entityManager.flush();
        int history = update("UPDATE history_entry SET creator_profile_id = NULL,"
                // A legal entry holds no data of the person: it keeps its text and its times (ADR-053).
                + " data = CASE WHEN legal THEN data ELSE :data END,"
                + " modified = CASE WHEN legal THEN modified ELSE :modified END"
                + " WHERE creator_profile_id = :profile OR (owner_type IN " + PROFILE_OWNER_TYPES
                + " AND owner_id = :profile)", profileId, data, modified);
        int commanders = update("UPDATE dcis_briefing SET commander_profile_id = NULL"
                + " WHERE commander_profile_id = :profile", profileId)
                + update("UPDATE dcis_report SET commander_profile_id = NULL WHERE commander_profile_id = :profile",
                profileId);
        int arbitrations = update("UPDATE dcis_arbitration SET judge_profile_id = NULL, judge_assigned_at = NULL"
                + " WHERE judge_profile_id = :profile", profileId)
                + update("UPDATE dcis_arbitration SET started_by_profile_id = NULL"
                + " WHERE started_by_profile_id = :profile", profileId)
                + update("UPDATE dcis_arbitration SET subject_first_profile_id = NULL"
                + " WHERE subject_first_profile_id = :profile", profileId)
                + update("UPDATE dcis_arbitration SET subject_second_profile_id = NULL"
                + " WHERE subject_second_profile_id = :profile", profileId);
        int parties = update("DELETE FROM dcis_arbitration_party WHERE profile_id = :profile", profileId);
        int blocks = update("DELETE FROM dcis_arbitration_block"
                + " WHERE first_profile_id = :profile OR second_profile_id = :profile", profileId)
                + update("UPDATE dcis_arbitration_block SET added_by_profile_id = NULL"
                + " WHERE added_by_profile_id = :profile", profileId);
        entityManager.clear();
        log.debug("Released the references to a user profile. profile={}, history={}, commanders={},"
                + " arbitrations={}, parties={}, blocks={}", profileId, history, commanders, arbitrations, parties,
                blocks);
        return new ReleasedReferences(history, commanders, arbitrations, parties, blocks);
    }

    private int update(final String sql, final UUID profileId) {
        return entityManager.createNativeQuery(sql).setParameter("profile", profileId).executeUpdate();
    }

    private int update(final String sql, final UUID profileId, final String data, final OffsetDateTime modified) {
        return entityManager.createNativeQuery(sql).setParameter("profile", profileId).setParameter("data", data)
                .setParameter("modified", modified).executeUpdate();
    }
}
