/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.api;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Map;
import java.util.UUID;

/**
 * One system information in the REST API (ADR-059). Timestamps are ISO 8601 in UTC with seconds and the suffix
 * {@code Z}; absent values are left out.
 *
 * @param id       the id.
 * @param status   {@code current} or {@code archived}.
 * @param texts    the Markdown texts by language code.
 * @param start    the start of the time window; absent for at once.
 * @param end      the end of the time window (inclusive); absent for until deleted.
 * @param shown    whether the bar shows the message now.
 * @param created  when the message was created.
 * @param modified when the message was changed last.
 * @param archived when the message stopped being current; absent for the current message.
 * @param version  the version for optimistic locking.
 * @param author   the display name of the creator, after a change of the last editor; absent for older messages.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SystemInformationDetailDto(UUID id, String status, Map<String, String> texts, String start, String end,
                                         boolean shown, String created, String modified, String archived,
                                         Long version, String author) {
}
