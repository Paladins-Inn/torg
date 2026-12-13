/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria.PublicationFilter;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria.SortDirection;
import de.paladinsinn.torg.codex.domain.catalog.GroupingDimension;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Verifies the normalization and filter detection of {@link CatalogFilterCriteria}. */
class CatalogFilterCriteriaTest {

    @Test
    void sortDirectionParsesOnlyDescendingCaseInsensitively() {
        assertThat(SortDirection.fromParam(" DeSc ")).isEqualTo(SortDirection.DESC);
        assertThat(SortDirection.fromParam("asc")).isEqualTo(SortDirection.ASC);
        assertThat(SortDirection.fromParam("sideways")).isEqualTo(SortDirection.ASC);
        assertThat(SortDirection.fromParam(null)).isEqualTo(SortDirection.ASC);
    }

    @Test
    void sortDirectionRendersAndToggles() {
        assertThat(SortDirection.DESC.paramValue()).isEqualTo("desc");
        assertThat(SortDirection.ASC.paramValue()).isEqualTo("asc");
        assertThat(SortDirection.ASC.toggled()).isEqualTo(SortDirection.DESC);
        assertThat(SortDirection.DESC.toggled()).isEqualTo(SortDirection.ASC);
    }

    @Test
    void missingValuesFallBackToDefaults() {
        var criteria = new CatalogFilterCriteria(null, null, null, null, null, null);

        assertThat(criteria.query()).isEmpty();
        assertThat(criteria.cosms()).isEmpty();
        assertThat(criteria.groupings()).isEmpty();
        assertThat(criteria.sortKey()).isEqualTo("name");
        assertThat(criteria.direction()).isEqualTo(SortDirection.ASC);
        assertThat(criteria.publication()).isInstanceOf(PublicationFilter.None.class);
        assertThat(criteria.hasActiveFilters()).isFalse();
        assertThat(criteria).isEqualTo(CatalogFilterCriteria.empty());
    }

    @Test
    void valuesAreTrimmedNormalizedAndBlankEntriesDropped() {
        var groupings = new HashMap<GroupingDimension, Set<String>>();
        groupings.put(null, Set.of("ignored"));
        groupings.put(GroupingDimension.TAG, new HashSet<>(Arrays.asList("Magic Items", null, "  ", "!!!")));
        groupings.put(GroupingDimension.CLEARANCE, Set.of("--"));
        groupings.put(GroupingDimension.RACE, null);

        var criteria = new CatalogFilterCriteria("  fire ", new HashSet<>(Arrays.asList("Nile Empire", null, " ")),
                groupings, "  cost ", SortDirection.DESC);

        assertThat(criteria.query()).isEqualTo("fire");
        assertThat(criteria.cosms()).containsExactly("nile-empire");
        assertThat(criteria.groupings()).containsOnlyKeys(GroupingDimension.TAG);
        assertThat(criteria.groupings().get(GroupingDimension.TAG)).containsExactly("magic-items");
        assertThat(criteria.sortKey()).isEqualTo("cost");
        assertThat(criteria.direction()).isEqualTo(SortDirection.DESC);
        assertThat(new CatalogFilterCriteria("", Set.of(), Map.of(), "   ", SortDirection.ASC).sortKey())
                .isEqualTo("name");
    }

    @Test
    void eachCriterionAloneActivatesFiltering() {
        assertThat(new CatalogFilterCriteria("x", Set.of(), Map.of(), "name", SortDirection.ASC).hasActiveFilters())
                .isTrue();
        assertThat(new CatalogFilterCriteria("", Set.of("orrorsh"), Map.of(), "name", SortDirection.ASC)
                .hasActiveFilters()).isTrue();
        assertThat(new CatalogFilterCriteria("", Set.of(), Map.of(GroupingDimension.TAG, Set.of("magic")), "name",
                SortDirection.ASC).hasActiveFilters()).isTrue();
        assertThat(new CatalogFilterCriteria("", Set.of(), Map.of(), "name", SortDirection.ASC,
                new PublicationFilter.Invalid()).hasActiveFilters()).isTrue();
        assertThat(new CatalogFilterCriteria("", Set.of(), Map.of(), "name", SortDirection.ASC,
                new PublicationFilter.ByUuid(UUID.randomUUID())).hasActiveFilters()).isTrue();
    }

    @Test
    void publicationFilterByUuidRequiresAnId() {
        assertThatThrownBy(() -> new PublicationFilter.ByUuid(null)).isInstanceOf(NullPointerException.class);
    }
}
