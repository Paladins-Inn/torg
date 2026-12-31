/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events.cloud;

import de.paladinsinn.torg.cen.application.port.out.ArticleDeletionEventPort;
import de.paladinsinn.torg.cen.application.port.out.ArticleEventPort;
import de.paladinsinn.torg.cen.application.port.out.ArticleKey;
import de.paladinsinn.torg.cen.application.port.out.PublishedArticle;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.event.ArticleChanged;
import de.paladinsinn.torg.cen.domain.event.ArticlesDeleted;
import de.paladinsinn.torg.core.application.image.ImageUrls;
import de.paladinsinn.torg.core.events.api.EventSender;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.UUID;

/**
 * The adapter of the events of the articles (ADR-003, ADR-065). The events of the editor pages ({@link ArticleChanged},
 * {@link ArticlesDeleted}) stay inside CEN: it publishes them as local Spring events at once. The announcements to other
 * systems become the events {@code cen.article.<event>} of the event catalogue.
 *
 * <p>The announcements go through {@link EventSender} after the commit of the use case and are dropped on a rollback;
 * without a transaction they go at once. The auto-forward of {@code torg-events} cannot send them, because it skips
 * every event that a received DCIS event causes, and a DCIS event can change what a reader sees of an article.</p>
 *
 * <p>The events {@code released} and {@code updated} carry the absolute addresses of the page and the images. While
 * {@code cen.public-base-url} is empty, they are not sent, and a warning is logged instead: without the addresses, a
 * receiver could not resolve the images of the texts. The events {@code withdrawn} and {@code deleted} carry only
 * identifiers and are always sent. Logs name the article by its id, never its texts.</p>
 */
@Slf4j
public class ArticleCloudEvents implements ArticleEventPort, ArticleDeletionEventPort {
    /** The path of the detail page of an article, followed by its id. */
    static final String NEWS_PATH = "/news/";

    private final ApplicationEventPublisher publisher;
    private final EventSender sender;
    private final String baseUrl;
    private final String pageLanguageParameter;

    /**
     * @param publisher             the publisher of the local events.
     * @param sender                the sender of the events to other systems.
     * @param publicBaseUrl         the public base URL of CEN ({@code cen.public-base-url}); empty or {@code null} if
     *                              not configured.
     * @param pageLanguageParameter the query parameter that shows a page in a language once
     *                              ({@code torg.i18n.page-param-name}).
     */
    public ArticleCloudEvents(final ApplicationEventPublisher publisher, final EventSender sender,
                              final String publicBaseUrl, final String pageLanguageParameter) {
        this.publisher = Objects.requireNonNull(publisher, "publisher");
        this.sender = Objects.requireNonNull(sender, "sender");
        this.baseUrl = normalise(publicBaseUrl);
        this.pageLanguageParameter = Objects.requireNonNull(pageLanguageParameter, "pageLanguageParameter");
    }

    private static String normalise(final String url) {
        String stripped = Objects.toString(url, "").strip();
        while (stripped.endsWith("/")) {
            stripped = stripped.substring(0, stripped.length() - 1);
        }
        return stripped;
    }

    @Override
    public void publish(final ArticleChanged event) {
        publisher.publishEvent(event);
    }

    @Override
    public void publish(final ArticlesDeleted event) {
        publisher.publishEvent(event);
    }

    @Override
    public void released(final PublishedArticle article) {
        if (addressable(article)) {
            send(new ArticleReleasedV1(data(article)));
        }
    }

    @Override
    public void updated(final PublishedArticle article) {
        if (addressable(article)) {
            send(new ArticleUpdatedV1(data(article)));
        }
    }

    @Override
    public void withdrawn(final ArticleKey article) {
        send(new ArticleWithdrawnV1(key(article)));
    }

    @Override
    public void deleted(final ArticleKey article) {
        send(new ArticleDeletedV1(key(article)));
    }

    private boolean addressable(final PublishedArticle article) {
        if (baseUrl.isEmpty()) {
            log.warn("Event of an article not sent: cen.public-base-url is empty. article={}", article.id());
            return false;
        }
        return true;
    }

    private void send(final Object event) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sender.send(event);
                }
            });
        } else {
            sender.send(event);
        }
    }

    private ArticleData data(final PublishedArticle article) {
        String page = baseUrl + NEWS_PATH + article.id();
        return new ArticleData(article.id(), article.version(), article.faction(), article.source().kind(),
                article.source().id(), article.ced(), time(article.happened()), time(article.released()), page,
                article.titleImage(),
                article.images().stream().map(image -> new ArticleData.ImageData(image, image(image))).toList(),
                article.variants().stream().map(variant -> variant(variant, page)).toList(), article.aiLabelHidden(),
                article.authors());
    }

    private ArticleData.VariantData variant(final ArticleVariant variant, final String page) {
        return new ArticleData.VariantData(variant.language(), variant.title(), variant.teaser(), variant.text(),
                variant.titleImageAlt(), page + "?" + pageLanguageParameter + "=" + variant.language(),
                variant.aiAssisted());
    }

    private String image(final UUID image) {
        return baseUrl + ImageUrls.urlOf(image);
    }

    private static ArticleKeyData key(final ArticleKey article) {
        return new ArticleKeyData(article.id(), article.version(), article.faction(), article.source().kind(),
                article.source().id());
    }

    private static OffsetDateTime time(final Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }
}
