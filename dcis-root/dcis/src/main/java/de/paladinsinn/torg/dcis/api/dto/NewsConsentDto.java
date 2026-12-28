/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.OffsetDateTime;

/**
 * The consent of the handler to the naming of an operative in Core Earth News (ADR-041).
 *
 * @param granted            whether the consent exists.
 * @param since              the time of the consent or of its renewal; absent without a consent.
 * @param declaration        the version of the declaration that the handler confirmed; absent without a consent.
 * @param presentDeclaration the present declaration in the language of the request; a consent names its version.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record NewsConsentDto(boolean granted, OffsetDateTime since, String declaration,
                             NewsConsentDeclarationDto presentDeclaration) {
}
