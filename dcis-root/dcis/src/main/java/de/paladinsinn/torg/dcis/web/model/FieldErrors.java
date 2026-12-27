/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The links of an error summary to the fields of a form (concept accessability.adoc, A11Y-16): the messages of the
 * summary that belong to a field, mapped to the id of that field. The fragment {@code dcis/fragments/errors.jte}
 * renders such a message as a link to its field.
 */
public final class FieldErrors {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private FieldErrors() {
    }

    /**
     * @param errors     the messages of the summary.
     * @param fieldError the error text at the field: one message, or several joined by a space; {@code null} if the
     *                   field is valid.
     * @param fieldId    the id of the field.
     * @return the messages of the summary that the error text of the field contains, mapped to the id of the field;
     *         empty if the field is valid.
     */
    public static Map<String, String> of(final List<String> errors, final String fieldError, final String fieldId) {
        Map<String, String> fields = new LinkedHashMap<>();
        if (fieldError == null) {
            return fields;
        }
        for (String error : errors) {
            if (!error.isEmpty() && fieldError.contains(error)) {
                fields.put(error, fieldId);
            }
        }
        return fields;
    }
}
