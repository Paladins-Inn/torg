/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.core.content.article;

import de.paladinsinn.torg.core.application.article.ArticleRepositoryPort;
import de.paladinsinn.torg.core.domain.article.Article;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Read-only article store over the Markdown files {@code classpath*:articles/*.md} and, if configured, the Markdown
 * files of the directory that {@value #LOCATION_PROPERTY} names (ADR-045, ADR-047, ADR-054). In the cluster this directory is
 * the mounted data image, {@code file:/data/articles/}. The store behaves like a read-only database table: every file
 * is one row, its name without extension is the slug and its front matter carries the id and title
 * ({@link ArticleFileParser}). Both sources are merged in memory; nothing is written. Duplicate slugs or ids, also
 * across both sources, fail loudly. Without the property, or if the directory does not exist, only the articles of
 * the class path are read. A file {@code <slug>.<lang>.md} is the variant of the article {@code <slug>} in the
 * language {@code <lang>} (ADR-054); it needs the default file {@code <slug>.md} and the same id. The files never
 * change at runtime, so the parsed list is cached ({@value #CACHE}).
 */
public class ClassPathArticleRepository implements ArticleRepositoryPort {
    /** Name of the Spring cache holding the parsed articles. */
    public static final String CACHE = "articles";
    /** Property naming the additional article directory as a Spring resource location. */
    public static final String LOCATION_PROPERTY = "torg.articles.location";
    static final String LOCATION = "classpath*:articles/*.md";
    private static final String EXTENSION = ".md";
    private static final Pattern VARIANT = Pattern.compile("(.+)\\.([a-z]{2,3})");
    private static final Set<String> LANGUAGES = Set.of(Locale.getISOLanguages());

    private final ResourcePatternResolver resolver;
    private final String directory;

    /** Creates the store over the application class path only. */
    // Explicit constructor: several overloads with a resolver default, a Spring @Value parameter, and a normalised directory.
    public ClassPathArticleRepository() {
        this("");
    }

    /**
     * Creates the store over the application class path and the given directory.
     *
     * @param directory Spring resource location of the additional article directory, for example
     *                  {@code file:/data/articles/}; empty for the class path only
     */
    // Explicit constructor: several overloads with a resolver default, a Spring @Value parameter, and a normalised directory.
    @Autowired
    public ClassPathArticleRepository(@Value("${" + LOCATION_PROPERTY + ":}") final String directory) {
        this(new PathMatchingResourcePatternResolver(), directory);
    }

    // Explicit constructor: several overloads with a resolver default, a Spring @Value parameter, and a normalised directory.
    ClassPathArticleRepository(final ResourcePatternResolver resolver) {
        this(resolver, "");
    }

    // Explicit constructor: several overloads with a resolver default, a Spring @Value parameter, and a normalised directory.
    ClassPathArticleRepository(final ResourcePatternResolver resolver, final String directory) {
        this.resolver = resolver;
        this.directory = directory == null ? "" : directory.strip();
    }

    @Override
    @Cacheable(CACHE)
    public List<Article> findAll() {
        List<Article> articles = new ArrayList<>();
        Map<UUID, String> slugOfId = new HashMap<>();
        Map<String, UUID> idOfSlug = new HashMap<>();
        Set<String> keys = new HashSet<>();
        Set<String> defaultSlugs = new HashSet<>();
        List<Resource> resources = new ArrayList<>(List.of(resources(LOCATION)));
        resources.addAll(directoryResources());
        for (Resource resource : resources) {
            String name = resource.getFilename();
            String base = name.substring(0, name.length() - EXTENSION.length());
            Matcher variant = VARIANT.matcher(base);
            boolean translated = variant.matches() && LANGUAGES.contains(variant.group(2));
            String slug = translated ? variant.group(1) : base;
            Locale language = translated ? Locale.of(variant.group(2)) : Locale.ENGLISH;
            Article parsed = ArticleFileParser.parse(slug, read(resource));
            if (!keys.add(slug + "." + language.getLanguage())) {
                throw new IllegalStateException("Duplicate article slug: " + base);
            }
            if (!slugOfId.computeIfAbsent(parsed.id(), id -> slug).equals(slug)) {
                throw new IllegalStateException("Duplicate article id " + parsed.id() + " in '" + slug + "'");
            }
            if (!idOfSlug.computeIfAbsent(slug, key -> parsed.id()).equals(parsed.id())) {
                throw new IllegalStateException("Article '" + slug + "' has another id in the language '"
                        + language.getLanguage() + "'");
            }
            if (!translated) {
                defaultSlugs.add(slug);
            }
            articles.add(new Article(parsed.id(), slug, parsed.title(), parsed.text(), language));
        }
        articles.stream().filter(article -> !defaultSlugs.contains(article.slug())).findFirst().ifPresent(article -> {
            throw new IllegalStateException("Article '" + article.slug() + "' has a variant in the language '"
                    + article.language().getLanguage() + "' but no default file " + article.slug() + EXTENSION);
        });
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
