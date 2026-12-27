/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.torg.core.events.registry.CloudEventTypeRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ClusterEventMessagingConfigurationTest {

    private final ClusterEventMessagingConfiguration configuration = new ClusterEventMessagingConfiguration();

    @Test
    void createsTheMessagingBeans() {
        JsonMapper mapper = JsonMapper.builder().build();

        assertThat(configuration.clusterEvents(mapper, mock(ApplicationEventPublisher.class)))
                .isInstanceOf(ClusterEventConsumer.class);
        assertThat(configuration.legacyClusterEventHeaderInterceptor(new CloudEventTypeRegistry(List.of())))
                .isInstanceOf(LegacyClusterEventHeaderInterceptor.class);
    }
}
