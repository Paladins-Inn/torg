/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.Spell;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EntryAccessTest {

    private static final UUID ID = UUID.fromString("6f1c2d3e-0000-4000-8000-000000000001");

    @Test
    void grantedCarriesTheEntry() {
        Spell spell = spell(Set.of("core-rulebook"));

        EntryAccess<Spell> access = EntryAccess.granted(spell);

        assertThat(access).isInstanceOf(EntryAccess.Granted.class);
        assertThat(((EntryAccess.Granted<Spell>) access).entry()).isSameAs(spell);
    }

    @Test
    void teaserCarriesOnlyIdNameTypeAndSortedProducts() {
        EntryAccess<Spell> access = EntryAccess.teaserOf(spell(Set.of("sourcebook-tharkold", "sourcebook-aysle")));

        assertThat(access).isInstanceOf(EntryAccess.Teaser.class);
        EntryAccess.Teaser<Spell> teaser = (EntryAccess.Teaser<Spell>) access;
        assertThat(teaser.id()).isEqualTo(ID);
        assertThat(teaser.name()).isEqualTo("Fireball");
        assertThat(teaser.type()).isEqualTo(EntityType.SPELL);
        assertThat(teaser.requiredProducts()).containsExactly("sourcebook-aysle", "sourcebook-tharkold");
    }

    @Test
    void teaserCannotRetainTheEntryOrProtectedFields() {
        assertThat(Arrays.stream(EntryAccess.Teaser.class.getRecordComponents()).map(RecordComponent::getName))
                .containsExactly("id", "name", "type", "requiredProducts");
    }

    @Test
    void teaserProductsAreImmutable() {
        EntryAccess.Teaser<Spell> teaser = (EntryAccess.Teaser<Spell>) EntryAccess.teaserOf(spell(Set.of("sourcebook-aysle")));

        assertThatThrownBy(() -> teaser.requiredProducts().add("x")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void teaserRequiresAssignedProducts() {
        assertThatThrownBy(() -> EntryAccess.teaserOf(spell(Set.of()))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void absentCarriesNothing() {
        EntryAccess<Spell> access = EntryAccess.absent();

        assertThat(access).isInstanceOf(EntryAccess.Absent.class);
        assertThat(EntryAccess.Absent.class.getRecordComponents()).isEmpty();
        assertThat(access).isEqualTo(EntryAccess.<Spell>absent());
    }

    private static Spell spell(Set<String> products) {
        return new Spell(ID, "Fireball", null, products, "magic", null, null, null, null, null, "secret text", null);
    }
}
