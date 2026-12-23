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

/** Verifies the raw and the censored text accessors of {@link Power}. */
class PowerTest {

    private static Censor censor() {
        final Censor censor = mock(Censor.class);
        when(censor.apply(anyString())).thenAnswer(call -> "shown:" + call.getArgument(0));
        return censor;
    }

    @Test
    void rawAccessorsReturnTheStoredValuesWithoutCensor() {
        final Power entity = new Power();
        entity.setText("raw-text");
        entity.setEnhancements("raw-enhancements");
        entity.setLimitations("raw-limitations");

        assertThat(entity.getRawText()).isEqualTo("raw-text");
        assertThat(entity.getRawEnhancements()).isEqualTo("raw-enhancements");
        assertThat(entity.getRawLimitations()).isEqualTo("raw-limitations");
    }

    @Test
    void censoredAccessorsRequireACensor() {
        final Power entity = new Power();
        entity.setText("raw-text");
        entity.setEnhancements("raw-enhancements");
        entity.setLimitations("raw-limitations");

        assertThatThrownBy(entity::getText).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(entity::getEnhancements).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(entity::getLimitations).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void censoredAccessorsRenderThroughTheCensor() {
        final Power entity = new Power();
        entity.setText("raw-text");
        entity.setEnhancements("raw-enhancements");
        entity.setLimitations("raw-limitations");
        final Power returned = entity.withCensor(censor());

        assertThat(returned).isSameAs(entity);
        assertThat(entity.getText()).isEqualTo("shown:raw-text");
        assertThat(entity.getEnhancements()).isEqualTo("shown:raw-enhancements");
        assertThat(entity.getLimitations()).isEqualTo("shown:raw-limitations");
    }
}
