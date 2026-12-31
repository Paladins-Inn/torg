/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.adapter;

import de.paladinsinn.torg.cen.application.port.out.ArticleAuthorPort;
import de.paladinsinn.torg.cen.application.port.out.ArticlePersistencePort;
import de.paladinsinn.torg.cen.data.mapper.ArticleEntityMapper;
import de.paladinsinn.torg.cen.data.model.ArticleEntity;
import de.paladinsinn.torg.cen.data.repository.CenArticleRepository;
import de.paladinsinn.torg.cen.data.repository.CenSourceRepository;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleFilter;
import de.paladinsinn.torg.cen.domain.ArticleState;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceRef;
import de.paladinsinn.torg.core.persistence.history.Revisions;
import org.springframework.data.domain.PageRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * JPA adapter of the articles (ADR-065). A save flushes, so the returned article carries the new version for the next
 * command of the editor.
 */
@Transactional(readOnly = true)
public class JpaArticlePersistenceAdapter implements ArticlePersistencePort, ArticleAuthorPort {
    private final CenArticleRepository repository;
    private final ArticleEntityMapper mapper;
    private final CenSourceRepository sources;
    private final Revisions revisions;

    /**
     * @param repository the repository.
     * @param mapper     the mapper.
     * @param sources    the repository of the source copies, which tell the pseudonymised operatives.
     * @param revisions  the revisions of the change log.
     */
    public JpaArticlePersistenceAdapter(final CenArticleRepository repository, final ArticleEntityMapper mapper,
                                        final CenSourceRepository sources, final Revisions revisions) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.sources = Objects.requireNonNull(sources, "sources");
        this.revisions = Objects.requireNonNull(revisions, "revisions");
    }

    @Override
    public Optional<Article> findById(final UUID id) {
        return repository.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<Article> findAll(final Collection<UUID> ids) {
        return repository.findAllById(ids).stream().map(mapper::toDomain).toList();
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
        return repository.findPage(filter.faction(), names(filter.states()),
                names(kinds(filter)), filter.notice(), PageRequest.of(page - 1, size)).stream()
                .map(mapper::toDomain).toList();
    }

    @Override
    public Map<ArticleState, Long> countByState(final ArticleFilter filter) {
        return repository.countByState(filter.faction(), names(filter.states()), names(kinds(filter)),
                filter.notice()).stream()
                .collect(Collectors.toMap(found -> ArticleState.valueOf(found.getState()),
                        CenArticleRepository.StateCount::getArticles));
    }

    /** The chosen kind, or all kinds without a choice. */
    private static Set<SourceKind> kinds(final ArticleFilter filter) {
        return filter.kind() == null ? EnumSet.allOf(SourceKind.class) : EnumSet.of(filter.kind());
    }

    private static List<String> names(final Set<? extends Enum<?>> values) {
        return values.stream().map(Enum::name).toList();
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
        Optional<ArticleEntity> stored = repository.findById(article.id()).map(found -> unchanged(found, article));
        Set<SourceRef> named = new LinkedHashSet<>(article.namedOperatives());
        stored.map(mapper::toDomain).map(Article::namedOperatives).ifPresent(named::addAll);
        // Before the first write: a pseudonymisation waits for this transaction and then finds its audit rows, or this save
        // waits for the pseudonymisation and then sees it.
        boolean namesRemovedPerson = !named.isEmpty() && sources.lockRemovedPersons(
                named.stream().map(SourceRef::id).toList()).contains(true);
        ArticleEntity entity = stored.orElseGet(() -> created(article));
        mapper.transfer(article, entity);
        Article saved = mapper.toDomain(repository.saveAndFlush(entity));
        if (namesRemovedPerson) {
            forget(article.id());
        }
        return saved;
    }

    private void forget(final UUID id) {
        revisions.afterAuditRows(() -> {
            repository.deleteFormerImages(id);
            repository.deleteFormerVariants(id);
            repository.deleteFormerStates(id);
        });
    }

    @Override
    public List<UUID> articlesOf(final UUID profile) {
        return repository.findAuthoredBy(profile);
    }

    @Override
    @Transactional
    public int release(final UUID profile) {
        return repository.releaseAuthor(profile);
    }

    @Override
    @Transactional
    public boolean delete(final UUID id, final int version) {
        return repository.deleteVersion(id, version) > 0;
    }

    @Override
    @Transactional
    public void forgetNaming(final SourceRef operative) {
        revisions.afterAuditRows(() -> {
            repository.deleteFormerImagesNaming(operative.id());
            repository.deleteFormerVariantsNaming(operative.id());
            repository.deleteFormerStatesNaming(operative.id());
        });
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
