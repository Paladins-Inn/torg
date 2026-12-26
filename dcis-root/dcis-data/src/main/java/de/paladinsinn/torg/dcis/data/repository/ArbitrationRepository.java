/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.Arbitration;
import de.paladinsinn.torg.dcis.data.model.ArbitrationBlock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Spring Data repository of the arbitrations; the searches use {@link ArbitrationSpecifications}.
 */
public interface ArbitrationRepository extends JpaRepository<Arbitration, UUID>, JpaSpecificationExecutor<Arbitration> {
    /**
     * @param judge the id of the user profile of a judge.
     * @return the active arbitrations (neither deleted nor concluded) of the judge, the oldest first.
     */
    List<Arbitration> findByJudgeAndDeletedIsNullAndJudgmentIsNullOrderByCreatedAscIdAsc(UUID judge);

    /**
     * @param profiles the ids of user profiles.
     * @return the blocklist entries of the active arbitrations (neither deleted nor concluded) that name at least one
     *         of the profiles.
     */
    @Query("""
            SELECT b FROM Arbitration a JOIN a.blocklist b
            WHERE a.deleted IS NULL AND a.judgment IS NULL AND (b.first IN :profiles OR b.second IN :profiles)
            """)
    List<ArbitrationBlock> findActiveBlocksOf(@Param("profiles") Collection<UUID> profiles);

    /**
     * @param judges the ids of the user profiles of judges.
     * @return per judge the latest time of an assignment over all arbitrations, deleted and concluded ones included;
     *         each row holds the judge and the time.
     */
    @Query("""
            SELECT a.judge, MAX(a.judgeAssignedAt) FROM Arbitration a
            WHERE a.judge IN :judges AND a.judgeAssignedAt IS NOT NULL GROUP BY a.judge
            """)
    List<Object[]> lastAssignments(@Param("judges") Collection<UUID> judges);

    /**
     * @param ids the ids of user profiles.
     * @return the id and the name of each active (not deactivated) profile; each row holds the id and the name. The
     *         profiles are the shared profiles of torg-security (ADR-064); a closed account is a deactivated profile.
     */
    @Query(value = "SELECT p.id, p.name FROM torg_user_profile p WHERE p.id IN (:ids) AND p.closed_at IS NULL",
            nativeQuery = true)
    List<Object[]> activeProfileNames(@Param("ids") Collection<UUID> ids);
}
