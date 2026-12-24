/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.content.article.ArticleImage;
import de.paladinsinn.torg.core.content.article.ArticleImageReference;
import de.paladinsinn.torg.core.content.article.ArticleImageResolver;
import de.paladinsinn.torg.core.content.article.ArticleRenderContext;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import de.paladinsinn.torg.dcis.domain.model.FactionImageKind;
import de.paladinsinn.torg.dcis.domain.model.FactionSlug;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

/**
 * Resolves the faction image references of the articles (ADR-054) to the images of the factions (ADR-042, ADR-043):
 *
 * <ul>
 *     <li>{@code ![Alt](faction:symbol)} and {@code ![Alt](faction:logo)}: the image of the faction selected in the
 *     session, the attribute {@value #FACTION} of the render context;</li>
 *     <li>{@code ![Alt](faction:<slug>:symbol)} and {@code ![Alt](faction:<slug>:logo)}: the image of the named
 *     faction.</li>
 * </ul>
 *
 * <p>A reference to an unknown or deleted faction, to a faction without the image, or to another image kind is not
 * resolved; the article then shows the alternative text. The rendering runs per request and is not cached, so the
 * selected faction of one visitor never shows up for another.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FactionArticleImages implements ArticleImageResolver {
    /** The scheme of the references. */
    public static final String SCHEME = "faction";
    /** The attribute of the render context that holds the slug of the selected faction. */
    public static final String FACTION = "faction";

    private final FactionQuery factions;

    /**
     * @param request the request.
     * @param faction the slug of the faction selected in the session.
     * @return the render context of the articles of the request.
     */
    public static ArticleRenderContext context(final HttpServletRequest request, final String faction) {
        return new ArticleRenderContext(request.getContextPath(), faction == null ? Map.of() : Map.of(FACTION,
                faction));
    }

    @Override
    public boolean supports(final String scheme) {
        return SCHEME.equals(scheme);
    }

    @Override
    public Optional<ArticleImage> resolve(final ArticleImageReference reference, final ArticleRenderContext context) {
        String path = reference.path();
        int colon = path.lastIndexOf(':');
        Optional<String> slug = colon < 0 ? context.attribute(FACTION) : Optional.of(path.substring(0, colon));
        Optional<FactionImageKind> kind = FactionImageKind.ofSlug(path.substring(colon + 1))
                .filter(found -> found != FactionImageKind.FAVICON);
        if (slug.isEmpty() || kind.isEmpty() || !FactionSlug.isValid(slug.get())) {
            log.debug("Faction image reference not resolved. reference={}", path);
            return Optional.empty();
        }
        return factions.findBySlug(slug.get())
                .map(faction -> faction.image(kind.get()))
                .map(FactionArticleImages::toArticleImage);
    }

    private static ArticleImage toArticleImage(final FactionImage image) {
        return new ArticleImage(image.imageId(), image.alt());
    }
}
