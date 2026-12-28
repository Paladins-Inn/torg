/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ConcurrentArticleChangeException;
import de.paladinsinn.torg.cen.application.port.in.SourceEventCommand;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.DraftTemplates;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.domain.SourceRef;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Turns the received DCIS events into source copies and drafts (ADR-065).
 *
 * <ol>
 *     <li>An event whose version is lower than the stored one is stale; an event whose fingerprint equals the stored
 *     copy is a repetition. Both change nothing, so a repeated delivery is harmless.</li>
 *     <li>The first event of an object stores its copy and creates a draft for each of its factions of the catalogue;
 *     a decision point creates a draft for every faction. A deleted object creates no draft.</li>
 *     <li>A later event replaces the copy. An unedited draft is rendered again; every other article gets the notice
 *     {@code SOURCE_CHANGED}. A deletion gives every article the notice {@code SOURCE_DELETED}. Nothing is withdrawn.
 *     </li>
 *     <li>When an operative becomes pseudonymised and retired (ADR-041), the DCIS removed the data of a person and ended
 *     the consent: an unedited draft is deleted, and every other article gets the notice {@code SOURCE_PSEUDONYMIZED},
 *     whatever the former copy held, because an article can quote an older state. A second pseudonymisation after a
 *     reactivation does the same again.</li>
 *     <li>An operative without the consent of its handler (ADR-041) makes no news: no draft, and its unedited drafts
 *     are deleted. When a consent ends, every other article about the operative or with a link to it gets the notice
 *     {@code SOURCE_CONSENT_ENDED}. When a consent begins, this notice goes, and a faction without an article gets a
 *     draft.</li>
 * </ol>
 *
 * <p>Logs name the kind, the id, and the version of the object, never its texts.</p>
 */
@Slf4j
public class SourceIngestionService implements SourceEventCommand {
    private final SourcePersistencePort sources;
    private final ArticlePersistencePort articles;
    private final DraftTemplates templates;
    private final FactionCatalogue factions;
    private final Clock clock;
    private final Supplier<UUID> ids;

    /**
     * @param sources   the source copies.
     * @param articles  the articles.
     * @param templates the draft texts.
     * @param factions  the faction catalogue.
     * @param clock     the clock.
     * @param ids       the generator of article ids.
     */
    public SourceIngestionService(final SourcePersistencePort sources, final ArticlePersistencePort articles,
                                  final DraftTemplates templates, final FactionCatalogue factions, final Clock clock,
                                  final Supplier<UUID> ids) {
        this.sources = Objects.requireNonNull(sources, "sources");
        this.articles = Objects.requireNonNull(articles, "articles");
        this.templates = Objects.requireNonNull(templates, "templates");
        this.factions = Objects.requireNonNull(factions, "factions");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.ids = Objects.requireNonNull(ids, "ids");
    }

    @Override
    public IngestionResult ingest(final SourceObject source) {
        Instant now = clock.instant();
        Optional<SourceRecord> stored = sources.find(source.ref());
        if (stored.isEmpty()) {
            sources.save(new SourceRecord(source, now));
            createDrafts(source, List.of(), now);
            log.info("Source received. kind={} id={} version={}", source.ref().kind(), source.ref().id(),
                    source.version());
            return IngestionResult.CREATED;
        }
        SourceObject previous = stored.get().source();
        if (source.version() < previous.version()) {
            log.info("Stale source event ignored. kind={} id={} version={} stored={}", source.ref().kind(),
                    source.ref().id(), source.version(), previous.version());
            return IngestionResult.STALE;
        }
        if (source.fingerprint().equals(previous.fingerprint())) {
            log.debug("Repeated source event ignored. kind={} id={}", source.ref().kind(), source.ref().id());
            return IngestionResult.DUPLICATE;
        }
        sources.save(new SourceRecord(source, now));
        List<Article> about = articles.findBySource(source.ref());
        if (source.isUsable() && previous.isUsable()) {
            about.forEach(article -> articles.save(updated(article, source, now)));
        } else if (source.isUsable()) {
            consentBegan(source, about, now);
        } else {
            withoutConsent(previous, source, about, now);
        }
        log.info("Source changed. kind={} id={} version={} deleted={}", source.ref().kind(), source.ref().id(),
                source.version(), source.isDeleted());
        return IngestionResult.UPDATED;
    }

    /** Creates a draft for each faction of the object that has no article about it yet. */
    private void createDrafts(final SourceObject source, final List<Article> existing, final Instant now) {
        if (source.isDeleted() || !source.isUsable()) {
            return;
        }
        Set<String> covered = existing.stream().map(Article::faction).collect(Collectors.toSet());
        for (String faction : factions.draftFactions(source)) {
            if (!covered.contains(faction)) {
                articles.save(Article.draft(ids.get(), faction, source.ref(), templates.render(source), now));
            }
        }
    }

    private void consentBegan(final SourceObject source, final List<Article> about, final Instant now) {
        Stream.concat(about.stream(), linking(source))
                .filter(article -> article.notice() == SourceNotice.SOURCE_CONSENT_ENDED && allConsent(article))
                .forEach(article -> articles.save(article.acknowledgeNotice(now)));
        createDrafts(source, about, now);
        log.info("Consent for an operative began. id={} version={}", source.ref().id(), source.version());
    }

    private void withoutConsent(final SourceObject previous, final SourceObject source, final List<Article> about,
                                final Instant now) {
        boolean ended = previous.isUsable();
        for (Article article : about) {
            if (article.isUneditedDraft()) {
                if (!articles.delete(article.id(), article.version())) {
                    // An editor changed the draft in the meantime: the listener hands the event over again.
                    throw new ConcurrentArticleChangeException(article.id());
                }
            } else if (source.isPersonRemoved() && !previous.isPersonRemoved()) {
                articles.save(article.noticed(SourceNotice.SOURCE_PSEUDONYMIZED, now));
            } else if (ended) {
                articles.save(article.noticed(SourceNotice.SOURCE_CONSENT_ENDED, now));
            } else if (source.isDeleted() && !previous.isDeleted()) {
                articles.save(article.noticed(SourceNotice.SOURCE_DELETED, now));
            }
        }
        if (ended) {
            linking(source).forEach(
                    article -> articles.save(article.noticed(SourceNotice.SOURCE_CONSENT_ENDED, now)));
            log.info("Consent for an operative ended. id={} version={}", source.ref().id(), source.version());
        }
    }

    /** The articles about other objects that link to the operative. */
    private Stream<Article> linking(final SourceObject operative) {
        return articles.findLinkingTo(operative.ref()).stream()
                .filter(article -> !article.source().equals(operative.ref()));
    }

    private boolean allConsent(final Article article) {
        Set<SourceRef> named = article.namedOperatives();
        return sources.findAll(named).stream().filter(SourceObject::isUsable).count() == named.size();
    }

    private Article updated(final Article article, final SourceObject source, final Instant now) {
        boolean unedited = article.isUneditedDraft();
        // The copy of a deleted object keeps the text of its draft.
        Article current = unedited && !source.isDeleted() ? article.regenerated(templates.render(source), now) : article;
        if (source.isDeleted()) {
            return current.noticed(SourceNotice.SOURCE_DELETED, now);
        }
        return unedited ? current : current.noticed(SourceNotice.SOURCE_CHANGED, now);
    }
}
