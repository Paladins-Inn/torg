/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp;

import de.paladinsinn.torg.cen.application.port.in.EditorArticleView;
import de.paladinsinn.torg.cen.domain.Article;
import de.paladinsinn.torg.cen.domain.ArticleAuthor;
import de.paladinsinn.torg.cen.domain.ArticleVariant;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.mcp.dto.EditorArticleMcpDto;
import de.paladinsinn.torg.cen.mcp.dto.EditorSourceMcpDto;
import de.paladinsinn.torg.cen.mcp.dto.EditorVariantMcpDto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * Maps the editor views of the use cases to the DTOs of the MCP tools of Core Earth News (ADR-014, ADR-070).
 */
@Mapper(componentModel = "spring")
public interface CenMcpMapper {
    /**
     * @param variant a language variant.
     * @return the DTO with the AI flag and whether the variant is complete.
     */
    @Mapping(target = "complete", expression = "java(variant.isComplete())")
    EditorVariantMcpDto toVariant(ArticleVariant variant);

    /**
     * @param source the copy of a DCIS object.
     * @return the DTO; {@code null} for {@code null}.
     */
    @Mapping(target = "kind", source = "ref.kind")
    @Mapping(target = "id", source = "ref.id")
    EditorSourceMcpDto toSource(SourceObject source);

    /**
     * @param view the article as the editor may see it.
     * @return the DTO with the variants sorted by language and the names of the authors.
     */
    default EditorArticleMcpDto toArticle(final EditorArticleView view) {
        Article article = view.article();
        return new EditorArticleMcpDto(article.id(), article.faction(), article.source().kind(),
                article.source().id(), article.state(), article.edited(), article.notice(), article.created(),
                article.modified(), article.released(), article.withdrawn(), article.titleImage(), article.images(),
                article.aiLabelHidden(), article.authors().stream().map(ArticleAuthor::name).toList(),
                article.sortedVariants().stream().map(this::toVariant).toList(), toSource(view.source()),
                view.dcisUrl(), view.team());
    }
}
