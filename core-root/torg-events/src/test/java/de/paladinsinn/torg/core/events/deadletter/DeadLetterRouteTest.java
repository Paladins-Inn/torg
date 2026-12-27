/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.deadletter;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeadLetterRouteTest {
    private static final Duration WAIT = Duration.ofSeconds(1);

    @Test
    void buildsTheRoutingKeyOfARetryQueue() {
        DeadLetterRoute route = new DeadLetterRoute("sub", "q.retry", "q.retry.", 5, "q.parked", WAIT, WAIT);

        assertThat(route.retryRoutingKey(3)).isEqualTo("q.retry.3");
        assertThat(route.retries()).isEqualTo(5);
    }

    @Test
    void checksItsValues() {
        assertThatThrownBy(() -> new DeadLetterRoute(null, "e", "p", 1, "k", WAIT, WAIT))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new DeadLetterRoute("s", null, "p", 1, "k", WAIT, WAIT))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new DeadLetterRoute("s", "e", null, 1, "k", WAIT, WAIT))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new DeadLetterRoute("s", "e", "p", 1, null, WAIT, WAIT))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new DeadLetterRoute("s", "e", "p", 1, "k", null, WAIT))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new DeadLetterRoute("s", "e", "p", 1, "k", WAIT, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new DeadLetterRoute("s", "e", "p", 0, "k", WAIT, WAIT))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
