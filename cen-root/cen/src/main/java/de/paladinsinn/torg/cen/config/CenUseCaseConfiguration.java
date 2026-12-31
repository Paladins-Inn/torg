/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.config;

import de.paladinsinn.torg.cen.application.port.in.ArticleLinkCommand;
import de.paladinsinn.torg.cen.application.port.in.CampaignEventCommand;
import de.paladinsinn.torg.cen.application.port.in.ExpiryCommand;
import de.paladinsinn.torg.cen.application.port.in.SourceEventCommand;
import de.paladinsinn.torg.cen.application.port.out.ArticleDeletionEventPort;
import de.paladinsinn.torg.cen.application.port.out.ArticleEventPort;
import de.paladinsinn.torg.cen.application.port.out.ArticleHistoryPort;
import de.paladinsinn.torg.cen.application.port.out.ArticleLinks;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.CampaignPersistencePort;
import de.paladinsinn.torg.cen.application.port.out.DraftTemplates;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.application.service.ArticleDeletionService;
import de.paladinsinn.torg.cen.application.service.ArticleEditorService;
import de.paladinsinn.torg.cen.application.service.ArticleHistoryService;
import de.paladinsinn.torg.cen.application.service.ArticleLinkService;
import de.paladinsinn.torg.cen.application.service.CampaignEventService;
import de.paladinsinn.torg.cen.application.service.ExpiryService;
import de.paladinsinn.torg.cen.application.service.NewsQueryService;
import de.paladinsinn.torg.cen.application.service.SourceIngestionService;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.LinkPolicy;
import de.paladinsinn.torg.cen.drafts.MessageSourceDraftTemplates;
import de.paladinsinn.torg.cen.events.DcisEventListener;
import de.paladinsinn.torg.cen.events.DcisEventMapper;
import de.paladinsinn.torg.cen.events.cloud.ArticleCloudEvents;
import de.paladinsinn.torg.cen.jobs.ExpiryJob;
import de.paladinsinn.torg.cen.links.RenderedArticleLinks;
import de.paladinsinn.torg.cen.links.UnreadArticleLinks;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.events.api.EventSender;
import de.paladinsinn.torg.core.i18n.TorgI18nProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.UUID;

/**
 * Wires the framework-free use cases of Core Earth News with their adapters (ADR-005, ADR-065). The transactions of
 * the use cases come from {@code torg-persistence}: a method of a {@code *Command} port runs read-write, a method of a
 * {@code *Query} port read-only (ADR-049).
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CenProperties.class)
public class CenUseCaseConfiguration {
    /** The resource bundle of the draft templates. */
    public static final String DRAFT_BUNDLE = "i18n/cen-drafts";

    /**
     * @return the clock of the use cases.
     */
    @Bean
    public Clock cenClock() {
        return Clock.systemUTC();
    }

    /**
     * @param properties the configuration.
     * @return the faction catalogue; the start fails without {@code delphi-council}.
     */
    @Bean
    public FactionCatalogue cenFactionCatalogue(final CenProperties properties) {
        return new FactionCatalogue(properties.getFactions());
    }

    /**
     * @param properties the configuration.
     * @return the link rules.
     */
    @Bean
    public LinkPolicy cenLinkPolicy(final CenProperties properties) {
        return new LinkPolicy(properties.getDcisBaseUrl(), properties.getCodexBaseUrl());
    }

    /**
     * @return the draft templates of the resource bundle {@value #DRAFT_BUNDLE}.
     */
    @Bean
    public DraftTemplates cenDraftTemplates() {
        ResourceBundleMessageSource messages = new ResourceBundleMessageSource();
        messages.setBasename(DRAFT_BUNDLE);
        messages.setDefaultEncoding(StandardCharsets.UTF_8.name());
        messages.setFallbackToSystemLocale(false);
        return new MessageSourceDraftTemplates(messages);
    }

    /**
     * @param sources   the source copies.
     * @param articles  the articles.
     * @param campaigns the copy of the campaign.
     * @param templates the draft templates.
     * @param factions  the faction catalogue.
     * @param clock     the clock.
     * @param links     the links of the rendered articles.
     * @param events    the announcements of the released articles to other systems.
     * @return the ingestion of the DCIS events.
     */
    @Bean
    public SourceIngestionService cenSourceIngestion(final SourcePersistencePort sources,
                                                     final ArticlePersistencePort articles,
                                                     final CampaignPersistencePort campaigns,
                                                     final DraftTemplates templates, final FactionCatalogue factions,
                                                     final Clock clock, final ArticleLinks links,
                                                     final ArticleEventPort events) {
        return new SourceIngestionService(sources, articles, campaigns, templates, factions, clock, UUID::randomUUID,
                links, events);
    }

    /**
     * @param campaigns the copy of the campaign.
     * @return the use case of the campaign events.
     */
    @Bean
    public CampaignEventService cenCampaignEvents(final CampaignPersistencePort campaigns) {
        return new CampaignEventService(campaigns);
    }

    /**
     * @param renderer the renderer of the pages.
     * @return the links of the rendered articles.
     */
    @Bean
    public ArticleLinks cenArticleLinks(final ArticleRenderer renderer) {
        return new RenderedArticleLinks(renderer);
    }

    /**
     * @param articles the articles.
     * @param sources  the source copies.
     * @param links    the links of the rendered articles.
     * @param clock    the clock.
     * @return the use case that reads the links of the articles stored before their links were.
     */
    @Bean
    public ArticleLinkService cenArticleLinkService(final ArticlePersistencePort articles,
                                                    final SourcePersistencePort sources, final ArticleLinks links,
                                                    final Clock clock) {
        return new ArticleLinkService(articles, sources, links, clock);
    }

    /**
     * @param links the use case.
     * @return the step of the start that reads the missing links.
     */
    @Bean
    public UnreadArticleLinks cenUnreadArticleLinks(final ArticleLinkCommand links) {
        return new UnreadArticleLinks(links);
    }

    /**
     * @param articles   the articles.
     * @param sources    the source copies.
     * @param clock      the clock.
     * @param properties the configuration.
     * @return the expiry of drafts and source copies.
     */
    @Bean
    public ExpiryService cenExpiry(final ArticlePersistencePort articles, final SourcePersistencePort sources,
                                   final Clock clock, final CenProperties properties) {
        return new ExpiryService(articles, sources, clock, properties.getDrafts().getExpiry(),
                properties.getSources().getRetention());
    }

    /**
     * The local events reach their listeners synchronously, in the thread and the transaction of the use case; the
     * events to other systems go after the commit (ADR-003).
     *
     * @param publisher  the publisher of the local events.
     * @param sender     the sender of the events to other systems.
     * @param properties the configuration, for the public base URL.
     * @param i18n       the configuration of the languages, for the parameter of the page language.
     * @return the events of the changes and the deletions of the articles.
     */
    @Bean
    public ArticleCloudEvents cenArticleEvents(final ApplicationEventPublisher publisher, final EventSender sender,
                                               final CenProperties properties, final TorgI18nProperties i18n) {
        return new ArticleCloudEvents(publisher, sender, properties.getPublicBaseUrl(), i18n.getPageParamName());
    }

    /**
     * @param articles the articles.
     * @param sources  the source copies.
     * @param factions the faction catalogue.
     * @param links    the link rules.
     * @param clock    the clock.
     * @param properties the configuration, for the lifetime of the drafts.
     * @param articleLinks the links of the rendered articles.
     * @param events   the events of the changes.
     * @return the use cases of the editors.
     */
    @Bean
    public ArticleEditorService cenArticleEditor(final ArticlePersistencePort articles,
                                                 final SourcePersistencePort sources,
                                                 final FactionCatalogue factions, final LinkPolicy links,
                                                 final Clock clock, final CenProperties properties,
                                                 final ArticleLinks articleLinks,
                                                 final ArticleEventPort events) {
        return new ArticleEditorService(articles, sources, factions, links, clock,
                properties.getDrafts().getExpiry(), articleLinks, events);
    }

    /**
     * @param articles the articles.
     * @param events   the events of the deletions.
     * @return the use case that deletes whole articles.
     */
    @Bean
    public ArticleDeletionService cenArticleDeletion(final ArticlePersistencePort articles,
                                                     final ArticleDeletionEventPort events) {
        return new ArticleDeletionService(articles, events);
    }

    /**
     * @param articles the articles.
     * @param history  the change log of the articles.
     * @return the use case of the changes of an article.
     */
    @Bean
    public ArticleHistoryService cenArticleHistory(final ArticlePersistencePort articles,
                                                   final ArticleHistoryPort history) {
        return new ArticleHistoryService(articles, history);
    }

    /**
     * @param articles   the articles.
     * @param sources    the source copies.
     * @param campaigns  the copy of the campaign.
     * @param factions   the faction catalogue.
     * @param clock      the clock.
     * @param properties the configuration.
     * @return the public pages.
     */
    @Bean
    public NewsQueryService cenNewsQuery(final ArticlePersistencePort articles, final SourcePersistencePort sources,
                                         final CampaignPersistencePort campaigns,
                                         final FactionCatalogue factions, final Clock clock,
                                         final CenProperties properties) {
        return new NewsQueryService(articles, sources, campaigns, factions, clock, properties.getTicker().getSize(),
                new SecureRandom());
    }

    /**
     * @param ingestion the ingestion of the DCIS events.
     * @param campaigns  the use case of the campaign.
     * @param mapper    the mapper of the event data.
     * @return the listener of the DCIS events of the subscription {@code dcis-events}.
     */
    @Bean
    public DcisEventListener cenDcisEventListener(final SourceEventCommand ingestion,
                                                  final CampaignEventCommand campaigns,
                                                  final DcisEventMapper mapper) {
        return new DcisEventListener(ingestion, campaigns, mapper);
    }

    /**
     * @param expiry the expiry use case.
     * @return the daily expiry job.
     */
    @Bean
    public ExpiryJob cenExpiryJob(final ExpiryCommand expiry) {
        return new ExpiryJob(expiry);
    }
}
