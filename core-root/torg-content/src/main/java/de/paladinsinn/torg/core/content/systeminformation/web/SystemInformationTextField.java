/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.web;

/**
 * One text field of the admin form (ADR-059).
 *
 * @param language the language code, for example {@code de}.
 * @param label    the name of the language in that language, for example {@code Deutsch}.
 * @param value    the entered Markdown text; empty for none.
 * @param error    the error text of the field; {@code null} for none.
 * @param required whether the field is required (the default language).
 */
public record SystemInformationTextField(String language, String label, String value, String error,
                                         boolean required) {
    /** @return the id of the text area. */
    public String id() {
        return "system-information-text-" + language;
    }
}
