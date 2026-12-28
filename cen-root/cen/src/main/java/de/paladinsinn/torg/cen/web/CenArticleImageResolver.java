/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.content.article.ArticleImage;
import de.paladinsinn.torg.core.content.article.ArticleImageReference;
import de.paladinsinn.torg.core.content.article.ArticleRenderContext;
import de.paladinsinn.torg.core.content.image.ImageArticleImageResolver;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Collection;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The resolver of the image reference {@code image:<uuid>} of CEN (ADR-042, ADR-054, ADR-065). It replaces the resolver
 * of torg-content. A news article MAY only show its own images: the rendering of an article names them in the context
 * attribute {@value #IMAGES}, and a reference to any other image is not resolved, so its alternative text stays. A
 * rendering without the attribute, for example of a file-based article, resolves every stored image like the resolver
 * of torg-content.
 */
@Component
public class CenArticleImageResolver extends ImageArticleImageResolver {
    /** The context attribute with the ids of the images that the rendered text may show, separated by commas. */
    public static final String IMAGES = "cen.images";
    /**
     * The context attribute with the ids of images that the rendered text may show and that are known to be stored, in
     * the form of {@link #IMAGES}, which it replaces. The resolver reads no image for it, so a page with many teasers
     * needs no query for each image.
     */
    public static final String STORED_IMAGES = "cen.stored-images";

    /**
     * @param images the read use case of the images.
     */
    public CenArticleImageResolver(final ImageQuery images) {
        super(images);
    }

    /**
     * @param images the images that a text may show.
     * @return the value of the context attribute {@value #IMAGES} or {@value #STORED_IMAGES}.
     */
    public static String allowed(final Collection<UUID> images) {
        return images.stream().map(UUID::toString).collect(Collectors.joining(","));
    }

    @Override
    public Optional<ArticleImage> resolve(final ArticleImageReference reference, final ArticleRenderContext context) {
        Optional<String> stored = context.attribute(STORED_IMAGES);
        if (stored.isPresent()) {
            return stored.filter(images -> names(images, reference)).filter(images -> !images.isEmpty())
                    .map(images -> new ArticleImage(UUID.fromString(reference.path()), null));
        }
        if (context.attribute(IMAGES).filter(images -> !names(images, reference)).isPresent()) {
            return Optional.empty();
        }
        return super.resolve(reference, context);
    }

    private static boolean names(final String images, final ArticleImageReference reference) {
        return Arrays.asList(images.split(",")).contains(reference.path().toLowerCase(Locale.ROOT));
    }
}
