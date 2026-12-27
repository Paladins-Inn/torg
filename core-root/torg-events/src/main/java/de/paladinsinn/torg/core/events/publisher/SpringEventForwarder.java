/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.publisher;

import de.paladinsinn.torg.core.events.api.EventSender;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeRegistry;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.PayloadApplicationEvent;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Objects;

/**
 * Forwards the local Spring events of the own system to the broker (ADR-003). An event is forwarded if its class is
 * registered and its routing key starts with {@code <torg.events.system>.}: an application sends only the events of
 * its own system. Received events are never forwarded ({@link RemoteEventScope}).
 *
 * <p>Inside a transaction the event is sent after the commit and dropped on a rollback. Without a transaction it is
 * sent at once. There is no outbox: an event is lost if the broker fails or the process stops between the commit and
 * the send. Sending never throws ({@link BrokerEventSender}), so it never breaks the business transaction.</p>
 */
public class SpringEventForwarder implements ApplicationListener<ApplicationEvent> {
    private final CloudEventTypeRegistry registry;
    private final EventSender sender;
    private final String routingKeyPrefix;

    /**
     * Creates the forwarder.
     *
     * @param registry the registered event types
     * @param sender   the broker sender
     * @param system   the name of the own system, the first word of its routing keys
     */
    public SpringEventForwarder(final CloudEventTypeRegistry registry, final EventSender sender,
                                final String system) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.sender = Objects.requireNonNull(sender, "sender");
        this.routingKeyPrefix = Objects.requireNonNull(system, "system") + ".";
    }

    @Override
    public void onApplicationEvent(final ApplicationEvent event) {
        if (!(event instanceof PayloadApplicationEvent<?> payloadEvent) || RemoteEventScope.isActive()) {
            return;
        }
        Object payload = payloadEvent.getPayload();
        boolean own = registry.byClass(payload.getClass())
                .filter(descriptor -> descriptor.routingKey().startsWith(routingKeyPrefix))
                .isPresent();
        if (!own) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sender.send(payload);
                }
            });
        } else {
            sender.send(payload);
        }
    }
}
