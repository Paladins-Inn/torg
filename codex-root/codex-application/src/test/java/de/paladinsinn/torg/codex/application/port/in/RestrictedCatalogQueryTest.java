/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import de.paladinsinn.torg.codex.domain.access.EntryAccess;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** Verifies the default read methods of {@link RestrictedCatalogQuery}. */
class RestrictedCatalogQueryTest {

    private static final int NEXT_OFFSET = 25;

    private final UUID id = UUID.randomUUID();
    private final ProductBoundEntry entry = mock(ProductBoundEntry.class);
    private final StubQuery query = new StubQuery();

    @Test
    void peekAllDelegatesToFindAll() {
        assertThat(query.peekAll()).containsExactly(entry);
    }

    @Test
    void findByIdentifierResolvesUuidStringsThroughTheDrmAwareLookup() {
        assertThat(query.findByIdentifier(id.toString())).isEqualTo(EntryAccess.granted(entry));
        assertThat(query.lookups).containsExactly(id);
    }

    @Test
    void findByIdentifierReturnsAbsentForSlugsWithoutLookup() {
        assertThat(query.findByIdentifier("not-a-uuid")).isInstanceOf(EntryAccess.Absent.class);
        assertThat(query.lookups).isEmpty();
    }

    @Test
    void editorialPagesCopyTheirItems() {
        var items = new ArrayList<RestrictedCatalogQuery.EditorialSummary>();
        items.add(new RestrictedCatalogQuery.EditorialSummary(id, "Ape"));
        var page = new RestrictedCatalogQuery.EditorialPage(items, NEXT_OFFSET);
        items.clear();

        assertThat(page.items()).extracting(RestrictedCatalogQuery.EditorialSummary::name).containsExactly("Ape");
        assertThat(page.nextOffset()).isEqualTo(NEXT_OFFSET);
        assertThat(new RestrictedCatalogQuery.EditorialDetail<>(entry).source()).isSameAs(entry);
    }

    /** Grants exactly one known entry. */
    private final class StubQuery implements RestrictedCatalogQuery<ProductBoundEntry> {
        private final List<UUID> lookups = new ArrayList<>();

        @Override
        public EditorialPage editorialSearch(String search, int offset, int limit) {
            return new EditorialPage(List.of(), null);
        }

        @Override
        public Optional<EditorialDetail<ProductBoundEntry>> editorialDetail(UUID detailId) {
            return Optional.empty();
        }

        @Override
        public List<ProductBoundEntry> findAll() {
            return List.of(entry);
        }

        @Override
        public List<ProductBoundEntry> findByCosm(String cosm) {
            return List.of();
        }

        @Override
        public EntryAccess<ProductBoundEntry> findById(UUID lookup) {
            lookups.add(lookup);
            return lookup.equals(id) ? EntryAccess.granted(entry) : EntryAccess.absent();
        }
    }
}
