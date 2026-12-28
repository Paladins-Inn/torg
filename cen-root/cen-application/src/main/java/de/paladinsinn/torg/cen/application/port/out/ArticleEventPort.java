/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.out;

import de.paladinsinn.torg.cen.domain.event.ArticleChanged;

/**
 * Driven port: publishes the changes of the articles by the editors (ADR-065). The adapter hands an event to the
 * listeners of the application synchronously, in the transaction of the calling use case.
 */
@FunctionalInterface
public interface ArticleEventPort {
    /**
     * @param event the event.
     */
    void publish(ArticleChanged event);
}
