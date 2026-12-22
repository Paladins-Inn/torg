/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.UUID;

/**
 * A profile on the blacklist of another profile (ADR-056).
 *
 * @param id   the id of the blocked profile.
 * @param name the name of the blocked profile; absent if the caller may not see the blocked profile.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record BlacklistedProfileDto(UUID id, String name) {
}
