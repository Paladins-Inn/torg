/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.repository;

import de.paladinsinn.torg.cen.data.model.ArticleEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data repository of the articles (ADR-065).
 */
public interface CenArticleRepository extends JpaRepository<ArticleEntity, UUID> {
    /**
     * @param sourceKind the name of the kind of the source object.
     * @param sourceId   the DCIS id of the source object.
     * @return the articles about the source object.
     */
    List<ArticleEntity> findBySourceKindAndSourceId(String sourceKind, UUID sourceId);

    /**
     * @param operative the id of an operative.
     * @return the articles with a language variant that links to the operative, by id, so every event changes them in one
     *         order.
     */
    @Query("select a from ArticleEntity a where array_contains(a.linkedOperatives, :operative) order by a.id")
    List<ArticleEntity> findLinkingTo(@Param("operative") UUID operative);

    /**
     * @return the ids of the articles whose links are not read yet.
     */
    @Query("select a.id from ArticleEntity a where a.linkedOperatives is null order by a.id")
    List<UUID> findWithUnreadLinks();

    /**
     * Locks an article whose links are not read yet. A parallel call waits and then sees that they are.
     *
     * @param id the id of the article.
     * @return the article; empty if its links are read.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from ArticleEntity a where a.id = :id and a.linkedOperatives is null")
    Optional<ArticleEntity> lockWithUnreadLinks(@Param("id") UUID id);

    /** The condition of the filter of the work list. */
    String FILTER = " where a.faction = :faction and a.state in :states and a.sourceKind in :kinds"
            + " and (:notice = false or a.notice is not null)";

    /**
     * Finds a page of the work list of the editors, by the state in the order of its publication, then the latest change
     * first; the id makes the order unique, so no article is missing or doubled between two pages.
     *
     * @param faction the slug of the faction.
     * @param states  the names of the states.
     * @param kinds   the names of the kinds of the source object.
     * @param notice  whether only articles with a notice count.
     * @param page    the page.
     * @return the articles of the page.
     */
    @Query("select a from ArticleEntity a" + FILTER + " order by case a.state when 'DRAFT' then 0 when 'IN_EDIT' then 1"
            + " when 'RELEASED' then 2 else 3 end, a.modified desc, a.id")
    List<ArticleEntity> findPage(@Param("faction") String faction, @Param("states") Collection<String> states,
                                 @Param("kinds") Collection<String> kinds, @Param("notice") boolean notice,
                                 Pageable page);

    /**
     * Counts the articles of the work list by state.
     *
     * @param faction the slug of the faction.
     * @param states  the names of the states.
     * @param kinds   the names of the kinds of the source object.
     * @param notice  whether only articles with a notice count.
     * @return the states with their number of articles; a state without articles is missing.
     */
    @Query("select a.state as state, count(a) as articles from ArticleEntity a" + FILTER + " group by a.state")
    List<StateCount> countByState(@Param("faction") String faction, @Param("states") Collection<String> states,
                                  @Param("kinds") Collection<String> kinds, @Param("notice") boolean notice);

    /** The number of articles in a state. */
    interface StateCount {
        /**
         * @return the name of the state.
         */
        String getState();

        /**
         * @return the number of articles.
         */
        long getArticles();
    }

    /**
     * @param faction the slug of the faction.
     * @param state   the name of the state.
     * @return the articles of the faction in the state.
     */
    List<ArticleEntity> findByFactionAndState(String faction, String state);

    /**
     * @param state the name of the state.
     * @return the articles in the state that no editor changed.
     */
    List<ArticleEntity> findByStateAndEditedFalse(String state);

    /**
     * Deletes an article in one statement if it still has the version; its variants and images go by the cascade of the
     * database. The statement waits for a parallel change and then sees its new version.
     *
     * @param id      the id of the article.
     * @param version the expected version.
     * @return the number of deleted articles, 0 or 1.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = "DELETE FROM cen_article WHERE id = :id AND version = :version")
    int deleteVersion(@Param("id") UUID id, @Param("version") int version);

    /**
     * @param profile the id of a user profile.
     * @return the ids of the articles that name the profile as an author (ADR-071).
     */
    @Query(nativeQuery = true, value = "SELECT DISTINCT article_id FROM cen_article_author WHERE profile_id = :profile")
    List<UUID> findAuthoredBy(@Param("profile") UUID profile);

    /**
     * Removes the reference to a purged profile from its author entries; the names stay (ADR-071).
     *
     * @param profile the id of the user profile.
     * @return the number of changed entries.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = "UPDATE cen_article_author SET profile_id = NULL WHERE profile_id = :profile")
    int releaseAuthor(@Param("profile") UUID profile);

    /** The articles whose former states were about an operative or linked to it, deleted articles included. */
    String FORMERLY_NAMING = " IN (SELECT id FROM cen_article_aud WHERE source_kind = 'OPERATIVE' AND source_id = :operative"
            + " OR :operative = ANY(linked_operatives))";

    /**
     * Deletes the former images of an article.
     *
     * @param id the id of the article.
     */
    @Modifying
    @Query(nativeQuery = true, value = "DELETE FROM cen_article_image_aud WHERE article_id = :id")
    void deleteFormerImages(@Param("id") UUID id);

    /**
     * Deletes the former language variants of an article.
     *
     * @param id the id of the article.
     */
    @Modifying
    @Query(nativeQuery = true, value = "DELETE FROM cen_article_variant_aud WHERE article_id = :id")
    void deleteFormerVariants(@Param("id") UUID id);

    /**
     * Deletes the former states of an article.
     *
     * @param id the id of the article.
     */
    @Modifying
    @Query(nativeQuery = true, value = "DELETE FROM cen_article_aud WHERE id = :id")
    void deleteFormerStates(@Param("id") UUID id);

    /**
     * Deletes the former images of the articles that named an operative.
     *
     * @param operative the id of the operative.
     */
    @Modifying
    @Query(nativeQuery = true, value = "DELETE FROM cen_article_image_aud WHERE article_id" + FORMERLY_NAMING)
    void deleteFormerImagesNaming(@Param("operative") UUID operative);

    /**
     * Deletes the former language variants of the articles that named an operative.
     *
     * @param operative the id of the operative.
     */
    @Modifying
    @Query(nativeQuery = true, value = "DELETE FROM cen_article_variant_aud WHERE article_id" + FORMERLY_NAMING)
    void deleteFormerVariantsNaming(@Param("operative") UUID operative);

    /**
     * Deletes the former states of the articles that named an operative.
     *
     * @param operative the id of the operative.
     */
    @Modifying
    @Query(nativeQuery = true, value = "DELETE FROM cen_article_aud WHERE id" + FORMERLY_NAMING)
    void deleteFormerStatesNaming(@Param("operative") UUID operative);
}
