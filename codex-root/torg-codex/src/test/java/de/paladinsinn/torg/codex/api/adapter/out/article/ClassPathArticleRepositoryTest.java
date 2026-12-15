/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.adapter.out.article;

import de.paladinsinn.torg.codex.domain.model.Article;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.AbstractResource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The read-only article store (ADR-045) reads every {@code articles/*.md} file of the class path and rejects
 * ambiguous slugs or ids.
 */
class ClassPathArticleRepositoryTest {
    private static final String CHANGELOG_ID = "b3a08d46-d21c-48f4-a733-db747f9051f3";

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
        assertThat(articles).filteredOn(article -> article.slug().equals("credits")).singleElement()
                .extracting(Article::id).isEqualTo(UUID.fromString("64e12c96-cd8f-41b4-8c90-b047428f0dba"));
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
