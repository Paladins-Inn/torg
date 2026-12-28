/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * The evidence of a consent to the naming of an operative in Core Earth News (ADR-041); for ADMIN only.
 *
 * @param id             the id of the evidence.
 * @param operative      the id of the operative.
 * @param profile        the id of the user profile that consented.
 * @param granted        the time of the consent.
 * @param ended          the time of its end or of its renewal; absent while it exists.
 * @param declaration    the version of the confirmed declaration.
 * @param language       the language in which the user read it.
 * @param handlerName    the name of the user profile at the time of the consent.
 * @param handlerEmail   the email address of the user profile at the time of the consent, if it had one.
 * @param profileDeleted the time of the deletion of the user profile; absent while it exists.
 * @param deleteAfter    the end of the retention; absent while the user profile exists.
 * @param heldSince      the time since which an admin holds the deletion; absent without a hold.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record NewsConsentEvidenceDto(
        UUID id,
        UUID operative,
        UUID profile,
        OffsetDateTime granted,
        OffsetDateTime ended,
        String declaration,
        String language,
        String handlerName,
        String handlerEmail,
        OffsetDateTime profileDeleted,
        OffsetDateTime deleteAfter,
        OffsetDateTime heldSince
) {
}
