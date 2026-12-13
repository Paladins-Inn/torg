/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OperativeExceptionsTest {
    @Test
    void accessDeniedNamesCallerAndOperative() {
        UUID id = UUID.randomUUID();

        assertThat(new OperativeAccessDeniedException("klenkes74", id))
                .hasMessageContaining("klenkes74")
                .hasMessageContaining(id.toString());
    }

    @Test
    void invalidOperativeCarriesTheViolations() {
        InvalidOperativeException exception = new InvalidOperativeException(List.of("name must not be null."));

        assertThat(exception.getViolations()).containsExactly("name must not be null.");
        assertThat(exception).hasMessageContaining("name must not be null.");
    }
}
