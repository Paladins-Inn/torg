/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.api;

import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;

import java.util.regex.Pattern;

/** The excerpt of a system information in lists: the beginning of its raw text (ADR-059). */
public final class SystemInformationExcerpts {
    /** The longest excerpt in characters. */
    public static final int LENGTH = 120;
    private static final Pattern WHITE_SPACE = Pattern.compile("\\s+");

    private SystemInformationExcerpts() {
    }

    /**
     * @param message         the message.
     * @param defaultLanguage the language of the excerpt.
     * @return the beginning of the text in the default language with collapsed white space, at most {@value #LENGTH}
     * characters; empty if the message has no text in that language.
     */
    public static String of(final SystemInformation message, final String defaultLanguage) {
        var text = WHITE_SPACE.matcher(message.textFor(defaultLanguage, defaultLanguage).orElse("").strip())
                .replaceAll(" ");
        return text.length() <= LENGTH ? text : text.substring(0, LENGTH - 1) + "…";
    }
}
