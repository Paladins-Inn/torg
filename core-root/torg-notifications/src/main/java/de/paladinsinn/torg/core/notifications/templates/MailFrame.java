/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.templates;

import java.util.Locale;
import java.util.Set;

/**
 * The parameter of the JTE HTML frame of an email ({@code torg/notifications/mail-frame.jte}). The frame escapes
 * every value by its HTML context and inserts only {@link #body()} without escaping.
 *
 * @param lang         the language tag of the recipient, for the lang attribute of the html element
 * @param dir          the writing direction, {@code ltr} or {@code rtl}
 * @param title        the subject
 * @param brandName    the name of the sender
 * @param accentColour the accent colour as {@code #rrggbb}
 * @param footer       a footer line, may be {@code null}
 * @param body         the sanitised HTML of the message
 */
public record MailFrame(String lang, String dir, String title, String brandName, String accentColour, String footer,
                        String body) {
    private static final Set<String> RIGHT_TO_LEFT = Set.of("ar", "dv", "fa", "he", "ps", "ur", "yi");

    /** @return the writing direction of the locale */
    public static String direction(Locale locale) {
        return RIGHT_TO_LEFT.contains(locale.getLanguage()) ? "rtl" : "ltr";
    }
}
