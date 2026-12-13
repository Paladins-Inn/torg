/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.adapter.out.event;

import de.paladinsinn.torg.codex.domain.event.DomainEvent;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link SpringDomainEventPublisherAdapter} forwarding domain events unchanged.
 */
class SpringDomainEventPublisherAdapterTest {

    @Test
    void forwardsEachDomainEventAsIsInOrder() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        SpringDomainEventPublisherAdapter adapter = new SpringDomainEventPublisherAdapter(publisher);
        DomainEvent<String> first = new DomainEvent<>("library.loaded", "payload-1", Map.of("tenant", "t1"));
        DomainEvent<String> second = new DomainEvent<>("library.reloaded", "payload-2");

        adapter.publish(first);
        adapter.publishAll(List.of(second));

        var order = inOrder(publisher);
        order.verify(publisher).publishEvent(first);
        order.verify(publisher).publishEvent(second);
        order.verifyNoMoreInteractions();
    }
}
