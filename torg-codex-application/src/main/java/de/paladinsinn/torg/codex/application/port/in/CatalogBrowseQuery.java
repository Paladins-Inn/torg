/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;

/**
 * Driving port for generic 17-area catalog browsing, filtering, and detail lookup (FR-016).
 */
public interface CatalogBrowseQuery {

    CatalogBrowseResult browse(CatalogArea area, CatalogFilterCriteria criteria);

    CatalogDetailResult findDetail(CatalogArea area, String slugOrId);
}
