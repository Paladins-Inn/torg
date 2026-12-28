/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

/**
 * What a handler submits to consent to the naming of an operative in Core Earth News (ADR-041).
 *
 * @param declaration the version of the declaration that the user read; {@code null} or blank if the request names
 *                    none.
 * @param language    the ISO 639-1 code of the language in which the user read it.
 * @param confirmed   whether the user confirms the declaration.
 * @author klenkes74
 * @since 4.2.0
 */
public record NewsConsentGrant(String declaration, String language, boolean confirmed) {
}
