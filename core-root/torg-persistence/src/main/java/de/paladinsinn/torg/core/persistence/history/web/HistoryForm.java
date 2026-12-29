/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history.web;

import lombok.Builder;

import java.util.List;

/**
 * The form of a manual entry.
 *
 * @param typeName  the name of the submitted type.
 * @param types     the types that the reader may add.
 * @param maxLength the longest text.
 * @param csrfName  the name of the CSRF parameter; {@code null} for no token.
 * @param csrfToken the CSRF token.
 * @param data      the text to show again after an error; {@code null} for none.
 * @param errors    the errors of a refused entry.
 */
@Builder
public record HistoryForm(String typeName, List<HistoryOption> types, int maxLength, String csrfName, String csrfToken,
                          String data, List<Error> errors) {
    /** The input of the type. */
    public static final String TYPE_INPUT = "type";
    /** The input of the text. */
    public static final String TEXT_INPUT = "data";

    /** Copies the errors. */
    public HistoryForm {
        errors = errors == null ? List.of() : List.copyOf(errors);
    }

    /**
     * @param input an input, {@link #TYPE_INPUT} or {@link #TEXT_INPUT}.
     * @return the error text of the input; {@code null} if it is valid.
     */
    public String error(final String input) {
        List<String> messages = errors.stream().filter(error -> input.equals(error.input())).map(Error::message).toList();
        return messages.isEmpty() ? null : String.join(" ", messages);
    }

    /**
     * An error of a refused entry (concept accessability.adoc, A11Y-16).
     *
     * @param input   the input, {@link #TYPE_INPUT} or {@link #TEXT_INPUT}; {@code null} if the error belongs to no input.
     * @param message the localized message.
     */
    public record Error(String input, String message) {
    }
}
