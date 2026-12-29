/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.events;

import java.util.UUID;

/**
 * The data of the published events of the cosms (ADR-003, event catalogue): only identifiers and the name, because the
 * other fields are bound to products (ADR-019).
 *
 * @param id       the id of the cosm; also {@code ce-subject}.
 * @param revision the revision, which grows with every change.
 * @param slug     the stable slug.
 * @param name     the name.
 */
public record CosmData(UUID id, long revision, String slug, String name) {
}
