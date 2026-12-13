/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.event;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the {@link DomainEventPublisher#publishAll(Iterable)} default method.
 */
class DomainEventPublisherTest {

    @Test
    void publishAllPublishesEveryEventInIterationOrder() {
        List<DomainEvent<?>> published = new ArrayList<>();
        DomainEventPublisher publisher = published::add;
        DomainEvent<String> first = new DomainEvent<>("first", "a");
        DomainEvent<Integer> second = new DomainEvent<>("second", 2);

        publisher.publishAll(List.of(first, second));

        assertThat(published).containsExactly(first, second);
    }

    @Test
    void publishAllWithoutEventsPublishesNothing() {
        List<DomainEvent<?>> published = new ArrayList<>();
        DomainEventPublisher publisher = published::add;

        publisher.publishAll(List.of());

        assertThat(published).isEmpty();
    }
}
