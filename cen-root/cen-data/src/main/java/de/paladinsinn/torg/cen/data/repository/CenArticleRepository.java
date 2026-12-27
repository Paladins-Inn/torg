/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.repository;

import de.paladinsinn.torg.cen.data.model.ArticleEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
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
     * @param faction the slug of the faction.
     * @return the articles of the faction.
     */
    List<ArticleEntity> findByFaction(String faction);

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
}
