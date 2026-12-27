/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.autoconfigure;

import de.paladinsinn.torg.core.notifications.api.UserContactResolver;
import de.paladinsinn.torg.core.notifications.service.UserNotificationListener;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** The central listener of the notifications to users exists only with a resolver of the application (ADR-055). */
class UserNotificationListenerWiringTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(TorgNotificationsAutoConfiguration.class));

    @Test
    void withoutAResolverThereIsNoListener() {
        runner.run(context -> assertThat(context).doesNotHaveBean(UserNotificationListener.class));
    }

    @Test
    void aResolverOfTheApplicationGetsTheListener() {
        runner.withBean(UserContactResolver.class, () -> profile -> Optional.empty())
                .run(context -> assertThat(context).hasSingleBean(UserNotificationListener.class));
    }
}
