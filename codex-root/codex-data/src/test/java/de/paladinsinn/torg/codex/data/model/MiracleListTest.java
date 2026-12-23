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

/** Verifies the raw and the censored text accessors of {@link MiracleList}. */
class MiracleListTest {

    private static Censor censor() {
        final Censor censor = mock(Censor.class);
        when(censor.apply(anyString())).thenAnswer(call -> "shown:" + call.getArgument(0));
        return censor;
    }

    @Test
    void rawAccessorsReturnTheStoredValuesWithoutCensor() {
        final MiracleList entity = new MiracleList();
        entity.setText("raw-text");
        entity.setNotes("raw-notes");

        assertThat(entity.getRawText()).isEqualTo("raw-text");
        assertThat(entity.getRawNotes()).isEqualTo("raw-notes");
    }

    @Test
    void censoredAccessorsRequireACensor() {
        final MiracleList entity = new MiracleList();
        entity.setText("raw-text");
        entity.setNotes("raw-notes");

        assertThatThrownBy(entity::getText).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(entity::getNotes).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void censoredAccessorsRenderThroughTheCensor() {
        final MiracleList entity = new MiracleList();
        entity.setText("raw-text");
        entity.setNotes("raw-notes");
        final MiracleList returned = entity.withCensor(censor());

        assertThat(returned).isSameAs(entity);
        assertThat(entity.getText()).isEqualTo("shown:raw-text");
        assertThat(entity.getNotes()).isEqualTo("shown:raw-notes");
    }
}
