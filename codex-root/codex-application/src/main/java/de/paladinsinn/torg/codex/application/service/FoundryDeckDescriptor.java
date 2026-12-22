/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.domain.deck.DeckCard;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Builds the {@code deck.yaml} manifest of a Foundry VTT Standard Deck Format archive (ADR-032),
 * version {@code 0.6}: one {@code ---}-separated document per card, {@code img}/{@code back} paths
 * relative to the archive's sibling {@code images/} folder.
 *
 * <p>Pure string building -- framework-free, so the exact text is unit-testable byte for byte.
 */
public final class FoundryDeckDescriptor {

    private static final String SDF_VERSION = "0.6";
    private static final Pattern UNSAFE_CODE_CHARACTERS = Pattern.compile("[:#\\r\\n]");

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) requires a declared private constructor in a utility class.
    private FoundryDeckDescriptor() {
    }

    /**
     * Renders the {@code deck.yaml} text for every given card, in order.
     *
     * @param deckName  the deck's display name, used as a prefix for each card's {@code name}
     * @param cards     the owned cards, in the order they should appear in the deck
     * @param extension the image file extension, without a leading dot (always {@code "webp"} for SDF)
     * @return the deck.yaml content, LF-terminated, no trailing {@code ---}
     */
    public static String render(final String deckName, final List<DeckCard> cards, final String extension) {
        StringBuilder yaml = new StringBuilder();
        for (int i = 0; i < cards.size(); i++) {
            DeckCard card = cards.get(i);
            String code = card.code();
            if (UNSAFE_CODE_CHARACTERS.matcher(code).find()) {
                throw new IllegalArgumentException("Card code contains a YAML-unsafe character: " + code);
            }
            if (i > 0) {
                yaml.append("---\n");
            }
            yaml.append("name: ").append(deckName).append(' ').append(code).append('\n');
            yaml.append("sdfv: ").append(SDF_VERSION).append('\n');
            yaml.append("img: ").append(code).append('.').append(extension).append('\n');
            yaml.append("back: back.").append(extension).append('\n');
            yaml.append("qty: 1\n");
        }
        return yaml.toString();
    }
}
