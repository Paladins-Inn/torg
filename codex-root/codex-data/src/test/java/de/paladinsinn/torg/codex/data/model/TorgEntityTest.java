/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.model;

import de.paladinsinn.torg.codex.domain.markup.Censor;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Verifies the censor handling of {@link TorgEntity}. */
class TorgEntityTest {

    /** Minimal concrete entity that exposes the protected {@code render} method. */
    private static final class Sample extends TorgEntity {
        String show(String raw) {
            return render(raw);
        }
    }

    @Test
    void renderFailsWithoutCensorAndNamesTheClass() {
        final Sample sample = new Sample();

        assertThatThrownBy(() -> sample.show("raw"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Sample")
                .hasMessageContaining("withCensor");
    }

    @Test
    void withCensorStoresTheCensorAndReturnsTheEntity() {
        final Sample sample = new Sample();
        final Censor censor = mock(Censor.class);
        when(censor.apply("raw")).thenReturn("shown");

        final Sample returned = sample.withCensor(censor);

        assertThat(returned).isSameAs(sample);
        assertThat(sample.getCensor()).isSameAs(censor);
        assertThat(sample.show("raw")).isEqualTo("shown");
    }
}
