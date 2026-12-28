/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.NewsConsentRepeat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Spring Data repository of the planned repetitions of the events of changed consents (ADR-041).
 *
 * @author klenkes74
 * @since 4.2.0
 */
public interface NewsConsentRepeatRepository extends JpaRepository<NewsConsentRepeat, UUID> {
    /** A new plan replaces the plan of the operative. */
    String REPLACE = " ON CONFLICT (operative_id) DO UPDATE SET changed_at = excluded.changed_at,"
            + " next_at = excluded.next_at";

    /**
     * Stores a plan in one statement, so a plan that the job moves on or deletes at the same moment cannot make it fail.
     *
     * @param operative the id of the operative.
     * @param changed   the time of the change of the consent.
     * @param next      the time of the first repetition.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = "INSERT INTO dcis_news_consent_repeat (operative_id, changed_at, next_at)"
            + " VALUES (:operative, :changed, :next)" + REPLACE)
    void plan(@Param("operative") UUID operative, @Param("changed") Instant changed, @Param("next") Instant next);

    /**
     * Plans the repetitions for every operative with a consent. The rows are locked in the order of the ids.
     *
     * @param now the time that the repetitions count from; the first one is due at once.
     * @return the number of operatives with a consent.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = "INSERT INTO dcis_news_consent_repeat (operative_id, changed_at, next_at)"
            + " SELECT id, CAST(:now AS timestamptz), CAST(:now AS timestamptz) FROM dcis_operative"
            + " WHERE news_consent_since IS NOT NULL AND news_consent_declaration IS NOT NULL ORDER BY id" + REPLACE)
    int planAll(@Param("now") Instant now);

    /**
     * @param now the time of the run.
     * @return the ids of the operatives with a due repetition, the longest waiting one first.
     */
    @Query("SELECT r.operative FROM NewsConsentRepeat r WHERE r.next <= :now ORDER BY r.next, r.operative")
    List<UUID> findDue(@Param("now") Instant now);

    /**
     * @param operative the id of the operative.
     * @param due       the time of the repetition as the caller read it.
     * @param next      the time of the next repetition.
     * @return one if the caller takes the repetition, zero if somebody else was faster.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE NewsConsentRepeat r SET r.next = :next WHERE r.operative = :operative AND r.next = :due")
    int moveOn(@Param("operative") UUID operative, @Param("due") Instant due, @Param("next") Instant next);

    /**
     * @param operative the id of the operative.
     * @param due       the time of the last repetition as the caller read it.
     * @return one if the caller takes the repetition, zero if somebody else was faster.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM NewsConsentRepeat r WHERE r.operative = :operative AND r.next = :due")
    int finish(@Param("operative") UUID operative, @Param("due") Instant due);
}
