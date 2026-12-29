/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.core.persistence.history.web.HistoryForm;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.support.ViolationMessages;

import java.util.List;

/**
 * The messages of a rejected manual history entry, each at its input (ADR-053).
 */
final class HistoryErrors {
    private HistoryErrors() {
    }

    /**
     * @param violations the violated rules of the entry.
     * @param t          the localizer.
     * @return the messages with their inputs: the type, or the text for everything else.
     */
    static List<HistoryForm.Error> of(final List<Violation> violations, final MessageLocalizer t) {
        return violations.stream().map(violation -> new HistoryForm.Error(
                "type".equals(violation.field()) ? HistoryForm.TYPE_INPUT : HistoryForm.TEXT_INPUT,
                ViolationMessages.message(violation, t))).toList();
    }
}
