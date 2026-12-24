/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.core.notifications.api.NotificationChannel;
import de.paladinsinn.torg.core.notifications.autoconfigure.TorgNotificationsProperties;
import de.paladinsinn.torg.dcis.notifications.ArbitrationNotificationListener;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The DCIS starts with the notifications on and a mail channel (ADR-055): the switch requires a channel, the listener
 * of the arbitrations exists, and the mail health indicator stays out of the readiness group. The relay address is a
 * placeholder; the test sends nothing.
 */
@SpringBootTest(properties = {
        "dcis.notifications.enabled=true",
        "torg.notifications.mail.enabled=true",
        "spring.mail.host=mail.example.org"})
@Import(TestcontainersConfiguration.class)
class DcisNotificationsEnabledIT {
    @Autowired
    private ApplicationContext context;
    @Autowired
    private Environment environment;

    @Test
    void theSwitchRequiresAChannelAndTheListenerExists() {
        assertThat(context.getBean(TorgNotificationsProperties.class).isRequireChannel()).isTrue();
        assertThat(context.getBeansOfType(NotificationChannel.class)).hasSize(1);
        assertThat(context.getBeansOfType(ArbitrationNotificationListener.class)).hasSize(1);
    }

    @Test
    void theMailHealthIndicatorIsNotPartOfTheReadinessGroup() {
        Binder binder = Binder.get(environment);
        assertThat(binder.bind("management.endpoint.health.group.readiness.include", Bindable.listOf(String.class))
                .get()).containsExactly("readinessState", "db");
        assertThat(binder.bind("management.endpoint.health.group.readiness.exclude", Bindable.listOf(String.class))
                .get()).containsExactly("mail");
    }
}
