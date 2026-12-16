/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security.editorial;

import de.paladinsinn.torg.codex.application.port.out.EditorialPublicationRegistry;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class EditorialPublicationReconcilerTest {

    @Test
    void reconcilesExistingPublicationsOnceWithoutBlockingStartup() throws Exception {
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var registry = new EditorialPublicationRegistry() {
            @Override
            public boolean register(UUID publicationId, String codexId) {
                return false;
            }

            @Override
            public int reconcile() {
                started.countDown();
                try {
                    release.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
                return 2;
            }
        };

        var run = new EditorialPublicationReconciler(registry).start();

        assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(run).isNotDone();
        release.countDown();
        assertThat(run.get(5, TimeUnit.SECONDS)).isEqualTo(2);
    }

    @Test
    void failuresAreContained() throws Exception {
        var registry = new EditorialPublicationRegistry() {
            @Override
            public boolean register(UUID publicationId, String codexId) {
                return false;
            }

            @Override
            public int reconcile() {
                throw new IllegalStateException("protection API unavailable");
            }
        };

        assertThat(new EditorialPublicationReconciler(registry).start().get(5, TimeUnit.SECONDS)).isZero();
    }
}
