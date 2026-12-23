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

/** Verifies the raw and the censored text accessors of {@link Perk}. */
class PerkTest {

    private static Censor censor() {
        final Censor censor = mock(Censor.class);
        when(censor.apply(anyString())).thenAnswer(call -> "shown:" + call.getArgument(0));
        return censor;
    }

    @Test
    void rawAccessorsReturnTheStoredValuesWithoutCensor() {
        final Perk entity = new Perk();
        entity.setPrerequisites("raw-prerequisites");
        entity.setText("raw-text");

        assertThat(entity.getRawPrerequisites()).isEqualTo("raw-prerequisites");
        assertThat(entity.getRawText()).isEqualTo("raw-text");
    }

    @Test
    void censoredAccessorsRequireACensor() {
        final Perk entity = new Perk();
        entity.setPrerequisites("raw-prerequisites");
        entity.setText("raw-text");

        assertThatThrownBy(entity::getPrerequisites).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(entity::getText).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void censoredAccessorsRenderThroughTheCensor() {
        final Perk entity = new Perk();
        entity.setPrerequisites("raw-prerequisites");
        entity.setText("raw-text");
        final Perk returned = entity.withCensor(censor());

        assertThat(returned).isSameAs(entity);
        assertThat(entity.getPrerequisites()).isEqualTo("shown:raw-prerequisites");
        assertThat(entity.getText()).isEqualTo("shown:raw-text");
    }
}
