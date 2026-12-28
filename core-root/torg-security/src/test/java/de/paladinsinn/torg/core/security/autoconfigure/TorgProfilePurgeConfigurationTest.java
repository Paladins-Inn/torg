/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.out.ProfilePurgeCleanup;
import de.paladinsinn.torg.core.security.purge.ProfilePurgeJob;
import de.paladinsinn.torg.core.security.purge.ProfilePurgeSchedule;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** The wiring of the scheduled purge of closed user profiles (ADR-064): on by default, only in a web application. */
class TorgProfilePurgeConfigurationTest {
    private static final String SWITCH = "torg.security.profile-purge.enabled=false";
    private final WebApplicationContextRunner web = new WebApplicationContextRunner()
            .withUserConfiguration(Ports.class, TorgProfilePurgeConfiguration.class);

    @Test
    void theScheduleRunsByDefaultUntilTheApplicationStops() {
        AtomicReference<ProfilePurgeSchedule> schedule = new AtomicReference<>();

        web.run(context -> {
            schedule.set(context.getBean(ProfilePurgeSchedule.class));
            assertThat(schedule.get().isRunning()).isTrue();
        });

        assertThat(schedule.get().isRunning()).isFalse();
    }

    @Test
    void theSwitchTurnsOnlyTheScheduleOff() {
        web.withPropertyValues(SWITCH).run(context -> assertThat(context)
                .doesNotHaveBean(ProfilePurgeSchedule.class).hasSingleBean(ProfilePurgeJob.class));
    }

    @Test
    void theCronExpressionComesFromTheConfiguration() {
        web.withPropertyValues("torg.security.profile-purge.cron=no cron").run(context -> assertThat(context)
                .hasFailed().getFailure().rootCause().isInstanceOf(IllegalArgumentException.class));
    }

    @Test
    void aCommandLineJobHasTheJobButNoSchedule() {
        new ApplicationContextRunner().withUserConfiguration(Ports.class, TorgProfilePurgeConfiguration.class)
                .run(context -> assertThat(context).doesNotHaveBean(ProfilePurgeSchedule.class)
                        .hasSingleBean(ProfilePurgeJob.class));
    }

    @Test
    void theJobRunsTheStepsOfTheApplication() {
        web.withPropertyValues(SWITCH).run(context -> {
            context.getBean(ProfilePurgeJob.class).run();

            assertThat(context.getBean(Ports.class).runs).hasSize(1);
        });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(TorgSecurityProperties.class)
    static class Ports {
        private final List<Instant> runs = new ArrayList<>();

        @Bean
        AccountLifecycle accounts() {
            return mock(AccountLifecycle.class);
        }

        @Bean
        ProfilePurgeCleanup cleanup() {
            return new ProfilePurgeCleanup("syn", now -> {
                runs.add(now);
                return 1;
            });
        }
    }
}
