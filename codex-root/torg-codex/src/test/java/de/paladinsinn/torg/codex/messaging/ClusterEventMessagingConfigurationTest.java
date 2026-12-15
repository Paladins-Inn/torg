/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.security.LibrarySyncProperties;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.context.ApplicationEventPublisher;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ClusterEventMessagingConfigurationTest {

    private final ClusterEventMessagingConfiguration configuration = new ClusterEventMessagingConfiguration();

    @Test
    void createsTheMessagingBeans() {
        JsonMapper mapper = JsonMapper.builder().build();

        assertThat(configuration.streamClusterEventPublisher(mock(StreamBridge.class), mapper,
                new ClusterEventMessagingProperties(null)))
                .isInstanceOf(StreamClusterEventPublisher.class);
        assertThat(configuration.clusterEvents(mapper, mock(ApplicationEventPublisher.class)))
                .isInstanceOf(ClusterEventConsumer.class);
        assertThat(configuration.clusterEventStreamOffsetCustomizer(LibrarySyncProperties.defaults(),
                new ClusterEventMessagingProperties(null)))
                .isInstanceOf(ClusterEventStreamOffsetCustomizer.class);
    }
}
