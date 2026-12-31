/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import de.paladinsinn.torg.cen.application.port.in.ArticleAssistContextQuery;
import de.paladinsinn.torg.cen.application.port.out.ArticleLinks;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.application.port.out.SourcePersistencePort;
import de.paladinsinn.torg.cen.domain.ArticleLanguage;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.EditorCaller;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.cen.domain.TeamMember;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Reads what the AI assistance needs (ADR-071). The suffix of its port makes every call a short read-only transaction.
 */
public class ArticleAssistContextService implements ArticleAssistContextQuery {
    private final ArticlePersistencePort articles;
    private final SourcePersistencePort sources;
    private final OperativeLinkReader reader;
    private final ArticleLinks links;

    /**
     * @param articles     the articles.
     * @param sources      the source copies.
     * @param articleLinks the links of the rendered variants.
     */
    public ArticleAssistContextService(final ArticlePersistencePort articles, final SourcePersistencePort sources,
                                       final ArticleLinks articleLinks) {
        this.articles = Objects.requireNonNull(articles, "articles");
        this.sources = Objects.requireNonNull(sources, "sources");
        this.reader = new OperativeLinkReader(articleLinks);
        this.links = articleLinks;
    }

    @Override
    public Optional<Context> context(final EditorCaller caller, final UUID article) {
        return articles.findById(article).filter(found -> caller.mayEdit(found.faction())).map(found -> {
            SourceObject source = sources.findAll(List.of(found.source())).stream().findFirst().orElse(null);
            Set<SourceRef> named = new LinkedHashSet<>();
            if (source != null) {
                if (source.ref().kind() == SourceKind.OPERATIVE) {
                    named.add(source.ref());
                }
                source.team().stream().map(TeamMember::ref).forEach(named::add);
            }
            return new Context(found, source, operatives(named));
        });
    }

    @Override
    public Map<SourceRef, SourceObject> operatives(final Collection<SourceRef> operatives) {
        if (operatives.isEmpty()) {
            return Map.of();
        }
        return sources.findAll(operatives).stream()
                .collect(Collectors.toMap(SourceObject::ref, Function.identity()));
    }

    @Override
    public List<String> addresses(final String markdown) {
        return links.addresses(new ArticleVariant(ArticleLanguage.DEFAULT, "", "", markdown));
    }

    @Override
    public Set<SourceRef> linkedOperatives(final ArticleVariant variant) {
        return reader.operatives(List.of(variant));
    }
}
