/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security.editorial;

import de.paladinsinn.torg.codex.application.port.out.EditorialPublicationRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.event.ApplicationReadyEvent;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** Verifies that the application-ready event triggers exactly one background reconciliation. */
class EditorialPublicationReconcilerCoverageTest {

    private static final long TIMEOUT_SECONDS = 5;

    @Test
    void applicationReadyStartsReconciliation() throws Exception {
        var reconciled = new CountDownLatch(1);
        var registry = new EditorialPublicationRegistry() {
            @Override
            public boolean register(UUID publicationId, String codexId) {
                return false;
            }

            @Override
            public int reconcile() {
                reconciled.countDown();
                return 1;
            }
        };

        new EditorialPublicationReconciler(registry).onApplicationEvent(mock(ApplicationReadyEvent.class));

        assertThat(reconciled.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
    }
}
