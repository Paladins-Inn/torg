/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.NewsConsentEvidence;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data repository of the evidences of the consents to the naming of operatives (ADR-041).
 *
 * @author klenkes74
 * @since 4.2.0
 */
public interface NewsConsentEvidenceRepository extends JpaRepository<NewsConsentEvidence, UUID>,
        JpaSpecificationExecutor<NewsConsentEvidence> {
    /**
     * Locks a user profile until the end of the transaction, so its account cannot be closed in the meantime.
     *
     * @param profile the id of the user profile.
     * @return whether the account is open; empty without such a profile.
     */
    @Query(value = "SELECT closed_at IS NULL FROM torg_user_profile WHERE id = :profile FOR SHARE", nativeQuery = true)
    Optional<Boolean> lockProfile(@Param("profile") UUID profile);

    /**
     * @param operative the id of the operative.
     * @param ended     the time of the end.
     * @return the number of changed evidences.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE NewsConsentEvidence e SET e.ended = :ended WHERE e.operative = :operative AND e.ended IS NULL")
    int end(@Param("operative") UUID operative, @Param("ended") OffsetDateTime ended);

    /**
     * @param id   the id of the evidence.
     * @param held the time since which the deletion is held.
     * @return the number of changed evidences: zero if the evidence is held already.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE NewsConsentEvidence e SET e.heldSince = :held WHERE e.id = :id AND e.heldSince IS NULL")
    int hold(@Param("id") UUID id, @Param("held") OffsetDateTime held);

    /**
     * @param id the id of the evidence.
     * @return the number of changed evidences: zero if nobody holds the evidence.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE NewsConsentEvidence e SET e.heldSince = NULL WHERE e.id = :id AND e.heldSince IS NOT NULL")
    int release(@Param("id") UUID id);

    /**
     * @param profile     the id of the user profile.
     * @param deleted     the time of its deletion.
     * @param deleteAfter the end of the retention.
     * @return the number of evidences of the profile.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE NewsConsentEvidence e SET e.profileDeleted = :deleted, e.deleteAfter = :deleteAfter"
            + " WHERE e.profile = :profile")
    int startRetention(@Param("profile") UUID profile, @Param("deleted") OffsetDateTime deleted,
                       @Param("deleteAfter") OffsetDateTime deleteAfter);

    /**
     * @param now the time of the run.
     * @return the ids of the evidences whose retention is over and that nobody holds.
     */
    @Query("SELECT e.id FROM NewsConsentEvidence e WHERE e.deleteAfter <= :now AND e.heldSince IS NULL"
            + " ORDER BY e.deleteAfter, e.id")
    List<UUID> findDue(@Param("now") OffsetDateTime now);

    /**
     * @param id  the id of the evidence.
     * @param now the time of the run.
     * @return the number of deleted evidences.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM NewsConsentEvidence e WHERE e.id = :id AND e.deleteAfter <= :now AND e.heldSince IS NULL")
    int deleteDue(@Param("id") UUID id, @Param("now") OffsetDateTime now);
}
