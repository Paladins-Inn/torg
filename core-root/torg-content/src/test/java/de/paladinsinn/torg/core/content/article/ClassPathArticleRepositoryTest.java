/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.article;

import de.paladinsinn.torg.core.domain.article.Article;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.AbstractResource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * The read-only article store (ADR-045) reads every {@code articles/*.md} file of the class path and of the directory
 * that {@code torg.articles.location} names (ADR-047), and rejects ambiguous slugs or ids, also across both
 * sources. The directory tests use synthetic articles in a temporary directory.
 */
class ClassPathArticleRepositoryTest {
    private static final String CHANGELOG_ID = "b3a08d46-d21c-48f4-a733-db747f9051f3";
    private static final String SYNTHETIC_ID = "5e000000-00a7-4000-8000-000000000001";

    private final ResourcePatternResolver resolver = mock(ResourcePatternResolver.class);

    @Test
    void readsTheShippedArticlesFromTheClassPath() {
        var articles = new ClassPathArticleRepository().findAll();

        assertThat(articles).extracting(Article::slug).contains("changelog", "credits", "drm-article");
        assertThat(articles).filteredOn(article -> article.slug().equals("changelog")).singleElement()
                .satisfies(changelog -> {
                    assertThat(changelog.id()).isEqualTo(UUID.fromString(CHANGELOG_ID));
                    assertThat(changelog.title()).isEqualTo("Changelog");
                    // A "## Work in Progress" section may precede the latest release (CLAUDE.md, section 7).
                    assertThat(changelog.text()).contains("## Version 1.3.1").doesNotContain("title:");
                });
        // The synthetic credits of codex-data-test (ADR-047); the real credits live in codex-data-open.
        assertThat(articles).filteredOn(article -> article.slug().equals("credits")).singleElement()
                .extracting(Article::id).isEqualTo(UUID.fromString("5e000000-00a7-4000-8000-0000000000c1"));
    }

    @Test
    void duplicateSlugsAreRejected() throws IOException {
        when(resolver.getResources(ClassPathArticleRepository.LOCATION)).thenReturn(new Resource[] {
                file("same.md", CHANGELOG_ID), file("same.md", "64e12c96-cd8f-41b4-8c90-b047428f0dba")});

        assertThatThrownBy(() -> new ClassPathArticleRepository(resolver).findAll())
                .isInstanceOf(IllegalStateException.class).hasMessage("Duplicate article slug: same");
    }

    @Test
    void duplicateIdsAreRejected() throws IOException {
        when(resolver.getResources(ClassPathArticleRepository.LOCATION)).thenReturn(new Resource[] {
                file("one.md", CHANGELOG_ID), file("two.md", CHANGELOG_ID)});

        assertThatThrownBy(() -> new ClassPathArticleRepository(resolver).findAll())
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Duplicate article id")
                .hasMessageContaining("'two'");
    }

    @Test
    void unreadableLocationsAndFilesFailLoudly() throws IOException {
        when(resolver.getResources(ClassPathArticleRepository.LOCATION)).thenThrow(new IOException("gone"));
        assertThatThrownBy(() -> new ClassPathArticleRepository(resolver).findAll())
                .isInstanceOf(UncheckedIOException.class).hasMessage("Unable to list the articles");

        Resource broken = new AbstractResource() {
            @Override
            public String getDescription() {
                return "broken article";
            }

            @Override
            public String getFilename() {
                return "broken.md";
            }

            @Override
            public InputStream getInputStream() throws IOException {
                throw new IOException("unreadable");
            }
        };
        doReturn(new Resource[] {broken}).when(resolver).getResources(ClassPathArticleRepository.LOCATION);
        assertThatThrownBy(() -> new ClassPathArticleRepository(resolver).findAll())
                .isInstanceOf(UncheckedIOException.class).hasMessage("Unable to read article broken.md");
    }

    @Test
    void articlesOfTheConfiguredDirectoryAreMergedWithTheClassPathArticles(@TempDir final Path directory)
            throws IOException {
        Files.writeString(directory.resolve("synthetic-notes.md"), synthetic(SYNTHETIC_ID, "Synthetic Notes"));
        Files.writeString(directory.resolve("ignored.txt"), "not an article");

        var articles = new ClassPathArticleRepository(directory.toUri().toString()).findAll();

        assertThat(articles).extracting(Article::slug).contains("changelog", "drm-article", "synthetic-notes")
                .doesNotContain("ignored");
        assertThat(articles).filteredOn(article -> article.slug().equals("synthetic-notes")).singleElement()
                .satisfies(article -> {
                    assertThat(article.id()).isEqualTo(UUID.fromString(SYNTHETIC_ID));
                    assertThat(article.title()).isEqualTo("Synthetic Notes");
                    assertThat(article.text()).isEqualTo("SYN-article text.\n");
                });
    }

    @Test
    void aDirectoryLocationWithoutTrailingSlashIsReadAsDirectory(@TempDir final Path directory) throws IOException {
        Files.writeString(directory.resolve("synthetic-notes.md"), synthetic(SYNTHETIC_ID, "Synthetic Notes"));
        String location = "file:" + directory.toAbsolutePath();

        var articles = new ClassPathArticleRepository(location).findAll();

        assertThat(location).doesNotEndWith("/");
        assertThat(articles).extracting(Article::slug).contains("synthetic-notes");
    }

    @Test
    void withoutLocationOrDirectoryOnlyTheClassPathArticlesAreRead(@TempDir final Path directory) {
        var classPathOnly = new ClassPathArticleRepository().findAll();

        assertThat(new ClassPathArticleRepository("").findAll()).isEqualTo(classPathOnly);
        assertThat(new ClassPathArticleRepository("  ").findAll()).isEqualTo(classPathOnly);
        assertThat(new ClassPathArticleRepository(new PathMatchingResourcePatternResolver(), null).findAll()).isEqualTo(classPathOnly);
        assertThat(new ClassPathArticleRepository(directory.resolve("missing").toUri().toString()).findAll())
                .isEqualTo(classPathOnly);
    }

    @Test
    void aMissingDirectoryIsNotListed() throws IOException {
        when(resolver.getResources(ClassPathArticleRepository.LOCATION)).thenReturn(new Resource[0]);
        Resource missing = mock(Resource.class);
        when(resolver.getResource("file:/data/articles/")).thenReturn(missing);

        assertThat(new ClassPathArticleRepository(resolver, "file:/data/articles/").findAll()).isEmpty();
        verify(resolver).getResources(ClassPathArticleRepository.LOCATION);
        verify(resolver).getResource("file:/data/articles/");
        verifyNoMoreInteractions(resolver);
    }

    @Test
    void duplicateSlugsAcrossClassPathAndDirectoryAreRejected(@TempDir final Path directory) throws IOException {
        Files.writeString(directory.resolve("changelog.md"), synthetic(SYNTHETIC_ID, "Synthetic Changelog"));

        assertThatThrownBy(() -> new ClassPathArticleRepository(directory.toUri().toString()).findAll())
                .isInstanceOf(IllegalStateException.class).hasMessage("Duplicate article slug: changelog");
    }

    @Test
    void duplicateIdsAcrossClassPathAndDirectoryAreRejected(@TempDir final Path directory) throws IOException {
        Files.writeString(directory.resolve("synthetic-copy.md"), synthetic(CHANGELOG_ID, "Synthetic Copy"));

        assertThatThrownBy(() -> new ClassPathArticleRepository(directory.toUri().toString()).findAll())
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Duplicate article id " + CHANGELOG_ID)
                .hasMessageContaining("'synthetic-copy'");
    }

    @Test
    void anUnlistableDirectoryFailsLoudly() throws IOException {
        when(resolver.getResources(ClassPathArticleRepository.LOCATION)).thenReturn(new Resource[0]);
        Resource existing = mock(Resource.class);
        when(existing.exists()).thenReturn(true);
        when(resolver.getResource("file:/data/articles")).thenReturn(existing);
        when(resolver.getResources("file:/data/articles/*.md")).thenThrow(new IOException("gone"));

        assertThatThrownBy(() -> new ClassPathArticleRepository(resolver, "file:/data/articles").findAll())
                .isInstanceOf(UncheckedIOException.class).hasMessage("Unable to list the articles");
    }

    @Test
    void variantsOfOtherLanguagesAreReadNextToTheDefaultFile(@TempDir final Path directory) throws IOException {
        Files.writeString(directory.resolve("notes.md"), synthetic(SYNTHETIC_ID, "Notes"));
        Files.writeString(directory.resolve("notes.de.md"), synthetic(SYNTHETIC_ID, "Notizen"));
        Files.writeString(directory.resolve("v1.5.md"), synthetic("5e000000-00a7-4000-8000-000000000003", "Version"));
        Files.writeString(directory.resolve("zz-notes.xx.md"),
                synthetic("5e000000-00a7-4000-8000-000000000004", "Unknown language"));

        var articles = new ClassPathArticleRepository(directory.toUri().toString()).findAll();

        assertThat(articles).filteredOn(article -> article.slug().equals("notes"))
                .extracting(Article::language, Article::title)
                .containsExactlyInAnyOrder(org.assertj.core.groups.Tuple.tuple(Locale.ENGLISH, "Notes"),
                        org.assertj.core.groups.Tuple.tuple(Locale.GERMAN, "Notizen"));
        assertThat(articles).extracting(Article::slug).contains("v1.5", "zz-notes.xx");
    }

    @Test
    void aVariantWithoutDefaultFileIsRejected(@TempDir final Path directory) throws IOException {
        Files.writeString(directory.resolve("lonely.de.md"), synthetic(SYNTHETIC_ID, "Allein"));

        assertThatThrownBy(() -> new ClassPathArticleRepository(directory.toUri().toString()).findAll())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Article 'lonely' has a variant in the language 'de' but no default file lonely.md");
    }

    @Test
    void aVariantWithAnotherIdIsRejected(@TempDir final Path directory) throws IOException {
        Files.writeString(directory.resolve("notes.md"), synthetic(SYNTHETIC_ID, "Notes"));
        Files.writeString(directory.resolve("notes.de.md"),
                synthetic("5e000000-00a7-4000-8000-000000000005", "Notizen"));

        assertThatThrownBy(() -> new ClassPathArticleRepository(directory.toUri().toString()).findAll())
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("has another id in the language");
    }

    @Test
    void aDuplicateVariantIsRejected() throws IOException {
        when(resolver.getResources(ClassPathArticleRepository.LOCATION)).thenReturn(new Resource[] {
                file("notes.de.md", CHANGELOG_ID), file("notes.de.md", CHANGELOG_ID)});

        assertThatThrownBy(() -> new ClassPathArticleRepository(resolver).findAll())
                .isInstanceOf(IllegalStateException.class).hasMessage("Duplicate article slug: notes.de");
    }

    private static String synthetic(final String id, final String title) {
        return "---\nid: " + id + "\ntitle: \"" + title + "\"\n---\nSYN-article text.\n";
    }

    private static Resource file(final String name, final String id) {
        return new ByteArrayResource(("---\nid: " + id + "\ntitle: \"" + name + "\"\n---\ntext")
                .getBytes(StandardCharsets.UTF_8)) {
            @Override
            public String getFilename() {
                return name;
            }
        };
    }
}
