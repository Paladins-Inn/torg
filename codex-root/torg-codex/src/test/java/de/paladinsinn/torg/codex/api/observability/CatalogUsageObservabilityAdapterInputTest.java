/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.DetailAccessOutcome;
import de.paladinsinn.torg.codex.domain.catalog.GroupingDimension;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Incomplete inputs of {@link CatalogUsageObservabilityAdapter}: missing areas, outcomes, and dimensions are
 * ignored, blank slugs never create a counter, and a blank entry slug is recorded with the bounded sentinel.
 */
class CatalogUsageObservabilityAdapterInputTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final CatalogUsageObservabilityAdapter adapter = new CatalogUsageObservabilityAdapter(registry);

    @Test
    void ignoresMissingAndBlankInputsWithoutTouchingAnyCounter() {
        int metersBefore = registry.getMeters().size();

        adapter.categoryAccessed(null);
        adapter.cosmAccessed("   ");
        adapter.groupingAccessed(null, "prowess");
        adapter.groupingAccessed(GroupingDimension.PERK_GROUP, " ");
        adapter.detailAccessed(null, "ace-pilot", DetailAccessOutcome.DRM_GRANTED);
        adapter.detailAccessed(CatalogArea.PERK, "ace-pilot", null);
        adapter.detailNotFound(null);

        assertThat(registry.getMeters()).hasSize(metersBefore);
        assertThat(familyCount(CatalogUsageObservabilityAdapter.FAMILY_CATEGORY_COUNTER)).isZero();
        assertThat(familyCount(CatalogUsageObservabilityAdapter.FAMILY_COSM_COUNTER)).isZero();
        assertThat(familyCount(CatalogUsageObservabilityAdapter.FAMILY_GROUPING_COUNTER)).isZero();
        assertThat(familyCount(CatalogUsageObservabilityAdapter.FAMILY_DETAIL_COUNTER)).isZero();
        assertThat(registry.find(CatalogUsageObservabilityAdapter.COSM_COUNTER).counters()).isEmpty();
        assertThat(registry.find(CatalogUsageObservabilityAdapter.GROUPING_COUNTER).counters()).isEmpty();
    }

    @Test
    void notFoundOutcomeIsRecordedWithTheSentinelEntryInsteadOfTheRequestedSlug() {
        adapter.detailAccessed(CatalogArea.SPELL, "caller-chosen-slug", DetailAccessOutcome.NOT_FOUND);

        assertThat(registry.get(CatalogUsageObservabilityAdapter.DETAIL_COUNTER)
                .tag("category", "spells")
                .tag("entry", CatalogUsageObservabilityAdapter.NOT_FOUND_ENTRY_SENTINEL)
                .tag("outcome", "not-found")
                .counter().count()).isEqualTo(1.0);
        assertThat(registry.find(CatalogUsageObservabilityAdapter.DETAIL_COUNTER)
                .tag("entry", "caller-chosen-slug").counters()).isEmpty();
        assertThat(familyCount(CatalogUsageObservabilityAdapter.OUTCOME_NOT_FOUND_COUNTER)).isEqualTo(1.0);
        assertThat(familyCount(CatalogUsageObservabilityAdapter.FAMILY_DETAIL_COUNTER)).isEqualTo(1.0);
    }

    @Test
    void blankEntrySlugIsRecordedWithTheBoundedSentinel() {
        adapter.detailAccessed(CatalogArea.SPELL, " ", DetailAccessOutcome.TEASER);

        assertThat(registry.get(CatalogUsageObservabilityAdapter.DETAIL_COUNTER)
                .tag("category", "spells")
                .tag("entry", CatalogUsageObservabilityAdapter.NOT_FOUND_ENTRY_SENTINEL)
                .tag("outcome", "teaser")
                .counter().count()).isEqualTo(1.0);
        assertThat(familyCount(CatalogUsageObservabilityAdapter.OUTCOME_TEASER_COUNTER)).isEqualTo(1.0);
        assertThat(familyCount(CatalogUsageObservabilityAdapter.OUTCOME_NOT_FOUND_COUNTER)).isZero();
    }

    private double familyCount(final String name) {
        return registry.get(name).counter().count();
    }
}
