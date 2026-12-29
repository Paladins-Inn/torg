/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.core.test.jte.ActionIcons;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/** Every action of the templates of the DCIS has an icon, and every icon is hidden (ADR-020). */
class ActionIconsTest {
    @Test
    void everyActionHasAnIcon() {
        assertThat(ActionIcons.problems(Path.of("src", "main", "jte"),
                new ActionIcons.Exemption("dcis/pages/missionForm.jte", "data-period-quick",
                        "The quick choices of the period are values like \"two weeks\", not actions; a script fills "
                                + "the dates (ADR-020)"))).isEmpty();
    }
}
