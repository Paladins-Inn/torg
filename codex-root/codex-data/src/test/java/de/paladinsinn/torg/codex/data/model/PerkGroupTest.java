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

/** Verifies the raw and the censored text accessors of {@link PerkGroup}. */
class PerkGroupTest {

    private static Censor censor() {
        final Censor censor = mock(Censor.class);
        when(censor.apply(anyString())).thenAnswer(call -> "shown:" + call.getArgument(0));
        return censor;
    }

    @Test
    void rawAccessorsReturnTheStoredValuesWithoutCensor() {
        final PerkGroup entity = new PerkGroup();
        entity.setText("raw-text");
        entity.setInfos("raw-infos");

        assertThat(entity.getRawText()).isEqualTo("raw-text");
        assertThat(entity.getRawInfos()).isEqualTo("raw-infos");
    }

    @Test
    void censoredAccessorsRequireACensor() {
        final PerkGroup entity = new PerkGroup();
        entity.setText("raw-text");
        entity.setInfos("raw-infos");

        assertThatThrownBy(entity::getText).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(entity::getInfos).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void censoredAccessorsRenderThroughTheCensor() {
        final PerkGroup entity = new PerkGroup();
        entity.setText("raw-text");
        entity.setInfos("raw-infos");
        final PerkGroup returned = entity.withCensor(censor());

        assertThat(returned).isSameAs(entity);
        assertThat(entity.getText()).isEqualTo("shown:raw-text");
        assertThat(entity.getInfos()).isEqualTo("shown:raw-infos");
    }
}
