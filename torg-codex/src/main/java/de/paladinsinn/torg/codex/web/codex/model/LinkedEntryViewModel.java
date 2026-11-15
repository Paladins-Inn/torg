/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;

/**
 * View model for an accessible referenced codex entry link inside an embedded detail list.
 *
 * @param name       display name
 * @param detailPath canonical slug detail URL
 * @param targetArea target catalog area
 */
public record LinkedEntryViewModel(String name, String detailPath, CatalogArea targetArea) {
}
