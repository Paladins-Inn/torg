/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import de.paladinsinn.torg.codex.domain.markup.Censor;
import org.junit.jupiter.api.Test;

import java.util.AbstractMap;
import java.util.AbstractMap.SimpleEntry;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Verifies the raw and the censored text accessors of {@link Threat}. */
class ThreatTest {

    private static Censor censor() {
        final Censor censor = mock(Censor.class);
        when(censor.apply(anyString())).thenAnswer(call -> "shown:" + call.getArgument(0));
        return censor;
    }

    @Test
    void rawAccessorsReturnTheStoredValuesWithoutCensor() {
        final Threat entity = new Threat();
        entity.setQuote("raw-quote");
        entity.setText("raw-text");

        assertThat(entity.getRawQuote()).isEqualTo("raw-quote");
        assertThat(entity.getRawText()).isEqualTo("raw-text");
    }

    @Test
    void censoredAccessorsRequireACensor() {
        final Threat entity = new Threat();
        entity.setQuote("raw-quote");
        entity.setText("raw-text");

        assertThatThrownBy(entity::getQuote).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(entity::getText).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void censoredAccessorsRenderThroughTheCensor() {
        final Threat entity = new Threat();
        entity.setQuote("raw-quote");
        entity.setText("raw-text");
        final Threat returned = entity.withCensor(censor());

        assertThat(returned).isSameAs(entity);
        assertThat(entity.getQuote()).isEqualTo("shown:raw-quote");
        assertThat(entity.getText()).isEqualTo("shown:raw-text");
    }

    @Test
    void specialAbilitiesAreRenderedInInsertionOrder() {
        final Threat entity = new Threat();
        entity.getRawSpecialAbilities().put("first", "raw-one");
        entity.getRawSpecialAbilities().put("second", "raw-two");
        entity.withCensor(censor());

        assertThat(entity.getSpecialAbilities())
                .containsExactly(Map.entry("first", "shown:raw-one"), Map.entry("second", "shown:raw-two"));
        assertThat(entity.getRawSpecialAbilities()).containsEntry("first", "raw-one");
    }

    @Test
    void specialAbilitiesNeedACensor() {
        final Threat entity = new Threat();
        entity.getRawSpecialAbilities().put("first", "raw-one");

        assertThatThrownBy(entity::getSpecialAbilities).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void duplicateAbilityKeysFromACustomMapKeepTheLastValue() {
        final Threat entity = new Threat();
        entity.setSpecialAbilities(new AbstractMap<>() {
            @Override
            public Set<Entry<String, String>> entrySet() {
                return new LinkedHashSet<>(List.of(
                        new SimpleEntry<>("same", "raw-old"), new SimpleEntry<>("same", "raw-new")));
            }
        });
        entity.withCensor(censor());

        assertThat(entity.getSpecialAbilities()).containsExactly(Map.entry("same", "shown:raw-new"));
    }
}
