/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp.dto;

import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * The personal rating of an operative in a debrief.
 *
 * @param operative   the id of the operative.
 * @param success     the success level slug.
 * @param description the description of the performance.
 */
public record OperativeDebriefMcpDto(@Nullable UUID operative, @Nullable String success, @Nullable String description) {
}
