/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/** A result is remembered only if no profile changed since its read started (ADR-064). */
class ProfileReadsTest {
    private static final int TIMEOUT_SECONDS = 30;

    private final ProfileReads reads = new ProfileReads();
    private final List<String> remembered = new ArrayList<>();

    @Test
    void anUndisturbedReadIsRememberedOnce() {
        assertThat(reads.read(() -> "current", remembered::add)).isEqualTo("current");
        assertThat(remembered).containsExactly("current");
    }

    @Test
    void aSecondChangeDuringTheSecondReadRemembersNothing() {
        AtomicInteger count = new AtomicInteger();

        String result = reads.read(() -> {
            reads.forget(remembered::clear);
            return "read " + count.incrementAndGet();
        }, remembered::add);

        assertThat(result).isEqualTo("read 2");
        assertThat(remembered).isEmpty();
    }

    @Test
    void aRevocationInAnotherThreadThatEndsWhileTheReadRunsIsSeen() throws Exception {
        AtomicReference<String> stored = new AtomicReference<>("admin");
        CountDownLatch reading = new CountDownLatch(1);
        CountDownLatch revoked = new CountDownLatch(1);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<String> result = pool.submit(() -> reads.read(() -> {
                String roles = stored.get();
                reading.countDown();
                await(revoked);
                return roles;
            }, remembered::add));
            await(reading);
            stored.set("none");
            reads.forget(remembered::clear);
            revoked.countDown();

            assertThat(result.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isEqualTo("none");
        } finally {
            pool.shutdownNow();
        }
        assertThat(remembered).containsExactly("none");
    }

    private static void await(final CountDownLatch latch) {
        try {
            assertThat(latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException interrupted) {
            throw new IllegalStateException(interrupted);
        }
    }
}
