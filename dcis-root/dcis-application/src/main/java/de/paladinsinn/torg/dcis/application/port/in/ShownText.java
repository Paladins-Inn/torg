/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

/**
 * The comparison of a text that a page showed with the stored one. A browser sends each line break of a form as CR LF,
 * so the kind of a line break is no difference.
 *
 * @author klenkes74
 * @since 4.2.0
 */
public final class ShownText {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private ShownText() {
    }

    /**
     * @param shown  the text that the page showed; {@code null} counts as empty.
     * @param stored the stored text; {@code null} counts as empty.
     * @return {@code true} if both texts are the same.
     */
    public static boolean matches(final String shown, final String stored) {
        return normalized(shown).equals(normalized(stored));
    }

    /**
     * @param text a text; {@code null} counts as empty.
     * @return the text with LF as the only line break.
     */
    static String normalized(final String text) {
        return text == null ? "" : text.replace("\r\n", "\n").replace('\r', '\n');
    }
}
