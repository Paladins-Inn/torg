/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.codex;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.UUID;

/**
 * The data of an event of a cosm of the Torg Codex. Unknown fields are ignored, so that the Torg Codex can add some.
 *
 * @param id       the ID of the cosm.
 * @param revision the revision, which grows with every change.
 * @param slug     the slug.
 * @param name     the name.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CosmData(UUID id, long revision, String slug, String name) {
}
