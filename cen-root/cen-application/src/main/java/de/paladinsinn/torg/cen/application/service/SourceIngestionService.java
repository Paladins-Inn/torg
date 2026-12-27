/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.SourceEventCommand;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.DraftTemplates;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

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
 *     <li>When an operative becomes pseudonymised and retired (ADR-041), the DCIS removed the data of a person: an
 *     unedited draft is rendered again, and every article gets the notice {@code SOURCE_PSEUDONYMIZED}, whatever the
 *     former copy held, because an article can quote an older state. A second pseudonymisation after a reactivation
 *     does the same again.</li>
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
            if (!source.isDeleted()) {
                for (String faction : factions.draftFactions(source)) {
                    articles.save(Article.draft(ids.get(), faction, source.ref(), templates.render(source), now));
                }
            }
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
        for (Article article : articles.findBySource(source.ref())) {
            articles.save(updated(article, previous, source, now));
        }
        log.info("Source changed. kind={} id={} version={} deleted={}", source.ref().kind(), source.ref().id(),
                source.version(), source.isDeleted());
        return IngestionResult.UPDATED;
    }

    private Article updated(final Article article, final SourceObject previous, final SourceObject source,
                            final Instant now) {
        boolean unedited = article.isUneditedDraft();
        // The copy of a retired object keeps the text of its draft, but not if the object is pseudonymised.
        Article current = unedited && (!source.isDeleted() || source.isPersonRemoved())
                ? article.regenerated(templates.render(source), now) : article;
        if (source.isPersonRemoved() && !previous.isPersonRemoved()) {
            // The draft gets the notice too: an editor who has the former text open sees it at the conflict.
            return current.noticed(SourceNotice.SOURCE_PSEUDONYMIZED, now);
        }
        if (source.isDeleted()) {
            return current.noticed(SourceNotice.SOURCE_DELETED, now);
        }
        return unedited ? current : current.noticed(SourceNotice.SOURCE_CHANGED, now);
    }
}
