/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.repository;

import de.paladinsinn.torg.cen.data.model.SourceEntity;
import de.paladinsinn.torg.cen.data.model.SourceKey;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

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
            + " and (s.newsConsent is null or s.newsConsent = true) and lower(s.name) like concat('%', :text, '%')"
            + " and (s.key.kind = 'DECISION_POINT'"
            + " or (s.key.kind = 'MISSION' and s.dcisPublished = true)"
            + " or (s.key.kind = 'NOTE_TO_OPERATIVES' and s.happened <= :now)"
            + " or exists (select 1 from SourceEntity f join f.factions fs where f.key = s.key and fs in :factions))"
            + " order by s.name")
    List<SourceEntity> searchLinkable(@Param("text") String text, @Param("factions") Collection<String> factions,
                                      @Param("now") Instant now, Pageable page);

    /**
     * Deletes the source copies without article whose last event came before the given time, but not the copy of an
     * operative that an article links to; the factions go by the
     * cascade of the database.
     *
     * @param before the end of the retention.
     * @return the number of deleted source copies.
     */
    @Modifying(clearAutomatically = true)
    @Query(nativeQuery = true, value = "DELETE FROM cen_source s WHERE s.received < :before AND NOT EXISTS"
            + " (SELECT 1 FROM cen_article a WHERE a.source_kind = s.kind AND a.source_id = s.source_id)"
            + " AND NOT (s.kind = 'OPERATIVE' AND EXISTS (SELECT 1 FROM cen_article_variant v"
            + " WHERE lower(v.title || v.teaser || v.text) LIKE '%/operative/' || s.source_id || '%'))")
    int deleteWithoutArticlesReceivedBefore(@Param("before") Instant before);
}
