/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ConcurrentArticleChangeException;
import de.paladinsinn.torg.cen.application.port.in.SourceEventCommand;
import de.paladinsinn.torg.cen.application.port.out.ArticleEventPort;
import de.paladinsinn.torg.cen.application.port.out.ArticleLinks;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.CampaignPersistencePort;
import de.paladinsinn.torg.cen.application.port.out.DraftTemplates;
import de.paladinsinn.torg.cen.application.port.out.PublishedArticle;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.FactionCatalogue;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceNotice;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRecord;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.cen.domain.TeamMember;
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
 *     <li>No event creates an article if an article about the object exists, whatever its faction and its state.</li>
 *     <li>A later event replaces the copy. An unedited draft is rendered again; every other article gets the notice
 *     {@code SOURCE_CHANGED}. A deletion gives every article the notice {@code SOURCE_DELETED}. Nothing is withdrawn.
 *     </li>
 *     <li>When an operative becomes pseudonymised and retired (ADR-041), the DCIS removed the data of a person and ended
 *     the consent: an unedited draft is deleted, and every other article gets the notice {@code SOURCE_PSEUDONYMIZED},
 *     whatever the former copy held, because an article can quote an older state. The change log loses every former state
 *     of the articles that named the operative (ADR-066). A second pseudonymisation after a
 *     reactivation does the same again.</li>
 *     <li>An operative without the consent of its handler (ADR-041) makes no news: no draft, and its unedited drafts
 *     are deleted. When a consent ends, every other article about the operative or with a link to it gets the notice
 *     {@code SOURCE_CONSENT_ENDED}. When a consent begins, this notice becomes {@code SOURCE_DELETED} or {@code
 *     SOURCE_CHANGED}, because it hid every other change, and an operative without an article gets a draft.</li>
 *     <li>An object without a Core Earth Date (CED) keeps its stored one, or gets the current one of the campaign. An event
 *     that only adds the missing CED or changes the version of the declaration of a consent gives no notice, because the
 *     texts of an editor stay right.</li>
 *     <li>A repetition of an event without a consent gives the notice to the articles that missed the end of the consent.
 *     </li>
 *     <li>A debrief takes its factions and its time from its briefing and its name from the mission of the briefing,
 *     whatever arrives first. When a briefing or a mission arrives or changes, its debriefs are completed again; the
 *     first completion with a faction creates the drafts of a debrief, and the first value of a field gives no notice.
 *     </li>
 *     <li>The team of a debrief or report keeps only the operatives whose handlers consent; the others are never
 *     stored. When a consent ends, the operative leaves every stored team.</li>
 *     <li>A released article whose public view changes with the copy, for example its CED, is announced to other systems
 *     as changed ({@link ArticleEventPort#updated}). A notice changes nothing that a reader sees, so it announces
 *     nothing; the text of a released article only changes through an editor.</li>
 * </ol>
 *
 * <p>An event locks the parents of its object and the operatives of its team for reading before it locks its own copy.
 * An event of a parent locks its own copy before the copies of the children, so either waits for the other and finds
 * its result.</p>
 *
 * <p>Logs name the kind, the id, and the version of the object, never its texts.</p>
 */
@Slf4j
public class SourceIngestionService implements SourceEventCommand {
    private final SourcePersistencePort sources;
    private final ArticlePersistencePort articles;
    private final CampaignPersistencePort campaigns;
    private final DraftTemplates templates;
    private final FactionCatalogue factions;
    private final Clock clock;
    private final Supplier<UUID> ids;
    private final OperativeLinkReader reader;
    private final ArticleEventPort events;

    /**
     * @param sources   the source copies.
     * @param articles  the articles.
     * @param campaigns the copy of the campaign.
     * @param templates the draft texts.
     * @param factions  the faction catalogue.
     * @param clock     the clock.
     * @param ids       the generator of article ids.
     * @param links     the links of the rendered variants.
     * @param events    the announcements of the released articles to other systems.
     */
    public SourceIngestionService(final SourcePersistencePort sources, final ArticlePersistencePort articles,
                                  final CampaignPersistencePort campaigns,
                                  final DraftTemplates templates, final FactionCatalogue factions, final Clock clock,
                                  final Supplier<UUID> ids, final ArticleLinks links, final ArticleEventPort events) {
        this.sources = Objects.requireNonNull(sources, "sources");
        this.articles = Objects.requireNonNull(articles, "articles");
        this.campaigns = Objects.requireNonNull(campaigns, "campaigns");
        this.templates = Objects.requireNonNull(templates, "templates");
        this.factions = Objects.requireNonNull(factions, "factions");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.ids = Objects.requireNonNull(ids, "ids");
        this.reader = new OperativeLinkReader(links);
        this.events = Objects.requireNonNull(events, "events");
    }

    @Override
    public IngestionResult ingest(final SourceObject event) {
        SourceObject received = prepared(event);
        // Holds the copy: an editor who checks a consent waits, or this event waits and then finds the new link.
        Optional<SourceRecord> stored = sources.lock(received.ref());
        SourceObject source = received.dated(stored.map(SourceRecord::source).orElse(null), campaigns.currentCed());
        Instant now = clock.instant();
        if (stored.isEmpty()) {
            sources.save(new SourceRecord(source, now));
            List<Article> existing = articles.findBySource(source.ref());
            if (source.ref().kind() == SourceKind.OPERATIVE && source.isUsable()) {
                consentBegan(source, existing, now);
            } else {
                createDrafts(source, existing, now);
            }
            forgetPerson(source, false);
            forgetMembership(source);
            announce(null, source);
            rejoinChildren(source, now);
            log.info("Source received. kind={} id={} version={}", source.ref().kind(), source.ref().id(),
                    source.version());
            return IngestionResult.CREATED;
        }
        SourceRecord former = stored.get();
        SourceObject previous = former.source();
        if (source.version() < previous.version()) {
            log.info("Stale source event ignored. kind={} id={} version={} stored={}", source.ref().kind(),
                    source.ref().id(), source.version(), previous.version());
            return IngestionResult.STALE;
        }
        if (source.fingerprint().equals(previous.fingerprint())) {
            repairNotices(former, now);
            log.debug("Repeated source event ignored. kind={} id={}", source.ref().kind(), source.ref().id());
            return IngestionResult.DUPLICATE;
        }
        changed(former, source, now);
        rejoinChildren(source, now);
        log.info("Source changed. kind={} id={} version={} deleted={}", source.ref().kind(), source.ref().id(),
                source.version(), source.isDeleted());
        return IngestionResult.UPDATED;
    }

    /** Stores the next state of a copy and updates the articles about it. */
    private void changed(final SourceRecord former, final SourceObject source, final Instant now) {
        SourceObject previous = former.source();
        sources.save(former.next(source, now));
        List<Article> about = articles.findBySource(source.ref());
        if (source.isUsable() && previous.isUsable()) {
            boolean noticed = !source.onlyAddsData(previous);
            about.stream().filter(article -> noticed || article.isUneditedDraft() && !source.isDeleted())
                    .forEach(article -> articles.save(updated(article, source, now)));
            if (isFirstJoin(previous, source)) {
                createDrafts(source, about, now);
            }
        } else if (source.isUsable()) {
            consentBegan(source, about, now);
        } else {
            withoutConsent(previous, source, about, now);
            repairNotices(former, now);
        }
        forgetPerson(source, previous.isPersonRemoved());
        forgetMembership(source);
        announce(previous, source);
    }

    /** A debrief that learns the faction of its briefing for the first time gets its drafts now. */
    private static boolean isFirstJoin(final SourceObject previous, final SourceObject source) {
        return source.ref().kind() == SourceKind.DEBRIEF && previous.factions().isEmpty()
                && !source.factions().isEmpty();
    }

    /**
     * Completes a debrief from its parents and keeps the members of a team whose handlers consent. The copies of the
     * parents and of the operatives stay locked for reading until the end of the transaction.
     */
    private SourceObject prepared(final SourceObject event) {
        SourceObject source = event;
        if (source.ref().kind() == SourceKind.DEBRIEF) {
            SourceObject briefing = parentOf(source);
            source = source.joined(briefing, briefing == null ? null : parentOf(briefing));
        }
        if (source.ref().kind().hasTeam() && !source.team().isEmpty()) {
            Set<UUID> consenting = sources.lockAll(source.team().stream().map(TeamMember::ref).toList()).stream()
                    .filter(SourceObject::isUsable).map(operative -> operative.ref().id()).collect(Collectors.toSet());
            source = source.keepingTeam(consenting);
        }
        return source;
    }

    private SourceObject parentOf(final SourceObject child) {
        if (child.parentId() == null) {
            return null;
        }
        return sources.lockAll(List.of(new SourceRef(child.ref().kind().parent(), child.parentId()))).stream()
                .findFirst().orElse(null);
    }

    /** Completes the debriefs of a briefing, or of the briefings of a mission, with the new state of the parent. */
    private void rejoinChildren(final SourceObject parent, final Instant now) {
        if (parent.ref().kind() == SourceKind.BRIEFING) {
            SourceObject mission = parent.parentId() == null ? null
                    : sources.find(new SourceRef(SourceKind.MISSION, parent.parentId())).map(SourceRecord::source)
                            .orElse(null);
            rejoinDebriefs(parent, mission, now);
        } else if (parent.ref().kind() == SourceKind.MISSION) {
            children(parent).forEach(briefing -> rejoinDebriefs(briefing, parent, now));
        }
    }

    private void rejoinDebriefs(final SourceObject briefing, final SourceObject mission, final Instant now) {
        children(briefing).forEach(debrief -> sources.lock(debrief.ref()).ifPresent(former -> {
            SourceObject next = former.source().joined(briefing, mission);
            if (!next.fingerprint().equals(former.source().fingerprint())) {
                changed(former, next, now);
                log.info("Source completed from its parents. kind={} id={} version={}", next.ref().kind(),
                        next.ref().id(), next.version());
            }
        }));
    }

    /** The copies whose parent is the given object. */
    private Stream<SourceObject> children(final SourceObject parent) {
        return sources.findByParent(parent.ref().id()).stream().map(SourceRecord::source)
                .filter(child -> child.ref().kind().parent() == parent.ref().kind());
    }

    /** An operative without a consent leaves every stored team (ADR-041). */
    private void forgetMembership(final SourceObject source) {
        if (source.ref().kind() == SourceKind.OPERATIVE && !source.isUsable()) {
            sources.forgetTeamMember(source.ref().id());
        }
    }

    /** The change log holds former texts with the name of the person: they go in the transaction of the event. */
    private void forgetPerson(final SourceObject source, final boolean before) {
        if (source.isPersonRemoved() && !before) {
            articles.forgetNaming(source.ref());
            log.info("Former texts about a pseudonymised operative erased. id={}", source.ref().id());
        }
    }

    /**
     * Announces the released articles about the object whose public view changed with the copy. The articles are read
     * after the changes of this event, so the announcements carry the stored versions.
     */
    private void announce(final SourceObject previous, final SourceObject source) {
        for (Article article : articles.findBySource(source.ref())) {
            if (article.state() == ArticleState.RELEASED) {
                PublishedArticle current = PublishedArticle.of(article, source);
                if (!current.sameContent(PublishedArticle.of(article, previous))) {
                    events.updated(current);
                }
            }
        }
    }

    /** Creates a draft for each faction of the object, but only if no article about it exists in any faction. */
    private void createDrafts(final SourceObject source, final List<Article> existing, final Instant now) {
        if (source.isDeleted() || !source.isUsable() || !existing.isEmpty()) {
            return;
        }
        for (String faction : factions.draftFactions(source)) {
            articles.save(reader.read(Article.draft(ids.get(), faction, source.ref(), templates.render(source), now)));
        }
    }

    private void consentBegan(final SourceObject source, final List<Article> about, final Instant now) {
        Stream.concat(about.stream(), linking(source))
                .filter(article -> article.notice() == SourceNotice.SOURCE_CONSENT_ENDED && allConsent(article))
                .forEach(article -> articles.save(article.consentReturned(isDeleted(article.source()), now)));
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

    /**
     * Gives the notice to the articles that link to the operative and missed the end of its consent. An article that
     * changed since then had its notice, or an editor added the link later.
     */
    private void repairNotices(final SourceRecord former, final Instant now) {
        if (former.consentEnded() == null) {
            return;
        }
        linking(former.source())
                .filter(article -> !article.modified().isAfter(former.consentEnded()))
                .filter(article -> article.notice() != SourceNotice.SOURCE_CONSENT_ENDED
                        && article.notice() != SourceNotice.SOURCE_PSEUDONYMIZED)
                .forEach(article -> {
                    articles.save(article.noticed(SourceNotice.SOURCE_CONSENT_ENDED, now));
                    log.info("Missing notice about the end of a consent added. article={} operative={}", article.id(),
                            former.source().ref().id());
                });
    }

    private boolean isDeleted(final SourceRef source) {
        return sources.findAll(List.of(source)).stream().anyMatch(SourceObject::isDeleted);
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
        Article current = unedited && !source.isDeleted()
                ? reader.read(article.regenerated(templates.render(source), now)) : article;
        if (source.isDeleted()) {
            return current.noticed(SourceNotice.SOURCE_DELETED, now);
        }
        return unedited ? current : current.noticed(SourceNotice.SOURCE_CHANGED, now);
    }
}
