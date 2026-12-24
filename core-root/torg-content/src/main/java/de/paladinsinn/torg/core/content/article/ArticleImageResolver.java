/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.article;

import java.util.Optional;

/**
 * Service provider interface of the image references in articles (ADR-054). An article references an image with the
 * standard Markdown image syntax and a URL scheme of its own, for example {@code ![Alt](image:<uuid>)}. The
 * {@link ArticleRenderer} asks every resolver bean that supports the scheme, in bean order, and the first answer wins.
 *
 * <p>A resolver answers with an image of the shared image function (ADR-042), never with a URL: the renderer builds
 * the URL {@code <context path>/images/<uuid>} itself, so an article can only show images that the application stores
 * itself, and a reader's browser never contacts another server. A reference that no resolver resolves renders no image:
 * the renderer keeps the alternative text as plain text.</p>
 *
 * <p>Resolvers run on every rendering, with the context of the request ({@link ArticleRenderContext}); an
 * implementation MUST NOT keep state of a request.</p>
 */
public interface ArticleImageResolver {
    /**
     * @param scheme the URL scheme of the reference in lower case, without the colon, for example {@code image}.
     * @return {@code true} if the resolver resolves references with this scheme.
     */
    boolean supports(String scheme);

    /**
     * @param reference the reference: scheme and the part after the colon.
     * @param context   the context of the rendering, for example the faction of the request.
     * @return the image; empty if the reference names no existing image.
     */
    Optional<ArticleImage> resolve(ArticleImageReference reference, ArticleRenderContext context);
}
