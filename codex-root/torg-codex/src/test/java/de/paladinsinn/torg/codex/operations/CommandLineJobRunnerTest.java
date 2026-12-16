/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.operations;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * The job switch and the argument check of {@link CommandLineJobRunner}: only {@code --torg.codex.job} selects
 * the job runner, and a missing or repeated job name fails before any application context starts.
 */
class CommandLineJobRunnerTest {

    private final Logger logger = (Logger) LoggerFactory.getLogger(CommandLineJobRunner.class);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @BeforeEach
    void setUp() {
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(appender);
        appender.stop();
    }

    @Test
    void onlyTheJobOptionSelectsTheJobRunner() {
        assertThat(CommandLineJobRunner.requested(new String[]{"--torg.codex.job"})).isTrue();
        assertThat(CommandLineJobRunner.requested(
                new String[]{"--server.port=8080", "--torg.codex.job=editorial-account-purge"})).isTrue();
        assertThat(CommandLineJobRunner.requested(new String[]{"--torg.codex.jobs=x", "--torg.codex.job.account=1"}))
                .isFalse();
        assertThat(CommandLineJobRunner.requested(new String[0])).isFalse();
    }

    @Test
    void missingJobNameFailsWithoutStartingTheApplication() {
        SpringApplication application = mock(SpringApplication.class);

        assertThat(CommandLineJobRunner.run(application, "--spring.profiles.active=prod")).isEqualTo(1);

        verifyNoInteractions(application);
        assertFailureLogged();
    }

    @Test
    void repeatedJobNameFailsWithoutStartingTheApplication() {
        SpringApplication application = mock(SpringApplication.class);

        assertThat(CommandLineJobRunner.run(application,
                "--torg.codex.job=editorial-account-hold", "--torg.codex.job=editorial-account-purge"))
                .isEqualTo(1);

        verifyNoInteractions(application);
        assertFailureLogged();
    }

    private void assertFailureLogged() {
        assertThat(appender.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.ERROR);
            assertThat(event.getFormattedMessage()).isEqualTo("Operational job failed");
            assertThat(event.getKeyValuePairs()).extracting(kv -> kv.key, kv -> kv.value)
                    .contains(tuple("job", "unknown"), tuple("count", 0), tuple("outcome", "failure"));
        });
    }
}
