/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.ui;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PersonaTest {
    @Test
    void anonymousHasNoGroups() {
        Persona anonymous = Persona.anonymous();

        assertThat(anonymous.isAnonymous()).isTrue();
        assertThat(anonymous.subject()).isNull();
        assertThat(anonymous.groups()).isEmpty();
    }

    @Test
    void personaWithSubjectIsNotAnonymous() {
        var persona = new Persona("s-1", "ui-handler-a", "SYN-UI Handler A", List.of("/handler"));

        assertThat(persona.isAnonymous()).isFalse();
    }

    @Test
    void groupsAreACopyThatCannotChange() {
        var groups = new ArrayList<>(List.of("/handler"));
        var persona = new Persona("s-1", "ui-handler-a", "SYN-UI Handler A", groups);

        groups.add("/admin");

        assertThat(persona.groups()).containsExactly("/handler");
        assertThatThrownBy(() -> persona.groups().add("/admin")).isInstanceOf(UnsupportedOperationException.class);
    }
}
