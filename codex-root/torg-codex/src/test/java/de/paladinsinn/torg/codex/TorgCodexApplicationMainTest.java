/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex;

import de.paladinsinn.torg.codex.operations.CommandLineJobRunner;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.boot.SpringApplication;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;

/**
 * {@link TorgCodexApplication} starts the web application, or runs the operational job selected by
 * {@code --torg.codex.job} and hands its exit code to the exit handler without starting the web application.
 */
class TorgCodexApplicationMainTest {

    @Test
    void mainWithoutJobOptionStartsTheWebApplication() {
        String[] args = {"--spring.profiles.active=dev"};
        try (MockedStatic<SpringApplication> spring = mockStatic(SpringApplication.class)) {
            TorgCodexApplication.main(args);

            spring.verify(() -> SpringApplication.run(TorgCodexApplication.class, args));
        }
    }

    @Test
    void invalidJobSelectionExitsWithFailureWithoutStartingTheWebApplication() {
        String[] args = {"--torg.codex.job=editorial-account-hold", "--torg.codex.job=editorial-account-purge"};
        List<Integer> exitCodes = new ArrayList<>();
        try (MockedStatic<SpringApplication> spring = mockStatic(SpringApplication.class)) {
            TorgCodexApplication.launch(args, exitCodes::add);

            spring.verifyNoInteractions();
        }

        assertThat(exitCodes).containsExactly(1);
    }

    @Test
    void successfulJobExitsWithItsCode() {
        String[] args = {"--torg.codex.job=editorial-account-purge"};
        List<Integer> exitCodes = new ArrayList<>();
        try (MockedStatic<CommandLineJobRunner> runner =
                     mockStatic(CommandLineJobRunner.class, Mockito.CALLS_REAL_METHODS);
             MockedStatic<SpringApplication> spring = mockStatic(SpringApplication.class)) {
            runner.when(() -> CommandLineJobRunner.run(any(SpringApplication.class), any(String[].class)))
                    .thenReturn(0);

            TorgCodexApplication.launch(args, exitCodes::add);

            runner.verify(() -> CommandLineJobRunner.run(any(SpringApplication.class), any(String[].class)));
            spring.verifyNoInteractions();
        }

        assertThat(exitCodes).containsExactly(0);
    }
}
