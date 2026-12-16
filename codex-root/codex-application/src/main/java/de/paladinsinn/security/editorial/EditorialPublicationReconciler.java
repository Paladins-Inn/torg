/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security.editorial;

import de.paladinsinn.torg.codex.application.port.out.EditorialPublicationRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;

import java.util.concurrent.CompletableFuture;

/**
 * Registers publications that have no Protection API resource yet, once after start-up (T028).
 *
 * <p>Runs on a virtual thread so readiness is not delayed by the identity provider. Registration is idempotent,
 * so concurrent replicas are safe; publications that still fail are retried on their next save.
 */
@Slf4j
@RequiredArgsConstructor
public final class EditorialPublicationReconciler implements ApplicationListener<ApplicationReadyEvent> {
    private final EditorialPublicationRegistry registry;

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        start();
    }

    CompletableFuture<Integer> start() {
        var result = new CompletableFuture<Integer>();
        Thread.ofVirtual().name("editorial-publication-reconcile").start(() -> {
            int added = 0;
            try {
                added = registry.reconcile();
                log.atInfo().addKeyValue("registered", added).log("Editorial publication resources reconciled");
            } catch (RuntimeException failure) {
                log.atWarn().addKeyValue("outcome", "failed")
                        .log("Editorial publication reconciliation failed; scoped access stays denied until retried");
            }
            result.complete(added);
        });
        return result;
    }
}
