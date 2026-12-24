/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.web;

import java.util.List;

/**
 * What the fragment {@code torg/system-information/form.jte} shows (ADR-059).
 *
 * @param action        the target of the form (method POST).
 * @param texts         the text fields, the default language first.
 * @param startDate     the first day of the window as {@code yyyy-MM-dd}; empty for none.
 * @param endDate       the last day of the window as {@code yyyy-MM-dd}; empty for none.
 * @param version       the version of the changed message; {@code null} for a new message.
 * @param startError    the error text of the start; {@code null} for none.
 * @param endError      the error text of the end; {@code null} for none.
 * @param errors        the error texts that belong to no field.
 * @param maxLength     the maximum length of a text.
 * @param cancelUrl     the target of the cancel link.
 * @param csrfParameter the name of the CSRF parameter; {@code null} without CSRF protection.
 * @param csrfToken     the CSRF token; {@code null} without CSRF protection.
 */
public record SystemInformationFormView(String action, List<SystemInformationTextField> texts, String startDate,
                                        String endDate, Long version, String startError, String endError,
                                        List<String> errors, int maxLength, String cancelUrl, String csrfParameter,
                                        String csrfToken) {
    /** Copies the lists. */
    public SystemInformationFormView {
        texts = List.copyOf(texts);
        errors = List.copyOf(errors);
    }
}
