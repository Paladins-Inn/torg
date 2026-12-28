/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

/**
 * The consent that a handler sends (ADR-041).
 *
 * @param declaration the version of the declaration that the user read.
 * @param language    the ISO 639-1 code of the language in which the user read it.
 * @param confirmed   whether the user confirms the declaration.
 */
public record NewsConsentWriteDto(String declaration, String language, boolean confirmed) {
}
