/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.ui;

import de.paladinsinn.torg.core.test.ui.Persona;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The helpers of the UI data that need no database.
 */
class DcisUiDataTest {
    @Test
    void everyPersonaThatSignsInHasItsProfile() {
        assertThat(DcisUiData.profileOf(DcisPersonas.HANDLER_A)).isEqualTo(DcisUiData.PROFILE_HANDLER_A);
        assertThat(DcisUiData.profileOf(DcisPersonas.HANDLER_B)).isEqualTo(DcisUiData.PROFILE_HANDLER_B);
        assertThat(DcisUiData.profileOf(DcisPersonas.COMMANDER)).isEqualTo(DcisUiData.PROFILE_COMMANDER);
        assertThat(DcisUiData.profileOf(DcisPersonas.ORGA)).isEqualTo(DcisUiData.PROFILE_ORGA);
        assertThat(DcisUiData.profileOf(DcisPersonas.JUDGE)).isEqualTo(DcisUiData.PROFILE_JUDGE);
        assertThat(DcisUiData.profileOf(DcisPersonas.ADMIN)).isEqualTo(DcisUiData.PROFILE_ADMIN);
    }

    @Test
    void theAnonymousPersonaHasNoProfile() {
        assertThatThrownBy(() -> DcisUiData.profileOf(DcisPersonas.ANONYMOUS))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(DcisPersonas.ANONYMOUS.toString());
    }

    @Test
    void aPersonaOutsideTheUiDataHasNoProfile() {
        Persona stranger = new Persona("syn-ui-subject-stranger", "syn-ui-stranger", "SYN-UI-Stranger",
                List.of("/handler"));

        assertThatThrownBy(() -> DcisUiData.profileOf(stranger))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("syn-ui-stranger");
    }

    @Test
    void longNamesHaveTheirLength() {
        assertThat(DcisUiData.longName(1)).hasSize(DcisUiData.LONG_NAME_LENGTH).startsWith("SYN-UI-L01 ");
        assertThat(DcisUiData.longName(DcisUiData.LONG_NAME_OPERATIVES))
                .hasSize(DcisUiData.LONG_NAME_LENGTH).startsWith("SYN-UI-L12 ");
    }
}
