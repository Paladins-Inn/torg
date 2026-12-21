/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.configuration;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.out.HistoryTextPort;

import java.util.Objects;

/**
 * The texts of the history service from the resource bundles, in the language of the current request (ADR-044,
 * ADR-053).
 */
public class LocalizedHistoryTextAdapter implements HistoryTextPort {
    private final MessageLocalizer t;

    /**
     * @param t the localizer of the request.
     */
    public LocalizedHistoryTextAdapter(final MessageLocalizer t) {
        this.t = Objects.requireNonNull(t, "t");
    }

    @Override
    public String text(final String key, final Object... arguments) {
        return t.text(key, arguments);
    }
}
