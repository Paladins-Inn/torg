/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The reads of profiles whose results are remembered (ADR-064). A read that started before a change of a profile may
 * end after the profile was forgotten; its old result must not be remembered then. Every change starts a new
 * generation, and a result is remembered only in the generation in which its read started.
 */
final class ProfileReads {
    private final Object lock = new Object();
    private long generation;

    /**
     * Reads and remembers. If a profile changed during the read, it reads once more; if one changed again, the second
     * result counts for this request only, like the one of a request right before the change.
     *
     * @param read     reads the current state.
     * @param remember remembers the result; runs under the lock.
     * @param <T>      the type of the result.
     * @return the result.
     */
    <T> T read(final Supplier<T> read, final Consumer<T> remember) {
        long started = current();
        T result = read.get();
        if (remembered(started, result, remember)) {
            return result;
        }
        started = current();
        result = read.get();
        remembered(started, result, remember);
        return result;
    }

    /**
     * Forgets a changed profile and starts a new generation.
     *
     * @param removal removes the remembered results; runs under the lock.
     */
    void forget(final Runnable removal) {
        synchronized (lock) {
            generation++;
            removal.run();
        }
    }

    private long current() {
        synchronized (lock) {
            return generation;
        }
    }

    private <T> boolean remembered(final long started, final T result, final Consumer<T> remember) {
        synchronized (lock) {
            if (started != generation) {
                return false;
            }
            remember.accept(result);
            return true;
        }
    }
}
