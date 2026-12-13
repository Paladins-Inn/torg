/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */


package de.paladinsinn.drivethru;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Binding of {@code drivethru.library.load} and the shared page executor (ADR-023).
 */
class DriveThruLibraryLoadConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(DriveThruLibraryLoadConfig.class);

    @Test
    void defaultsToFiveParallelRequestsTwentyOverallAndNoPublisherFilter() {
        runner.run(context -> {
            DriveThruLibraryLoadConfig.DriveThruLibraryLoadProperties properties =
                    context.getBean(DriveThruLibraryLoadConfig.DriveThruLibraryLoadProperties.class);
            assertThat(properties.getParallelRequests()).isEqualTo(5);
            assertThat(properties.getMaxConcurrentRequests()).isEqualTo(20);
            assertThat(properties.getPublisherIds()).isEmpty();
            ThreadPoolTaskExecutor executor =
                    context.getBean(DriveThruLibraryLoadConfig.PAGE_EXECUTOR, ThreadPoolTaskExecutor.class);
            assertThat(executor.getMaxPoolSize()).isEqualTo(20);
            assertThat(executor.getThreadNamePrefix()).isEqualTo("drivethru-page-");
        });
    }

    @Test
    void bindsAPublisherListAndKeepsAtLeastOneExecutorThread() {
        runner.withPropertyValues(
                        "drivethru.library.load.parallel-requests=8",
                        "drivethru.library.load.max-concurrent-requests=0",
                        "drivethru.library.load.publisher-ids=3444,12407")
                .run(context -> {
                    DriveThruLibraryLoadConfig.DriveThruLibraryLoadProperties properties =
                            context.getBean(DriveThruLibraryLoadConfig.DriveThruLibraryLoadProperties.class);
                    assertThat(properties.getParallelRequests()).isEqualTo(8);
                    assertThat(properties.getPublisherIds()).containsExactly(3444, 12407);
                    assertThat(context.getBean(DriveThruLibraryLoadConfig.PAGE_EXECUTOR, ThreadPoolTaskExecutor.class)
                            .getMaxPoolSize()).isEqualTo(1);
                });
    }

    @Test
    void bindsAnEmptyPublisherListAsDisabledFilter() {
        runner.withPropertyValues("drivethru.library.load.publisher-ids=")
                .run(context -> assertThat(context
                        .getBean(DriveThruLibraryLoadConfig.DriveThruLibraryLoadProperties.class)
                        .getPublisherIds()).isEmpty());
    }

    @Test
    void bindsUnderTheDocumentedPrefix() {
        assertThat(DriveThruLibraryLoadConfig.DriveThruLibraryLoadProperties.class
                .getAnnotation(ConfigurationProperties.class).prefix()).isEqualTo("drivethru.library.load");
    }
}
