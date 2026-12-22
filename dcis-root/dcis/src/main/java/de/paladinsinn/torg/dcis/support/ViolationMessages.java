/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.support;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.domain.model.Violation;

import java.util.ArrayList;
import java.util.List;

/**
 * Translates the violation codes of the domain policies into the language of the current request. The message
 * {@code {0}} is always the display name of the field.
 */
public final class ViolationMessages {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private ViolationMessages() {
    }

    /**
     * @param violation the violation.
     * @param t         the localizer.
     * @return the localized message.
     */
    public static String message(final Violation violation, final MessageLocalizer t) {
        List<Object> args = new ArrayList<>();
        args.add(t.label("field", violation.field()));
        args.addAll(violation.args());
        return t.text(violation.code(), args.toArray());
    }
}
