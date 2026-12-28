/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.content.article.ArticleImage;
import de.paladinsinn.torg.core.content.article.ArticleImageReference;
import de.paladinsinn.torg.core.content.article.ArticleRenderContext;
import de.paladinsinn.torg.core.domain.image.Image;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The image references of CEN (ADR-042, ADR-054, ADR-065): a news text shows only the images of its article, and a
 * rendering without the list of images resolves every stored image.
 */
class CenArticleImageResolverTest {
    private static final UUID OWN = UUID.fromString("00000000-0000-4000-8000-00000000000a");
    private static final UUID FOREIGN = UUID.fromString("00000000-0000-4000-8000-00000000000b");

    private final CenArticleImageResolver resolver = resolver();

    private static CenArticleImageResolver resolver() {
        ImageQuery images = mock(ImageQuery.class);
        when(images.findById(any())).thenAnswer(call -> Optional.of(Image.builder().id(call.getArgument(0)).build()));
        return new CenArticleImageResolver(images);
    }

    private static ArticleImageReference reference(final UUID image) {
        return new ArticleImageReference("image", image.toString().toUpperCase());
    }

    @Test
    void aNewsTextResolvesOnlyTheImagesOfItsArticle() {
        ArticleRenderContext context = new ArticleRenderContext("",
                Map.of(CenArticleImageResolver.IMAGES, CenArticleImageResolver.allowed(List.of(OWN))));

        assertThat(resolver.supports("image")).isTrue();
        assertThat(resolver.resolve(reference(OWN), context)).contains(new ArticleImage(OWN, null));
        assertThat(resolver.resolve(reference(FOREIGN), context)).isEmpty();
    }

    @Test
    void aTextWithoutImagesResolvesNoImage() {
        ArticleRenderContext context = new ArticleRenderContext("",
                Map.of(CenArticleImageResolver.IMAGES, CenArticleImageResolver.allowed(List.of())));

        assertThat(resolver.resolve(reference(OWN), context)).isEmpty();
    }

    @Test
    void imagesThatAreKnownToBeStoredNeedNoQuery() {
        CenArticleImageResolver unasked = new CenArticleImageResolver(id -> {
            throw new AssertionError("The image " + id + " was read.");
        });
        ArticleRenderContext context = new ArticleRenderContext("",
                Map.of(CenArticleImageResolver.STORED_IMAGES, CenArticleImageResolver.allowed(List.of(OWN))));
        ArticleRenderContext none = new ArticleRenderContext("",
                Map.of(CenArticleImageResolver.STORED_IMAGES, CenArticleImageResolver.allowed(List.of())));

        assertThat(unasked.resolve(reference(OWN), context)).contains(new ArticleImage(OWN, null));
        assertThat(unasked.resolve(reference(FOREIGN), context)).isEmpty();
        assertThat(unasked.resolve(reference(OWN), none)).isEmpty();
        assertThat(unasked.resolve(new ArticleImageReference("image", ""), none)).isEmpty();
    }

    @Test
    void aRenderingWithoutTheListResolvesEveryStoredImage() {
        assertThat(resolver.resolve(reference(FOREIGN), ArticleRenderContext.EMPTY))
                .contains(new ArticleImage(FOREIGN, null));
    }
}
