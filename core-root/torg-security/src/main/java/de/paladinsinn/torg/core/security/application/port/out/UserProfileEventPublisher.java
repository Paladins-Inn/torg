/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.out;

import de.paladinsinn.torg.core.security.domain.event.UserProfileEvent;

/**
 * Driven port: publishes the domain events of the user profiles (ADR-064) synchronously, in the thread and the
 * transaction of the use case. The auto-configuration publishes them as Spring application events, so an application
 * listens with {@code @EventListener} or {@code @TransactionalEventListener}; a listener that fails rolls the change
 * back. The history of the profile is written after the commit from these events and never prevents a change (ADR-053).
 */
@FunctionalInterface
public interface UserProfileEventPublisher {
    /** A publisher that drops every event, for use cases without listeners. */
    UserProfileEventPublisher NONE = event -> {
    };

    /**
     * @param event the event of a stored change.
     */
    void publish(UserProfileEvent event);
}
