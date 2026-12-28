/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

/**
 * The declaration that belongs to the consent to the naming of an operative in Core Earth News (ADR-041).
 *
 * @param version  the version, a date in ISO 8601.
 * @param language the ISO 639-1 code of the language of the text.
 * @param text     the text; an empty line separates the paragraphs.
 */
public record NewsConsentDeclarationDto(String version, String language, String text) {
}
