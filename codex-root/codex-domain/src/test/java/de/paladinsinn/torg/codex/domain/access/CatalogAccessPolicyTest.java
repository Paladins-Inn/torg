/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.model.Spell;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogAccessPolicyTest {

    private final CatalogAccessPolicy policy = new CatalogAccessPolicy();

    @Test
    void anonymousCallerIsGrantedFreeTierEntries() {
        assertThat(policy.decide(spell(Set.of("core-rulebook")), OwnedProducts.anonymous()))
                .isEqualTo(AccessDecision.GRANTED);
    }

    @Test
    void anonymousCallerGetsATeaserForOtherProducts() {
        assertThat(policy.decide(spell(Set.of("sourcebook-aysle")), OwnedProducts.anonymous()))
                .isEqualTo(AccessDecision.TEASER);
    }

    @Test
    void ownerIsGrantedOwnedEntries() {
        assertThat(policy.decide(spell(Set.of("sourcebook-aysle")), OwnedProducts.of(Set.of("sourcebook-aysle"))))
                .isEqualTo(AccessDecision.GRANTED);
    }

    @Test
    void ownerWithoutExplicitCoreAuthorityIsGrantedFreeTierEntries() {
        assertThat(policy.decide(spell(Set.of("core-rulebook")), OwnedProducts.of(Set.of("sourcebook-aysle"))))
                .isEqualTo(AccessDecision.GRANTED);
    }

    @Test
    void ownerGetsATeaserForUnownedProducts() {
        assertThat(policy.decide(spell(Set.of("sourcebook-tharkold")), OwnedProducts.of(Set.of("sourcebook-aysle"))))
                .isEqualTo(AccessDecision.TEASER);
    }

    @Test
    void owningAnyOfMultipleProductsGrantsAccess() {
        assertThat(policy.decide(spell(Set.of("sourcebook-tharkold", "sourcebook-aysle")),
                OwnedProducts.of(Set.of("sourcebook-aysle"))))
                .isEqualTo(AccessDecision.GRANTED);
    }

    @Test
    void staleOrUnknownAuthoritiesGrantNothing() {
        assertThat(policy.decide(spell(Set.of("sourcebook-aysle")), OwnedProducts.of(Set.of("DRIVETHRU_USER", "groups"))))
                .isEqualTo(AccessDecision.TEASER);
    }

    @Test
    void entriesWithoutProductsAreUnassigned() {
        assertThat(policy.decide(spell(null), OwnedProducts.anonymous())).isEqualTo(AccessDecision.UNASSIGNED);
        assertThat(policy.decide(spell(Set.of()), OwnedProducts.anonymous())).isEqualTo(AccessDecision.UNASSIGNED);
    }

    @Test
    void blankProductsCountAsUnassigned() {
        Set<String> products = new HashSet<>();
        products.add(null);
        products.add(" ");

        assertThat(policy.decide(spell(products), OwnedProducts.anonymous())).isEqualTo(AccessDecision.UNASSIGNED);
    }

    @Test
    void unassignedIsDecidedBeforeOwnershipFailClosed() {
        OwnedProducts everything = OwnedProducts.of(Set.of("sourcebook-aysle", "sourcebook-tharkold", "groups"));

        assertThat(policy.decide(spell(Set.of()), everything)).isEqualTo(AccessDecision.UNASSIGNED);
    }

    private static Spell spell(Set<String> products) {
        return new Spell(UUID.randomUUID(), "Fireball", null, products, null, null, null, null, null, null, null, null);
    }
}
