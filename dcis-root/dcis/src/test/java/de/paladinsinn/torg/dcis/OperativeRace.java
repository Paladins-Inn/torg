/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.awaitility.Awaitility.await;

/** Runs a request while another transaction changes an operative and commits as soon as the request waits for it. */
public final class OperativeRace {
    private OperativeRace() {
    }

    /**
     * @param transactions the transaction manager.
     * @param jdbc         the database.
     * @param operative    the id of the operative that somebody else changes.
     * @param request      the request that also changes the operative.
     * @param <T>          the type of the answer.
     * @return the answer of the request.
     */
    public static <T> T during(final PlatformTransactionManager transactions, final JdbcTemplate jdbc,
                               final UUID operative, final Callable<T> request) throws Exception {
        try (ExecutorService other = Executors.newSingleThreadExecutor()) {
            Future<T> answer = new TransactionTemplate(transactions).execute(change -> {
                jdbc.update("UPDATE dcis_operative SET version = version + 1 WHERE id = ?", operative);
                Future<T> started = other.submit(request);
                await().atMost(Duration.ofSeconds(60)).until(() -> started.isDone() || jdbc.queryForObject(
                        "SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock'"
                                + " AND query ILIKE 'update%dcis_operative%'", Integer.class) > 0);
                return started;
            });
            return answer.get(60, TimeUnit.SECONDS);
        }
    }
}
