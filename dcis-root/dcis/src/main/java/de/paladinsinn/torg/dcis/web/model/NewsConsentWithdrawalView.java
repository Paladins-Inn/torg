/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import java.util.List;

/**
 * The page that asks for a confirmation before a consent to the naming in Core Earth News ends (ADR-041).
 *
 * @param frame     the layout data.
 * @param id        the id of the operative.
 * @param name      the name of the operative.
 * @param action    the URL the form is posted to.
 * @param cancelUrl the detail page of the operative.
 * @param onRequest whether an admin who is not the handler has to confirm that the handler requested the withdrawal.
 * @param errors    the errors to show at the top of the form.
 * @author klenkes74
 * @since 4.2.0
 */
public record NewsConsentWithdrawalView(Frame frame, String id, String name, String action, String cancelUrl,
                                        boolean onRequest, List<String> errors) {
}
