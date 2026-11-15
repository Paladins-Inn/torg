/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OwnedProductsTest {

    @Test
    void freeTierIsTheCoreRulebook() {
        assertThat(OwnedProducts.FREE_TIER).isEqualTo("core-rulebook");
    }

    @Test
    void anonymousOwnsOnlyTheFreeTier() {
        assertThat(OwnedProducts.anonymous().codexIds()).containsExactly(OwnedProducts.FREE_TIER);
    }

    @Test
    void nullInputYieldsTheFreeTier() {
        assertThat(OwnedProducts.of(null)).isEqualTo(OwnedProducts.anonymous());
    }

    @Test
    void emptyInputYieldsTheFreeTier() {
        assertThat(OwnedProducts.of(Set.of())).isEqualTo(OwnedProducts.anonymous());
    }

    @Test
    void ownedProductsAreUnitedWithTheFreeTier() {
        assertThat(OwnedProducts.of(Set.of("sourcebook-aysle")).codexIds())
                .containsExactlyInAnyOrder("sourcebook-aysle", OwnedProducts.FREE_TIER);
    }

    @Test
    void nullAndBlankIdsAreIgnored() {
        Set<String> input = new HashSet<>();
        input.add(null);
        input.add(" ");
        input.add("sourcebook-aysle");

        assertThat(OwnedProducts.of(input).codexIds())
                .containsExactlyInAnyOrder("sourcebook-aysle", OwnedProducts.FREE_TIER);
    }

    @Test
    void unknownIdsAreKeptButHaveNoEffect() {
        OwnedProducts owned = OwnedProducts.of(Set.of("DRIVETHRU_USER"));

        assertThat(owned.codexIds()).contains("DRIVETHRU_USER");
        assertThat(owned.ownsAnyOf(Set.of("sourcebook-aysle"))).isFalse();
    }

    @Test
    void ownsAnyOfMatchesASingleProduct() {
        assertThat(OwnedProducts.of(Set.of("sourcebook-aysle")).ownsAnyOf(Set.of("sourcebook-aysle"))).isTrue();
    }

    @Test
    void ownsAnyOfMatchesTheFreeTierForEveryone() {
        assertThat(OwnedProducts.anonymous().ownsAnyOf(Set.of(OwnedProducts.FREE_TIER))).isTrue();
    }

    @Test
    void ownsAnyOfMatchesOneOfMultipleProducts() {
        assertThat(OwnedProducts.of(Set.of("sourcebook-aysle"))
                .ownsAnyOf(Set.of("sourcebook-tharkold", "sourcebook-aysle"))).isTrue();
    }

    @Test
    void ownsAnyOfRejectsNonMatchingProducts() {
        assertThat(OwnedProducts.of(Set.of("sourcebook-aysle")).ownsAnyOf(Set.of("sourcebook-tharkold"))).isFalse();
    }

    @Test
    void ownsAnyOfRejectsNullAndEmptyProductSets() {
        OwnedProducts owned = OwnedProducts.anonymous();

        assertThat(owned.ownsAnyOf(null)).isFalse();
        assertThat(owned.ownsAnyOf(Set.of())).isFalse();
    }

    @Test
    void codexIdsAreImmutable() {
        Set<String> source = new HashSet<>(Set.of("sourcebook-aysle"));
        OwnedProducts owned = OwnedProducts.of(source);
        source.add("sourcebook-tharkold");

        assertThat(owned.codexIds()).doesNotContain("sourcebook-tharkold");
        assertThatThrownBy(() -> owned.codexIds().add("x")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void valueSemantics() {
        assertThat(OwnedProducts.of(Set.of("a", "b"))).isEqualTo(OwnedProducts.of(Set.of("b", "a")))
                .hasSameHashCodeAs(OwnedProducts.of(Set.of("b", "a")));
    }
}
