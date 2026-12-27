/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;


import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class GameTokenProcessor {

    private static final Pattern GAME_TOKEN = Pattern.compile("\\[([a-zA-Z][a-zA-Z0-9]*)](?!\\()");

    /**
     * Replaces game-token markup with its HTML representation. The icon is a CSS background, so the element carries
     * its accessible name itself: {@code role="img"} with the name of the token as {@code aria-label}, and the same
     * name as {@code title} for the tooltip (A11Y-24, WCAG 1.1.1).
     *
     * @param text the markup to process
     * @return the processed markup
     */
    public String process(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }

        Matcher matcher = GAME_TOKEN.matcher(text);
        StringBuilder result = new StringBuilder();

        while (matcher.find()) {
            String tokenName = matcher.group(1);
            String cssClass = GameTokenRegistry.cssClassFor(tokenName);
            String displayName = GameTokenRegistry.displayNameFor(tokenName);
            // The name is a fixed text or the token name, which matches [a-zA-Z][a-zA-Z0-9]*: no HTML escaping needed.
            String span = "<span class=\"game-token " + cssClass + "\" role=\"img\" aria-label=\"" + displayName
                    + "\" title=\"" + displayName + "\"></span>";
            matcher.appendReplacement(result, Matcher.quoteReplacement(span));
        }
        matcher.appendTail(result);

        return result.toString();
    }
}
