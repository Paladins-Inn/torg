/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;

import static org.assertj.core.api.Assertions.assertThat;

class ClusterEventMessagingTest {

    @Test
    void namesMatchTheClusterTopology() throws ReflectiveOperationException {
        ClusterEventMessagingProperties defaults = new ClusterEventMessagingProperties(null);
        assertThat(defaults.prefix()).isEqualTo("torg-codex");
        assertThat(defaults.exchange()).isEqualTo("torg-codex.events");
        assertThat(defaults.queue()).isEqualTo("torg-codex.cluster-events");
        assertThat(defaults.routingKeyPrefix()).isEqualTo("torg-codex.cluster.");
        assertThat(new ClusterEventMessagingProperties("  ").prefix()).isEqualTo("torg-codex");
        ClusterEventMessagingProperties dev = new ClusterEventMessagingProperties(" torg-codex-ng-dev ");
        assertThat(dev.exchange()).isEqualTo("torg-codex-ng-dev.events");
        assertThat(dev.queue()).isEqualTo("torg-codex-ng-dev.cluster-events");
        assertThat(dev.routingKeyPrefix()).isEqualTo("torg-codex-ng-dev.cluster.");
        Constructor<ClusterEventMessaging> constructor = ClusterEventMessaging.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        assertThat(constructor.newInstance()).isNotNull();
    }
}
