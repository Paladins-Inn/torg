/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.validation;

import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatNoException;

class ValidationProviderAvailabilityTest {

    @Test
    void hibernateValidatorIsAvailableOnTheDomainTestClasspath() {
        assertThatNoException()
                .isThrownBy(() -> {
                    try (var factory = Validation.buildDefaultValidatorFactory()) {
                        factory.getValidator();
                    }
                });
    }
}
