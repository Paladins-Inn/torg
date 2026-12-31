/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.repository;

import de.paladinsinn.torg.cen.data.model.SourceEntity;
import de.paladinsinn.torg.cen.data.model.SourceKey;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data repository of the source copies (ADR-065).
 */
public interface CenSourceRepository extends JpaRepository<SourceEntity, SourceKey> {
    /**
     * @param keys the keys.
     * @return the source copies with these keys.
     */
    List<SourceEntity> findByKeyIn(Collection<SourceKey> keys);

    /**
     * Locks source copies against changes ({@code FOR SHARE}), in one order for every caller.
     *
     * @param keys the keys.
     * @return the source copies with these keys, as they are after a parallel change.
     */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select s from SourceEntity s where s.key in :keys order by s.key.kind, s.key.sourceId")
    List<SourceEntity> lockByKeyIn(@Param("keys") Collection<SourceKey> keys);

    /**
     * Locks a source copy for a change.
     *
     * @param key the key.
     * @return the source copy, as it is after a parallel change.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from SourceEntity s where s.key = :key")
    Optional<SourceEntity> lockByKey(@Param("key") SourceKey key);

    /**
     * Searches the source copies that an editor may link (ADR-065): not deleted, no operative without a consent, the
     * name contains the text, and the object is a decision point, a published mission, a note to operatives after its
     * publish date, or an object of one of the factions. It is the rule of {@code SourceObject.isLinkableFor}; a rated
     * decision point needs no own condition, because every decision point is campaign-wide.
     *
     * @param text     the part of the name, in lower case.
     * @param factions the factions of the editor; not empty.
     * @param now      the current time.
     * @param page     the limit.
     * @return the linkable source copies, sorted by name.
     */
    @Query("select s from SourceEntity s where s.deleted is null"
            + " and (s.newsConsent = true or s.newsConsent is null and s.key.kind <> 'OPERATIVE') and lower(s.name) like concat('%', :text, '%')"
            + " and (s.key.kind = 'DECISION_POINT'"
            + " or (s.key.kind = 'MISSION' and s.dcisPublished = true)"
            + " or (s.key.kind = 'NOTE_TO_OPERATIVES' and s.happened <= :now)"
            + " or exists (select 1 from SourceEntity f join f.factions fs where f.key = s.key and fs in :factions))"
            + " order by s.name")
    List<SourceEntity> searchLinkable(@Param("text") String text, @Param("factions") Collection<String> factions,
                                      @Param("now") Instant now, Pageable page);

    /**
     * Deletes the source copies without article whose last event came before the given time, but not the copy of an
     * operative that an article links to or that has a consent, and not the copy of a parent that another copy names;
     * the factions and the teams go by the cascade of the database.
     *
     * @param before the end of the retention.
     * @return the number of deleted source copies.
     */
    @Modifying(clearAutomatically = true)
    @Query(nativeQuery = true, value = "DELETE FROM cen_source s WHERE s.received < :before AND NOT EXISTS"
            + " (SELECT 1 FROM cen_article a WHERE a.source_kind = s.kind AND a.source_id = s.source_id)"
            + " AND NOT (s.kind = 'OPERATIVE' AND (s.news_consent IS TRUE OR EXISTS"
            + " (SELECT 1 FROM cen_article a WHERE s.source_id = ANY(a.linked_operatives))))"
            + " AND NOT EXISTS (SELECT 1 FROM cen_source c WHERE c.parent_id = s.source_id)")
    int deleteWithoutArticlesReceivedBefore(@Param("before") Instant before);

    /**
     * @param parentId the DCIS id of a parent.
     * @return the source copies that name it as their parent.
     */
    List<SourceEntity> findByParentId(UUID parentId);

    /**
     * Removes an operative from the teams of all source copies (ADR-041). The statement writes the rows of the teams
     * only, so it waits for no event that holds the copy of a debrief or report. It keeps the persistence context, so
     * the change log of the articles of the same transaction stays intact; the event of an operative loads no copy of a
     * debrief or report.
     *
     * @param operative the DCIS id of the operative.
     * @return the number of removed rows.
     */
    @Modifying(flushAutomatically = true)
    @Query(nativeQuery = true, value = "DELETE FROM cen_source_team WHERE operative_id = :operative")
    int deleteTeamMember(@Param("operative") UUID operative);

    /**
     * Locks the source copies of operatives for reading until the end of the transaction and tells which of them the DCIS
     * pseudonymised and retired, like {@code SourceObject.isPersonRemoved()}. The statement waits for an event that changes
     * a copy. It reads the flags of the row that it has locked, so an older entity in the persistence context does not count.
     *
     * @param operatives the ids of the operatives; not empty.
     * @return one flag for each found copy, in the order of the ids.
     */
    @Query(nativeQuery = true, value = "SELECT s.pseudonymized IS TRUE AND s.source_deleted IS NOT NULL FROM cen_source s"
            + " WHERE s.kind = 'OPERATIVE' AND s.source_id IN (:operatives) ORDER BY s.source_id FOR SHARE")
    List<Boolean> lockRemovedPersons(@Param("operatives") Collection<UUID> operatives);
}
