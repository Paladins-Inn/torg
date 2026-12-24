/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image;

import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.content.article.ArticleImage;
import de.paladinsinn.torg.core.content.article.ArticleImageReference;
import de.paladinsinn.torg.core.content.article.ArticleRenderContext;
import de.paladinsinn.torg.core.content.article.ArticleRenderer;
import de.paladinsinn.torg.core.domain.image.Image;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The article image reference {@code image:<uuid>} names an uploaded image of the shared image function (ADR-042,
 * ADR-054).
 */
class ImageArticleImageResolverTest {
    private static final UUID ID = UUID.fromString("5e000000-0000-4000-8000-0000000000c1");

    private final ImageQuery query = mock(ImageQuery.class);
    private final ImageArticleImageResolver resolver = new TorgImagesAutoConfiguration()
            .torgImageArticleImageResolver(query);

    @Test
    void supportsOnlyTheSchemeImage() {
        assertThat(resolver.supports("image")).isTrue();
        assertThat(resolver.supports("faction")).isFalse();
    }

    @Test
    void resolvesAStoredImageInAnyCaseOfTheLetters() {
        when(query.findById(ID)).thenReturn(Optional.of(Image.builder().id(ID).build()));

        assertThat(resolver.resolve(new ArticleImageReference("image", ID.toString().toUpperCase()),
                ArticleRenderContext.EMPTY)).contains(new ArticleImage(ID, null));
        verify(query).findById(ID);
    }

    @Test
    void aMissingImageOrNoUuidIsNotResolved() {
        when(query.findById(any())).thenReturn(Optional.empty());

        assertThat(resolver.resolve(new ArticleImageReference("image", ID.toString()), ArticleRenderContext.EMPTY))
                .isEmpty();
        assertThat(new ImageArticleImageResolver(mock(ImageQuery.class))
                .resolve(new ArticleImageReference("image", "../etc"), ArticleRenderContext.EMPTY)).isEmpty();
    }

    @Test
    void noUuidNeverReachesTheStore() {
        ImageQuery untouched = mock(ImageQuery.class);

        new ImageArticleImageResolver(untouched).resolve(new ArticleImageReference("image", "x"),
                ArticleRenderContext.EMPTY);

        verifyNoInteractions(untouched);
    }

    @Test
    void anArticleShowsTheImageOrItsAlternativeText() {
        when(query.findById(ID)).thenReturn(Optional.of(Image.builder().id(ID).build()));
        ArticleRenderer renderer = new ArticleRenderer(List.of(resolver));

        assertThat(renderer.render("![SYN map](image:" + ID + ")")).contains("<img src=\"/images/" + ID + "\"");
        assertThat(renderer.render("![SYN gone](image:" + UUID.randomUUID() + ")")).doesNotContain("<img")
                .contains("SYN gone");
    }

    @Test
    void needsTheImageQuery() {
        assertThatNullPointerException().isThrownBy(() -> new ImageArticleImageResolver(null));
    }
}
