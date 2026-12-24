/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.api;

import java.util.Map;

/**
 * The body that creates or changes a system information in the REST API (ADR-059).
 *
 * @param texts   the Markdown texts by language code; the text of the default language is required.
 * @param start   the start of the time window in UTC, for example {@code 2026-12-24T00:00:00Z}; absent for at once.
 * @param end     the end of the time window in UTC (inclusive); absent for until deleted.
 * @param version the version of the changed message; required for a change, ignored for a new message.
 */
public record SystemInformationWriteDto(Map<String, String> texts, String start, String end, Long version) {
}
