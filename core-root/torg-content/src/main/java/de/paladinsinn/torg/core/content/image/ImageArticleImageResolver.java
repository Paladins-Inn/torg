/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image;

import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.content.article.ArticleImage;
import de.paladinsinn.torg.core.content.article.ArticleImageReference;
import de.paladinsinn.torg.core.content.article.ArticleImageResolver;
import de.paladinsinn.torg.core.content.article.ArticleRenderContext;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Resolves the image reference {@code image:<uuid>} of an article to an uploaded image of the shared image function
 * (ADR-042, ADR-054). A reference that is no UUID or names no stored image is not resolved, so the article shows its
 * alternative text instead of a broken image.
 */
@Slf4j
@RequiredArgsConstructor
public class ImageArticleImageResolver implements ArticleImageResolver {
    /** The scheme of the reference. */
    public static final String SCHEME = "image";
    private static final Pattern UUID_SHAPE = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    @NonNull
    private final ImageQuery images;

    @Override
    public boolean supports(final String scheme) {
        return SCHEME.equals(scheme);
    }

    @Override
    public Optional<ArticleImage> resolve(final ArticleImageReference reference, final ArticleRenderContext context) {
        if (!UUID_SHAPE.matcher(reference.path()).matches()) {
            log.debug("Image reference is no UUID. reference={}", reference.path());
            return Optional.empty();
        }
        return images.findById(UUID.fromString(reference.path())).map(image -> new ArticleImage(image.getId(), null));
    }
}
