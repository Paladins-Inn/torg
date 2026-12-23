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

/** Verifies the raw and the censored text accessors of {@link Race}. */
class RaceTest {

    private static Censor censor() {
        final Censor censor = mock(Censor.class);
        when(censor.apply(anyString())).thenAnswer(call -> "shown:" + call.getArgument(0));
        return censor;
    }

    @Test
    void rawAccessorsReturnTheStoredValuesWithoutCensor() {
        final Race entity = new Race();
        entity.setAbilities("raw-abilities");
        entity.setText("raw-text");
        entity.setPerkText("raw-perkText");

        assertThat(entity.getRawAbilities()).isEqualTo("raw-abilities");
        assertThat(entity.getRawText()).isEqualTo("raw-text");
        assertThat(entity.getRawPerkText()).isEqualTo("raw-perkText");
    }

    @Test
    void censoredAccessorsRequireACensor() {
        final Race entity = new Race();
        entity.setAbilities("raw-abilities");
        entity.setText("raw-text");
        entity.setPerkText("raw-perkText");

        assertThatThrownBy(entity::getAbilities).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(entity::getText).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(entity::getPerkText).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void censoredAccessorsRenderThroughTheCensor() {
        final Race entity = new Race();
        entity.setAbilities("raw-abilities");
        entity.setText("raw-text");
        entity.setPerkText("raw-perkText");
        final Race returned = entity.withCensor(censor());

        assertThat(returned).isSameAs(entity);
        assertThat(entity.getAbilities()).isEqualTo("shown:raw-abilities");
        assertThat(entity.getText()).isEqualTo("shown:raw-text");
        assertThat(entity.getPerkText()).isEqualTo("shown:raw-perkText");
    }
}
