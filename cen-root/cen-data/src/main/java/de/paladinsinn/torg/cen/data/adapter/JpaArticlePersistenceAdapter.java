/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.adapter;

import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.data.mapper.ArticleEntityMapper;
import de.paladinsinn.torg.cen.data.model.ArticleEntity;
import de.paladinsinn.torg.cen.data.repository.CenArticleRepository;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA adapter of the articles (ADR-065). A save flushes, so the returned article carries the new version for the next
 * command of the editor.
 */
@Transactional(readOnly = true)
public class JpaArticlePersistenceAdapter implements ArticlePersistencePort {
    private final CenArticleRepository repository;
    private final ArticleEntityMapper mapper;

    /**
     * @param repository the repository.
     * @param mapper     the mapper.
     */
    public JpaArticlePersistenceAdapter(final CenArticleRepository repository, final ArticleEntityMapper mapper) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
    }

    @Override
    public Optional<Article> findById(final UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<Article> findBySource(final SourceRef source) {
        return repository.findBySourceKindAndSourceId(source.kind().name(), source.id()).stream()
                .map(mapper::toDomain).toList();
    }

    @Override
    public List<Article> findByFaction(final String faction) {
        return repository.findByFaction(faction).stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<Article> findByFactionAndState(final String faction, final ArticleState state) {
        return repository.findByFactionAndState(faction, state.name()).stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<Article> findUneditedDrafts() {
        return repository.findByStateAndEditedFalse(ArticleState.DRAFT.name()).stream().map(mapper::toDomain)
                .toList();
    }

    @Override
    @Transactional
    public Article save(final Article article) {
        ArticleEntity entity = repository.findById(article.id()).orElseGet(() -> {
            ArticleEntity created = new ArticleEntity();
            created.setId(article.id());
            created.setFaction(article.faction());
            created.setSourceKind(article.source().kind().name());
            created.setSourceId(article.source().id());
            created.setCreated(article.created());
            return created;
        });
        mapper.transfer(article, entity);
        return mapper.toDomain(repository.saveAndFlush(entity));
    }

    @Override
    @Transactional
    public void delete(final UUID id) {
        repository.deleteById(id);
    }
}
