/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Verifies the value types of the {@link EditorialPreview} driving port (ADR-026). */
class EditorialPreviewTest {

    @Test
    void visibilitiesAreOrderedFromReadableToHidden() {
        assertThat(EditorialPreview.Visibility.values()).containsExactly(EditorialPreview.Visibility.READABLE,
                EditorialPreview.Visibility.TEASER, EditorialPreview.Visibility.HIDDEN);
    }

    @Test
    void renderingsAreImmutableSnapshots() {
        var simulated = new ArrayList<>(List.of("core-rulebook"));
        var ownerships = new ArrayList<>(List.of(new EditorialPreview.Ownership("core-rulebook", "Core", true)));
        var sections = new ArrayList<>(List.of(new EditorialPreview.Section("Description", "<p>x</p>", "x")));

        var rendering = new EditorialPreview.Rendering(EditorialPreview.Visibility.TEASER, simulated, ownerships,
                sections);
        simulated.clear();
        ownerships.clear();
        sections.clear();

        assertThat(rendering.visibility()).isEqualTo(EditorialPreview.Visibility.TEASER);
        assertThat(rendering.simulatedProducts()).containsExactly("core-rulebook");
        assertThat(rendering.ownerships()).singleElement().satisfies(o -> {
            assertThat(o.codexId()).isEqualTo("core-rulebook");
            assertThat(o.name()).isEqualTo("Core");
            assertThat(o.owned()).isTrue();
        });
        assertThat(rendering.sections()).singleElement().satisfies(s -> {
            assertThat(s.label()).isEqualTo("Description");
            assertThat(s.html()).isEqualTo("<p>x</p>");
            assertThat(s.text()).isEqualTo("x");
        });
        assertThatThrownBy(() -> rendering.sections().clear()).isInstanceOf(UnsupportedOperationException.class);
    }
}
