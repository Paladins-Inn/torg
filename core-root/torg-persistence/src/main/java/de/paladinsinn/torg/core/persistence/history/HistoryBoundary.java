/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;

import java.util.function.Supplier;

/**
 * The advice around the transaction of a use case that writes the history of the use case (ADR-053). It MUST run outside
 * the transaction advice: the entries are written in the same thread, after the transaction has ended and its database
 * connection is back in the pool, and before the caller gets the result. So the next page shows the entries, and a
 * writer never waits for a second connection while it holds the first one.
 */
@RequiredArgsConstructor
public class HistoryBoundary implements MethodInterceptor {
    /** Finds the writer at the first use case, because the advice is created before the other beans. */
    @NonNull
    private final Supplier<HistoryWriter> writer;

    @Override
    public Object invoke(final MethodInvocation invocation) throws Throwable {
        HistoryWriter current = writer.get();
        if (!current.open()) {
            return invocation.proceed();
        }
        try {
            return invocation.proceed();
        } finally {
            current.close();
        }
    }
}
