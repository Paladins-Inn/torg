/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data;

import de.paladinsinn.torg.cen.data.adapter.JpaArticleHistoryAdapter;
import de.paladinsinn.torg.cen.data.adapter.JpaArticlePersistenceAdapter;
import de.paladinsinn.torg.cen.data.adapter.JpaCampaignPersistenceAdapter;
import de.paladinsinn.torg.cen.data.adapter.JpaSourcePersistenceAdapter;
import de.paladinsinn.torg.cen.data.mapper.ArticleEntityMapper;
import de.paladinsinn.torg.cen.data.mapper.CampaignEntityMapper;
import de.paladinsinn.torg.cen.data.mapper.SourceEntityMapper;
import de.paladinsinn.torg.cen.data.repository.CenArticleRepository;
import de.paladinsinn.torg.cen.data.repository.CenCampaignRepository;
import de.paladinsinn.torg.cen.data.repository.CenSourceRepository;
import de.paladinsinn.torg.core.persistence.history.ChangeLog;
import de.paladinsinn.torg.core.persistence.history.Revisions;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Spring configuration of the persistence of Core Earth News, imported by {@link EnableCenData} (ADR-065): the
 * entities, the repositories, the mappers, and the two persistence adapters.
 */
@Configuration
@ComponentScan({"de.paladinsinn.torg.cen.data.mapper"})
@EntityScan({"de.paladinsinn.torg.cen.data.model"})
@EnableJpaRepositories({"de.paladinsinn.torg.cen.data.repository"})
public class CenDataConfiguration {
    /**
     * @param repository the repository of the source copies.
     * @param mapper     the mapper of the source copies.
     * @return the adapter of the source copies.
     */
    @Bean
    public JpaSourcePersistenceAdapter cenSourcePersistenceAdapter(final CenSourceRepository repository,
                                                                   final SourceEntityMapper mapper) {
        return new JpaSourcePersistenceAdapter(repository, mapper);
    }

    /**
     * @param repository the repository of the articles.
     * @param mapper     the mapper of the articles.
     * @param sources    the repository of the source copies.
     * @param revisions  the revisions of the change log.
     * @return the adapter of the articles.
     */
    @Bean
    public JpaArticlePersistenceAdapter cenArticlePersistenceAdapter(final CenArticleRepository repository,
                                                                     final ArticleEntityMapper mapper,
                                                                     final CenSourceRepository sources,
                                                                     final Revisions revisions) {
        return new JpaArticlePersistenceAdapter(repository, mapper, sources, revisions);
    }

    /**
     * @param repository the repository of the campaign.
     * @param mapper     the mapper.
     * @return the persistence adapter of the copy of the campaign.
     */
    @Bean
    public JpaCampaignPersistenceAdapter cenCampaignPersistenceAdapter(final CenCampaignRepository repository,
                                                                       final CampaignEntityMapper mapper) {
        return new JpaCampaignPersistenceAdapter(repository, mapper);
    }

    /**
     * @param changeLog the change log of torg-persistence.
     * @param mapper    the mapper of the articles.
     * @return the adapter of the change log of the articles.
     */
    @Bean
    public JpaArticleHistoryAdapter cenArticleHistoryAdapter(final ChangeLog changeLog, final ArticleEntityMapper mapper) {
        return new JpaArticleHistoryAdapter(changeLog, mapper);
    }
}
