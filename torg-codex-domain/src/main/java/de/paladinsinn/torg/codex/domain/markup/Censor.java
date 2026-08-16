/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;

import java.util.Set;

/**
 * Filters and renders product-gated markup in entity text fields.
 *
 * <p>A {@code Censor} is created with a set of product-ids the current user owns
 * and a {@link TorgMarkupService}.  When {@link #apply(String)} is called on a raw
 * text field that may contain {@code <IF:product-id>…</IF>} blocks, it:
 * <ul>
 *   <li>Keeps content inside {@code <IF:id>…</IF>} only when the user owns {@code id}.</li>
 *   <li>Keeps content inside {@code <IF:!id>…</IF>} only when the user does <em>not</em>
 *       own {@code id} (typically a "buy this book" notice).</li>
 *   <li>Processes entity references, raw HTML, game tokens, and markdown.</li>
 * </ul>
 *
 * <p>Usage example:
 * <pre>{@code
 * Censor censor = Censor.of(markupService, Set.of("core-rulebook", "sourcebook-aysle"));
 * String html = cosm.getWorldLaws(censor);
 * }</pre>
 */
public final class Censor {

    private final TorgMarkupService markupService;
    private final Set<String> ownedProducts;

    private Censor(TorgMarkupService markupService, Set<String> ownedProducts) {
        this.markupService = markupService;
        this.ownedProducts = Set.copyOf(ownedProducts);
    }

    /**
     * Creates a {@code Censor} that shows content for the given owned product ids.
     *
     * @param markupService  the rendering pipeline to apply
     * @param ownedProducts  product-ids the user currently owns (without {@code ROLE_} prefix)
     */
    public static Censor of(TorgMarkupService markupService, Set<String> ownedProducts) {
        return new Censor(markupService, ownedProducts);
    }

    /**
     * Creates a {@code Censor} for a user who owns no products.
     * Only {@code <IF:!…>} (upsell) blocks remain visible.
     */
    public static Censor unauthenticated(TorgMarkupService markupService) {
        return new Censor(markupService, Set.of());
    }

    /**
     * Applies the full markup pipeline to {@code rawText} with product-gate filtering.
     *
     * @param rawText the raw text field value; returns {@code null} when {@code null} is passed
     * @return rendered HTML with product-gated blocks resolved
     */
    public String apply(String rawText) {
        if (rawText == null) {
            return null;
        }
        return markupService.render(rawText, ownedProducts);
    }
}
