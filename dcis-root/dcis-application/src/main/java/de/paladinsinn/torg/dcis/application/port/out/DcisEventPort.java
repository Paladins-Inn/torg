/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.domain.event.DcisEvent;

/**
 * Driven port: publishes the domain events of the DCIS (ADR-060). The adapter hands them to the listeners
 * synchronously, in the transaction of the calling use case, so a failing listener rolls the change back. The use
 * cases stay free of frameworks.
 *
 * @author klenkes74
 * @since 2.2.0
 */
@FunctionalInterface
public interface DcisEventPort {
    /** Publishes nothing; for the use cases that are wired without listeners. */
    DcisEventPort NONE = event -> {
    };

    /**
     * @param event the event.
     */
    void publish(DcisEvent event);
}
