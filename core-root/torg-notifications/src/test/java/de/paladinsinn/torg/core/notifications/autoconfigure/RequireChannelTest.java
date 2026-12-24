/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.autoconfigure;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import static org.assertj.core.api.Assertions.assertThat;

/** The property {@code torg.notifications.require-channel} of ADR-055. */
class RequireChannelTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(TorgNotificationsAutoConfiguration.class));

    @Test
    void startsWithoutChannelByDefault() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(TorgNotificationsProperties.class).isRequireChannel()).isFalse();
        });
    }

    @Test
    void startsWithoutChannelWhenNotRequired() {
        runner.withPropertyValues("torg.notifications.require-channel=false")
                .run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void failsWithoutChannelWhenRequired() {
        runner.withPropertyValues("torg.notifications.require-channel=true").run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).rootCause().isInstanceOf(IllegalStateException.class)
                    .hasMessage(NotificationChannelRequirement.MESSAGE)
                    .hasMessageContaining("torg.notifications.mail.enabled")
                    .hasMessageContaining("torg.notifications.discord.enabled");
        });
    }

    @Test
    void startsWithMailChannelWhenRequired() {
        runner.withPropertyValues("torg.notifications.require-channel=true", "torg.notifications.mail.enabled=true")
                .withBean(JavaMailSender.class, JavaMailSenderImpl::new)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(NotificationChannelRequirement.class).channels()).isEqualTo(1);
                });
    }

    @Test
    void startsWithDiscordChannelWhenRequired() {
        runner.withPropertyValues("torg.notifications.require-channel=true",
                        "torg.notifications.discord.enabled=true", "torg.notifications.discord.token=test-token")
                .run(context -> assertThat(context).hasNotFailed());
    }
}
