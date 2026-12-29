/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.persistence.history.web.HistoryForm;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.support.TestLocalizer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** The messages of a rejected history entry are at their inputs (A11Y-16). */
class HistoryErrorsTest {
    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @BeforeEach
    void useEnglish() {
        LocaleContextHolder.setLocale(Locale.UK);
    }

    @Test
    void theTypeAndTheTextHaveTheirOwnMessages() {
        assertThat(HistoryErrors.of(List.of(Violation.of("type", Violation.REQUIRED),
                Violation.of("data", Violation.REQUIRED)), TestLocalizer.create())).containsExactly(
                new HistoryForm.Error(HistoryForm.TYPE_INPUT, "Type is required."),
                new HistoryForm.Error(HistoryForm.TEXT_INPUT, "Data is required."));
    }
}
