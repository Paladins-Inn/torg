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
import de.paladinsinn.torg.cen.domain.ArticleFilter;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.springframework.data.domain.PageRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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
    public List<Article> findLinkingTo(final SourceRef operative) {
        return repository.findLinkingTo(operative.id()).stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<UUID> findWithUnreadLinks() {
        return repository.findWithUnreadLinks();
    }

    @Override
    @Transactional
    public Optional<Article> lockWithUnreadLinks(final UUID id) {
        return repository.lockWithUnreadLinks(id).map(mapper::toDomain);
    }

    @Override
    public List<Article> findPage(final ArticleFilter filter, final int page, final int size) {
        return repository.findPage(filter.faction(), names(filter.state(), ArticleState.values()),
                names(filter.kind(), SourceKind.values()), filter.notice(), PageRequest.of(page - 1, size)).stream()
                .map(mapper::toDomain).toList();
    }

    @Override
    public Map<ArticleState, Long> countByState(final ArticleFilter filter) {
        return repository.countByState(filter.faction(), names(filter.state(), ArticleState.values()),
                names(filter.kind(), SourceKind.values()), filter.notice()).stream()
                .collect(Collectors.toMap(found -> ArticleState.valueOf(found.getState()),
                        CenArticleRepository.StateCount::getArticles));
    }

    /** The name of the chosen value, or the names of all values without a choice. */
    private static <E extends Enum<E>> List<String> names(final E chosen, final E[] all) {
        return (chosen == null ? Arrays.stream(all) : Stream.of(chosen)).map(Enum::name).toList();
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
        ArticleEntity entity = repository.findById(article.id()).map(stored -> unchanged(stored, article))
                .orElseGet(() -> created(article));
        mapper.transfer(article, entity);
        return mapper.toDomain(repository.saveAndFlush(entity));
    }

    @Override
    @Transactional
    public boolean delete(final UUID id, final int version) {
        return repository.deleteVersion(id, version) > 0;
    }

    /**
     * The entity is loaded again here, so its {@code @Version} protects only a caller that read the article in the same
     * transaction. The comparison protects every caller.
     */
    private static ArticleEntity unchanged(final ArticleEntity stored, final Article article) {
        if (stored.getVersion() != article.version()) {
            throw new ObjectOptimisticLockingFailureException(ArticleEntity.class, article.id());
        }
        return stored;
    }

    private static ArticleEntity created(final Article article) {
        ArticleEntity created = new ArticleEntity();
        created.setId(article.id());
        created.setFaction(article.faction());
        created.setSourceKind(article.source().kind().name());
        created.setSourceId(article.source().id());
        created.setCreated(article.created());
        return created;
    }
}
