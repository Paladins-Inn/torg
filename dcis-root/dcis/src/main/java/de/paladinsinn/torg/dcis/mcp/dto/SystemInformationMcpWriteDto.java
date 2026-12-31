/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp.dto;

import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * The fields of a system information message that an admin writes (ADR-059); the fields of the REST API, all optional
 * in the schema of the tool, so that the use case reports what is missing.
 *
 * @param texts   the texts by language tag.
 * @param start   the start of the display (ISO 8601); now if empty.
 * @param end     the end of the display (ISO 8601); none if empty.
 * @param version the version read before an edit (the exception of ADR-059); ignored when publishing.
 */
public record SystemInformationMcpWriteDto(@Nullable Map<String, String> texts, @Nullable String start,
                                           @Nullable String end, @Nullable Long version) {
}
