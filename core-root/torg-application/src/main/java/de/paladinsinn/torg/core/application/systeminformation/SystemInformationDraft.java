/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.application.systeminformation;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * The content of a new or changed system information as an administrator enters it (ADR-059).
 *
 * @param texts the Markdown texts by language code; blank texts count as missing.
 * @param start the start of the time window, {@code null} for at once.
 * @param end   the end of the time window (inclusive), {@code null} for until deleted.
 */
public record SystemInformationDraft(Map<String, String> texts, OffsetDateTime start, OffsetDateTime end) {
}
