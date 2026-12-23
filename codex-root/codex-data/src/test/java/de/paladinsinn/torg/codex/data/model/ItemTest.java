/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import de.paladinsinn.torg.codex.domain.markup.Censor;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Verifies the raw and the censored text accessors of {@link Item}. */
class ItemTest {

    private static Censor censor() {
        final Censor censor = mock(Censor.class);
        when(censor.apply(anyString())).thenAnswer(call -> "shown:" + call.getArgument(0));
        return censor;
    }

    @Test
    void rawAccessorsReturnTheStoredValuesWithoutCensor() {
        final Item entity = new Item();
        entity.setAdditionalFeatures("raw-additionalFeatures");
        entity.setText("raw-text");

        assertThat(entity.getRawAdditionalFeatures()).isEqualTo("raw-additionalFeatures");
        assertThat(entity.getRawText()).isEqualTo("raw-text");
    }

    @Test
    void censoredAccessorsRequireACensor() {
        final Item entity = new Item();
        entity.setAdditionalFeatures("raw-additionalFeatures");
        entity.setText("raw-text");

        assertThatThrownBy(entity::getAdditionalFeatures).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(entity::getText).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void censoredAccessorsRenderThroughTheCensor() {
        final Item entity = new Item();
        entity.setAdditionalFeatures("raw-additionalFeatures");
        entity.setText("raw-text");
        final Item returned = entity.withCensor(censor());

        assertThat(returned).isSameAs(entity);
        assertThat(entity.getAdditionalFeatures()).isEqualTo("shown:raw-additionalFeatures");
        assertThat(entity.getText()).isEqualTo("shown:raw-text");
    }
}
