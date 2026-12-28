/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.dcis.domain.model.NewsConsentDeclaration;

import java.util.List;

/**
 * The page on which the handler consents to the naming of an operative in Core Earth News (ADR-041).
 *
 * @param frame       the layout data.
 * @param id          the id of the operative.
 * @param name        the name of the operative.
 * @param action      the URL the form is posted to.
 * @param cancelUrl   the detail page of the operative.
 * @param declaration the present declaration in the language of the user.
 * @param renewal     whether a consent with an earlier declaration exists.
 * @param errors      the errors to show at the top of the form.
 * @author klenkes74
 * @since 4.2.0
 */
public record NewsConsentFormView(Frame frame, String id, String name, String action, String cancelUrl,
                                  NewsConsentDeclaration declaration, boolean renewal, List<String> errors) {
}
