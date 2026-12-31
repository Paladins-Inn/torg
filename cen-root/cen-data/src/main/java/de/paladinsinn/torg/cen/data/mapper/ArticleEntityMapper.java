/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.data.mapper;

import de.paladinsinn.torg.cen.data.model.ArticleAuthorEmbeddable;
import de.paladinsinn.torg.cen.data.model.ArticleEntity;
import de.paladinsinn.torg.cen.data.model.ArticleVariantEmbeddable;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleAuthor;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceKind;
import de.paladinsinn.torg.cen.domain.SourceRef;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Maps the articles between the domain model and the JPA entity (ADR-014, ADR-065). The language variants are a map in
 * the domain and a collection of embeddables in the entity.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR,
        imports = {SourceRef.class, SourceKind.class})
public interface ArticleEntityMapper {
    /**
     * @param entity the entity.
     * @return the domain model.
     */
    @Mapping(target = "source",
            expression = "java(new SourceRef(SourceKind.valueOf(entity.getSourceKind()), entity.getSourceId()))")
    @Mapping(target = "variants", expression = "java(variants(entity))")
    Article toDomain(ArticleEntity entity);

    /**
     * Transfers the changeable state into an entity; the variants follow in {@link #transfer}.
     *
     * @param article the domain model.
     * @param entity  the entity.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "faction", ignore = true)
    @Mapping(target = "sourceKind", ignore = true)
    @Mapping(target = "sourceId", ignore = true)
    @Mapping(target = "created", ignore = true)
    @Mapping(target = "variants", ignore = true)
    void update(Article article, @MappingTarget ArticleEntity entity);

    /**
     * @param variant the domain variant.
     * @return the embeddable.
     */
    ArticleVariantEmbeddable toEmbeddable(ArticleVariant variant);

    /**
     * Transfers the whole state of an article, the variants included, into an entity.
     *
     * @param article the domain model.
     * @param entity  the entity.
     */
    default void transfer(final Article article, final ArticleEntity entity) {
        update(article, entity);
        entity.getVariants().clear();
        article.variants().values().forEach(variant -> entity.getVariants().put(variant.language(), toEmbeddable(variant)));
    }

    /**
     * @param entity the entity.
     * @return the variants by language code.
     */
    default Map<String, ArticleVariant> variants(final ArticleEntity entity) {
        return entity.getVariants().entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                variant -> new ArticleVariant(variant.getKey(), variant.getValue().getTitle(),
                        variant.getValue().getTeaser(), variant.getValue().getText(),
                        variant.getValue().getTitleImageAlt(), variant.getValue().isAiAssisted())));
    }

    /**
     * @param author the domain author.
     * @return the embeddable.
     */
    ArticleAuthorEmbeddable toEmbeddable(ArticleAuthor author);

    /**
     * @param author the embeddable.
     * @return the domain author.
     */
    ArticleAuthor toDomain(ArticleAuthorEmbeddable author);

    /**
     * @param ids the stored ids of the linked operatives; {@code null} if they are not read yet.
     * @return the operatives.
     */
    default Set<SourceRef> operatives(final UUID[] ids) {
        return ids == null ? Set.of() : Arrays.stream(ids).map(id -> new SourceRef(SourceKind.OPERATIVE, id))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /**
     * @param operatives the operatives.
     * @return their ids.
     */
    default UUID[] ids(final Set<SourceRef> operatives) {
        return operatives.stream().map(SourceRef::id).toArray(UUID[]::new);
    }
}
