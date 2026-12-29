/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;

import java.util.function.UnaryOperator;

/**
 * What the mapping of an operative to its DTO depends on besides the operative itself.
 *
 * @param t           the localizer of the request.
 * @param caller      the caller, deciding which fields are visible.
 * @param contextPath the context path of the request, prefixed to uploaded portraits.
 * @param cosmLabel   the display name of a cosm by its slug (ADR-043).
 */
public record ApiContext(MessageLocalizer t, OperativeCaller caller, String contextPath, UnaryOperator<String> cosmLabel) {
    // Explicit constructor: it is a record overload that names the cosms by their translations only.
    public ApiContext(final MessageLocalizer t, final OperativeCaller caller, final String contextPath) {
        this(t, caller, contextPath, slug -> t.label("cosm", slug));
    }
}
