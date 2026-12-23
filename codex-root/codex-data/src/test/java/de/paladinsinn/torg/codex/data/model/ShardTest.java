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

/** Verifies the raw and the censored text accessors of {@link Shard}. */
class ShardTest {

    private static Censor censor() {
        final Censor censor = mock(Censor.class);
        when(censor.apply(anyString())).thenAnswer(call -> "shown:" + call.getArgument(0));
        return censor;
    }

    @Test
    void rawAccessorsReturnTheStoredValuesWithoutCensor() {
        final Shard entity = new Shard();
        entity.setPurpose("raw-purpose");
        entity.setText("raw-text");
        entity.setPowers("raw-powers");
        entity.setRestrictions("raw-restrictions");

        assertThat(entity.getRawPurpose()).isEqualTo("raw-purpose");
        assertThat(entity.getRawText()).isEqualTo("raw-text");
        assertThat(entity.getRawPowers()).isEqualTo("raw-powers");
        assertThat(entity.getRawRestrictions()).isEqualTo("raw-restrictions");
    }

    @Test
    void censoredAccessorsRequireACensor() {
        final Shard entity = new Shard();
        entity.setPurpose("raw-purpose");
        entity.setText("raw-text");
        entity.setPowers("raw-powers");
        entity.setRestrictions("raw-restrictions");

        assertThatThrownBy(entity::getPurpose).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(entity::getText).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(entity::getPowers).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(entity::getRestrictions).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void censoredAccessorsRenderThroughTheCensor() {
        final Shard entity = new Shard();
        entity.setPurpose("raw-purpose");
        entity.setText("raw-text");
        entity.setPowers("raw-powers");
        entity.setRestrictions("raw-restrictions");
        final Shard returned = entity.withCensor(censor());

        assertThat(returned).isSameAs(entity);
        assertThat(entity.getPurpose()).isEqualTo("shown:raw-purpose");
        assertThat(entity.getText()).isEqualTo("shown:raw-text");
        assertThat(entity.getPowers()).isEqualTo("shown:raw-powers");
        assertThat(entity.getRestrictions()).isEqualTo("shown:raw-restrictions");
    }
}
