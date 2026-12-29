/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen;

import de.paladinsinn.torg.core.test.jte.ActionIcons;
import de.paladinsinn.torg.core.test.jte.ActionIcons.Exemption;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/** Every action of the pages of Core Earth News has an icon, and every icon is hidden (ADR-020). */
class ActionIconsTest {
    @Test
    void everyActionHasAnIcon() {
        assertThat(ActionIcons.problems(Path.of("src", "main", "jte"),
                new Exemption("cen/pages/editorArticle.jte", "tabindex=\"-1\" aria-hidden=\"true\"></button>",
                        "the invisible first button of the form, which only takes the Enter key"))).isEmpty();
    }
}
