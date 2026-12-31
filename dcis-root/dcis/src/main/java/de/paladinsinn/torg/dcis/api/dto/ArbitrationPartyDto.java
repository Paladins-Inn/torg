/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * A party of an arbitration. Written, only the profile and the role count; the name is for display.
 *
 * @param profile the id of the user profile of the party.
 * @param name    the name of the user profile; read only.
 * @param role    the role of the party.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ArbitrationPartyDto(@Nullable UUID profile, @Nullable String name, @Nullable ArbitrationPartyRole role) {
}
