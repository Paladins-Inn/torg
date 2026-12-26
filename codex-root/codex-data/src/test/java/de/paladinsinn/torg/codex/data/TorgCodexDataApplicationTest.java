/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mockStatic;

/**
 * Covers the bootstrap class of {@code codex-data} that carries only a {@code main} method: {@code main} hands over
 * to {@link SpringApplication} without starting a real application.
 */
class TorgCodexDataApplicationTest {

    @Test
    void mainStartsTheSpringApplicationWithItsArguments() {
        String[] arguments = {"--synthetic"};
        try (MockedStatic<SpringApplication> spring = mockStatic(SpringApplication.class)) {
            TorgCodexDataApplication.main(arguments);

            spring.verify(() -> SpringApplication.run(TorgCodexDataApplication.class, arguments));
        }
        assertThat(new TorgCodexDataApplication()).isNotNull();
    }
}
