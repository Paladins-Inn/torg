/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The author of a system information is the display name of the profile, else the user name (ADR-059). */
class SystemInformationAuthorNameTest {
    @Test
    void theProfileNameIsTheDisplayName() {
        assertThat(SystemInformationPagesController.displayName("Anna Admin", "anna")).isEqualTo("Anna Admin");
    }

    @Test
    void withoutAProfileNameTheUserNameIsUsed() {
        assertThat(SystemInformationPagesController.displayName(null, "anna")).isEqualTo("anna");
        assertThat(SystemInformationPagesController.displayName("  ", "anna")).isEqualTo("anna");
    }
}
