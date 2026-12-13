/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.Item;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Spell;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers the guard clauses and fall-through branches of {@link EditorialScope.Grants}.
 */
class EditorialScopeCoverageTest {

    private static final UUID ID = UUID.fromString("6f1c2d3e-0000-4000-8000-000000000002");
    private static final EditorialScope.Grants A = new EditorialScope.Grants(false, Set.of("a"));
    private static final EditorialScope.Grants CHIEF = new EditorialScope.Grants(true, Set.of());
    private static final Long MONEY = 15L;
    private static final Integer INFLUENCE = 3;

    /** A product-bound entry type unknown to the editorial field inspection. */
    private record UnknownBoundEntry(UUID id, String name, Set<String> products) implements ProductBoundEntry {
        @Override
        public EntityType entityType() {
            return EntityType.SPELL;
        }
    }

    @Test
    void nothingAllowsAMissingEntry() {
        assertThat(CHIEF.allows(null)).isFalse();
        assertThat(A.allows(null)).isFalse();
        assertThat(EditorialScope.Grants.NONE.allows(null)).isFalse();
    }

    @Test
    void productBoundEntryWithoutProductListIsChiefOnly() {
        Spell unassigned = new Spell(ID, "Spell", null, null, null, null, null, null, null, null, "text", null);

        assertThat(A.allows(unassigned)).isFalse();
        assertThat(CHIEF.allows(unassigned)).isTrue();
    }

    @Test
    void publicationWithoutCodexIdIsChiefOnly() {
        Publication noId = new Publication(ID, null, "Unregistered", 0, null, Set.of());
        Publication blankId = new Publication(ID, "  ", "Unregistered", 0, null, Set.of());
        EditorialScope.Grants blankGrant = new EditorialScope.Grants(false, Set.of("  "));

        assertThat(A.allows(noId)).isFalse();
        assertThat(blankGrant.allows(blankId)).isFalse();
        assertThat(CHIEF.allows(noId)).isTrue();
    }

    @Test
    void unknownProductBoundTypeIsChiefOnlyEvenWhenAssigned() {
        UnknownBoundEntry unknown = new UnknownBoundEntry(ID, "Custom", Set.of("a"));

        assertThat(A.allows(unknown)).isFalse();
        assertThat(CHIEF.allows(unknown)).isTrue();
    }

    @Test
    void moneyAndInfluencePricedItemsAreInScope() {
        Item influenceOnly = item(null, INFLUENCE);
        Item moneyPriced = item(MONEY, INFLUENCE);

        assertThat(A.allows(influenceOnly)).isTrue();
        // Since the price split (ADR-028) the money component is a Long; it carries no markup.
        assertThat(A.allows(moneyPriced)).isTrue();
        assertThat(EditorialScope.Grants.NONE.allows(moneyPriced)).isFalse();
        assertThat(CHIEF.allows(moneyPriced)).isTrue();
    }

    @Test
    void unknownFieldValueTypesAreDeniedByDefault() {
        assertThat(A.field(new Object())).isFalse();
        assertThat(A.field(MONEY)).isTrue();
        assertThat(A.field(INFLUENCE)).isTrue();
    }

    private static Item item(final Long money, final Integer influence) {
        return new Item(ID, "Knife", null, Set.of("a"), "melee", null, null, null, money, influence,
                null, null, null, null, null, "plain", null);
    }
}
