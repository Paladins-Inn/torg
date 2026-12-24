/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.article;

import java.util.Map;
import java.util.Optional;

/**
 * The context of one rendering of an article (ADR-054): the context path, which prefixes the URLs of the resolved
 * images, and attributes of the request that the {@link ArticleImageResolver}s read, for example the selected faction
 * of the DCIS. The rendered HTML depends on the context, so a cache of rendered articles MUST include the context in
 * its key.
 *
 * @param contextPath the context path of the application, for example {@code ""} or {@code /dcis}; never {@code null}.
 * @param attributes  the attributes of the request; never {@code null}.
 */
public record ArticleRenderContext(String contextPath, Map<String, String> attributes) {
    /** The context without context path and without attributes. */
    public static final ArticleRenderContext EMPTY = new ArticleRenderContext("", Map.of());

    /**
     * @param contextPath the context path; {@code null} counts as {@code ""}.
     * @param attributes  the attributes; {@code null} counts as none.
     */
    public ArticleRenderContext {
        contextPath = contextPath == null ? "" : contextPath;
        attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
    }

    /**
     * @param name the name of the attribute.
     * @return the value of the attribute; empty if it is not set.
     */
    public Optional<String> attribute(final String name) {
        return Optional.ofNullable(attributes.get(name));
    }
}
