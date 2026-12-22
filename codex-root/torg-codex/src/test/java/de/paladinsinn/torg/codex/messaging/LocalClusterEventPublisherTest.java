/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.security.LibrarySyncProperties;
import de.paladinsinn.security.LibrarySyncRegistry;
import de.paladinsinn.torg.codex.api.configuration.LibrarySyncConfiguration;
import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;
import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Without the profile "messaging" cluster events stay in-process (ADR-003).
 */
class LocalClusterEventPublisherTest {

    private record Ping() implements ClusterEvent {
    }

    @Test
    void eventsArePublishedAsSpringEvents() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        Ping ping = new Ping();

        new LocalClusterEventPublisher(publisher).publish(ping);

        verify(publisher).publishEvent(ping);
        assertThatThrownBy(() -> new LocalClusterEventPublisher(publisher).publish(null)).hasMessage("event");
        assertThatThrownBy(() -> new LocalClusterEventPublisher(null)).hasMessage("publisher is marked non-null but is null");
    }

    @Test
    void theConfigurationWiresTheRegistryAndTheLocalPublisherWithoutMessaging() {
        new ApplicationContextRunner()
                .withUserConfiguration(LibrarySyncConfiguration.class)
                .withPropertyValues("drivethru.library.sync.heartbeat-interval=5s",
                        "drivethru.library.sync.replica-id=pod-a")
                .run(context -> {
                    assertThat(context).hasNotFailed()
                            .hasSingleBean(LibrarySyncRegistry.class)
                            .getBean(ClusterEventPort.class).isInstanceOf(LocalClusterEventPublisher.class);
                    LibrarySyncProperties properties = context.getBean(LibrarySyncProperties.class);
                    assertThat(properties.staleTimeout()).isEqualTo(Duration.ofSeconds(15));
                    assertThat(properties.replicaId()).isEqualTo("pod-a");
                });
        new ApplicationContextRunner()
                .withUserConfiguration(LibrarySyncConfiguration.class)
                .withPropertyValues("spring.profiles.active=messaging")
                .run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(ClusterEventPort.class));
        new ApplicationContextRunner()
                .withUserConfiguration(LibrarySyncConfiguration.class)
                .withPropertyValues("drivethru.library.sync.heartbeat-interval=10s",
                        "drivethru.library.sync.stale-timeout=10s")
                .run(context -> assertThat(context).hasFailed());
    }
}
