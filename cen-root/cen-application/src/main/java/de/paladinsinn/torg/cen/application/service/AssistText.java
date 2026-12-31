/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.service;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The checks of an answer of the AI service (ADR-071): it links and shows nothing that the request did not hold, and it
 * fits into its field.
 */
final class AssistText {
    /** The address of a Markdown link or image, of an autolink, of a bare web address, and of an image of the article. */
    private static final Pattern ADDRESS = Pattern.compile(
            "]\\(\\s*<?([^)\\s>]+)|<([a-z][a-z0-9+.-]*:[^>\\s]+)>|((?:https?|ftp)://[^\\s)\\]<>\"']+)"
                    + "|(image:[0-9a-f-]{36})|\\]:\\s*<?(\\S+?)>?(?:\\s|$)"
                    + "|<a\\s[^>]*href\\s*=\\s*[\"']?([^\"'\\s>]+)|<img\\s[^>]*src\\s*=\\s*[\"']?([^\"'\\s>]+)",
            Pattern.MULTILINE | Pattern.CASE_INSENSITIVE);

    private AssistText() {
    }

    /**
     * @param text a text.
     * @return the addresses that it links or shows.
     */
    static Set<String> addresses(final String text) {
        Set<String> found = new LinkedHashSet<>();
        Matcher matcher = ADDRESS.matcher(text);
        while (matcher.find()) {
            for (int group = 1; group <= matcher.groupCount(); group++) {
                if (matcher.group(group) != null) {
                    found.add(matcher.group(group));
                }
            }
        }
        return found;
    }

    /**
     * @param answer  the answer.
     * @param allowed the addresses that the request held.
     * @return whether the answer links or shows only these addresses.
     */
    static boolean linksOnly(final String answer, final Collection<String> allowed) {
        return allowed.containsAll(addresses(answer));
    }

    /**
     * Cuts a text to its longest length, at the end of a paragraph if there is one, else at the end of a line or a word.
     *
     * @param text the text.
     * @param max  the longest length.
     * @return the text, cut if it is too long.
     */
    static String fit(final String text, final int max) {
        if (text.length() <= max) {
            return text;
        }
        String head = text.substring(0, max);
        for (String boundary : new String[]{"\n\n", "\n", " "}) {
            int end = head.lastIndexOf(boundary);
            if (end > 0) {
                return head.substring(0, end).stripTrailing();
            }
        }
        return head;
    }
}
