/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The XP balance of a faction on its detail page (ADR-062) and the form that changes it.
 *
 * @param balance   the localised balance.
 * @param value     the value of the number field: the stored balance, or the submitted value after an error.
 * @param expectedBalance the balance that the page shows, sent back hidden, so a second submit books nothing.
 * @param canChange whether the viewer may change the balance (JUDGE, ORGA, ADMIN).
 * @param action    the target of the form.
 * @param errors    the localised errors of the last change.
 */
public record FactionXpView(String balance, String value, int expectedBalance, boolean canChange, String action,
                            List<String> errors) {
}
