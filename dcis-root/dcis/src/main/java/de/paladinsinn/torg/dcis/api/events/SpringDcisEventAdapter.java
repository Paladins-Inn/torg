/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events;

import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.domain.event.DcisEvent;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;

/**
 * Publishes the domain events of the DCIS as Spring events (ADR-060). Spring calls the listeners synchronously, in the
 * thread and the transaction of the publishing use case: no {@code @Async}, so the tenant and security context stay
 * with the call (constitution §II), and a failing listener rolls the change back.
 *
 * @author klenkes74
 * @since 2.2.0
 */
@Slf4j
@RequiredArgsConstructor
public class SpringDcisEventAdapter implements DcisEventPort {
    @NonNull
    private final ApplicationEventPublisher publisher;

    @Override
    public void publish(final DcisEvent event) {
        log.debug("Publishing domain event. event={}", event);
        publisher.publishEvent(event);
    }
}
