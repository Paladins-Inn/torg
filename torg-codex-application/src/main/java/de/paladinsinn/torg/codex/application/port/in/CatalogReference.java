/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import java.util.UUID;

/**
 * Framework-independent representation of a codex entry reference.
 *
 * @param id stable entry identifier
 * @param name display name
 */
public record CatalogReference(UUID id, String name) {
}
