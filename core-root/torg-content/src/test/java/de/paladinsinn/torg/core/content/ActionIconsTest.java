/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content;

import de.paladinsinn.torg.core.test.jte.ActionIcons;
import de.paladinsinn.torg.core.test.jte.ActionIcons.Exemption;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/** Every action of the shared templates of this module has an icon, and every icon is hidden (ADR-020). */
class ActionIconsTest {
    @Test
    void everyActionHasAnIcon() {
        assertThat(ActionIcons.problems(Path.of("src", "main", "resources", "torg-jte"),
                new Exemption("torg/images/imageField.jte", "data-aspect=", "the choice of an aspect ratio"))).isEmpty();
    }
}
