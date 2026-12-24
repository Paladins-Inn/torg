/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.api;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.UUID;

/**
 * One old system information in the list of the REST API (ADR-059).
 *
 * @param id       the id.
 * @param status   {@code current} or {@code archived}.
 * @param excerpt  the beginning of the text in the default language.
 * @param start    the start of the time window; absent for at once.
 * @param end      the end of the time window; absent for until deleted.
 * @param created  when the message was created.
 * @param modified when the message was changed last.
 * @param archived when the message stopped being current.
 * @param author   the display name of the creator, after a change of the last editor; absent for older messages.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SystemInformationSummaryDto(UUID id, String status, String excerpt, String start, String end,
                                          String created, String modified, String archived,
                                          String author) {
}
