/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.adapter.out.article;

import de.paladinsinn.torg.codex.application.port.out.ArticleRepositoryPort;
import de.paladinsinn.torg.codex.domain.model.Article;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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
 * Read-only article store over the Markdown files {@code classpath*:articles/*.md} and, if configured, the Markdown
 * files of the directory that {@value #LOCATION_PROPERTY} names (ADR-045, ADR-047). In the cluster this directory is
 * the mounted data image, {@code file:/data/articles/}. The store behaves like a read-only database table: every file
 * is one row, its name without extension is the slug and its front matter carries the id and title
 * ({@link ArticleFileParser}). Both sources are merged in memory; nothing is written. Duplicate slugs or ids, also
 * across both sources, fail loudly. Without the property, or if the directory does not exist, only the articles of
 * the class path are read. The files never change at runtime, so the parsed list is cached ({@value #CACHE}).
 */
@Component
public class ClassPathArticleRepository implements ArticleRepositoryPort {
    /** Name of the Spring cache holding the parsed articles. */
    public static final String CACHE = "articles";
    /** Property naming the additional article directory as a Spring resource location. */
    public static final String LOCATION_PROPERTY = "torg.codex.articles.location";
    static final String LOCATION = "classpath*:articles/*.md";
    private static final String EXTENSION = ".md";

    private final ResourcePatternResolver resolver;
    private final String directory;

    /** Creates the store over the application class path only. */
    public ClassPathArticleRepository() {
        this("");
    }

    /**
     * Creates the store over the application class path and the given directory.
     *
     * @param directory Spring resource location of the additional article directory, for example
     *                  {@code file:/data/articles/}; empty for the class path only
     */
    @Autowired
    public ClassPathArticleRepository(@Value("${" + LOCATION_PROPERTY + ":}") final String directory) {
        this(new PathMatchingResourcePatternResolver(), directory);
    }

    ClassPathArticleRepository(final ResourcePatternResolver resolver) {
        this(resolver, "");
    }

    ClassPathArticleRepository(final ResourcePatternResolver resolver, final String directory) {
        this.resolver = resolver;
        this.directory = directory == null ? "" : directory.strip();
    }

    @Override
    @Cacheable(CACHE)
    public List<Article> findAll() {
        List<Article> articles = new ArrayList<>();
        Set<UUID> ids = new HashSet<>();
        Set<String> slugs = new HashSet<>();
        List<Resource> resources = new ArrayList<>(List.of(resources(LOCATION)));
        resources.addAll(directoryResources());
        for (Resource resource : resources) {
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

    private List<Resource> directoryResources() {
        if (directory.isEmpty() || !resolver.getResource(directory).exists()) {
            return List.of();
        }
        String base = directory.endsWith("/") ? directory : directory + "/";
        return List.of(resources(base + "*" + EXTENSION));
    }

    private Resource[] resources(final String pattern) {
        try {
            return resolver.getResources(pattern);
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
