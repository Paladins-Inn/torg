/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.adapter.out.article;

import de.paladinsinn.torg.codex.application.port.out.ArticleRepositoryPort;
import de.paladinsinn.torg.codex.domain.model.Article;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Read-only article store over the Markdown files {@code classpath*:articles/*.md} (ADR-045). It behaves like a
 * read-only database table: every file is one row, its name without extension is the slug and its front matter
 * carries the id and title ({@link ArticleFileParser}). The files never change at runtime, so the parsed list is
 * cached ({@value #CACHE}).
 */
@Component
public class ClassPathArticleRepository implements ArticleRepositoryPort {
    /** Name of the Spring cache holding the parsed articles. */
    public static final String CACHE = "articles";
    static final String LOCATION = "classpath*:articles/*.md";
    private static final String EXTENSION = ".md";

    private final ResourcePatternResolver resolver;

    /** Creates the store over the application class path. */
    public ClassPathArticleRepository() {
        this(new PathMatchingResourcePatternResolver());
    }

    ClassPathArticleRepository(final ResourcePatternResolver resolver) {
        this.resolver = resolver;
    }

    @Override
    @Cacheable(CACHE)
    public List<Article> findAll() {
        List<Article> articles = new ArrayList<>();
        Set<UUID> ids = new HashSet<>();
        Set<String> slugs = new HashSet<>();
        for (Resource resource : resources()) {
            String name = resource.getFilename();
            String slug = name.substring(0, name.length() - EXTENSION.length());
            Article article = ArticleFileParser.parse(slug, read(resource));
            if (!slugs.add(article.slug())) {
                throw new IllegalStateException("Duplicate article slug: " + article.slug());
            }
            if (!ids.add(article.id())) {
                throw new IllegalStateException("Duplicate article id " + article.id() + " in '" + slug + "'");
            }
            articles.add(article);
        }
        return List.copyOf(articles);
    }

    private Resource[] resources() {
        try {
            return resolver.getResources(LOCATION);
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to list the articles", e);
        }
    }

    private static String read(final Resource resource) {
        try {
            return resource.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to read article " + resource.getFilename(), e);
        }
    }
}
