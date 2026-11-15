/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.DetailAccessOutcome;
import de.paladinsinn.torg.codex.domain.catalog.GroupingDimension;

/**
 * Driven port reporting channel-agnostic catalog usage events from core use cases to the
 * observability adapter (FR-017, SC-008).
 *
 * <p>Implementations MUST NOT record caller identity, credentials, or owned-product sets.
 */
public interface CatalogUsageObserver {

    /**
     * No-op observer used by default constructors in isolated unit tests.
     */
    CatalogUsageObserver NO_OP = new CatalogUsageObserver() {
        @Override
        public void categoryAccessed(final CatalogArea area) {
        }

        @Override
        public void cosmAccessed(final String cosmSlug) {
        }

        @Override
        public void groupingAccessed(final GroupingDimension dimension, final String groupKey) {
        }

        @Override
        public void detailAccessed(final CatalogArea area, final String entrySlug, final DetailAccessOutcome outcome) {
        }

        @Override
        public void detailNotFound(final CatalogArea area) {
        }
    };

    void categoryAccessed(CatalogArea area);

    void cosmAccessed(String cosmSlug);

    void groupingAccessed(GroupingDimension dimension, String groupKey);

    void detailAccessed(CatalogArea area, String entrySlug, DetailAccessOutcome outcome);

    void detailNotFound(CatalogArea area);
}
