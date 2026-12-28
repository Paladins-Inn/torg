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
