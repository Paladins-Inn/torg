/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history;

import de.paladinsinn.torg.core.application.message.UserToastRequested;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.Builder;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.UncategorizedDataAccessException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Writes the history entries of the domain events after the commit of the action, in a transaction of their own
 * (ADR-053). The history never prevents an action, and an action that is rolled back writes no entry.
 *
 * <ul>
 *     <li><b>When.</b> {@link HistoryBoundary} runs the writer in the thread of the use case, as soon as the transaction
 *     has ended and its connection is free. A transaction without such a boundary hands its entries to another thread
 *     instead: writing them in the callback of the commit would need a second connection while the first one is still
 *     held, which blocks a small pool.</li>
 *     <li><b>Time and order.</b> An entry has the time of its event. Events of one action with the same time are kept
 *     apart by microseconds.</li>
 *     <li><b>Failures.</b> The entries of an event are written together, at most {@link #ATTEMPTS} times within
 *     {@link #BUDGET}. Then the writer logs a {@code WARN} for each entry, counts it in {@link #MISSING}, and asks for one
 *     toast for the user who acted.</li>
 *     <li><b>Refused texts.</b> If the database refuses the data and an entry has a text of the user, the writer stores it
 *     with its default text at once, logs a {@code WARN}, and counts it in {@link #DEFAULTED}.</li>
 * </ul>
 *
 * <p>The entries of a transaction get the revision that Hibernate Envers wrote in it (ADR-066), so a reader can compare the
 * object before and after the action.</p>
 *
 * <p>There is no outbox: a stop of the process between the commit and the entry leaves a gap. An entry that must not have
 * a gap is a legal entry, which the recorder of the DCIS writes in the transaction of the action.</p>
 */
@Slf4j
@Builder
public class HistoryWriter {
    /** The counter of the entries that could not be written, with the tag {@link #KIND}. */
    public static final String MISSING = "torg.history.entries.missing";
    /** The counter of the repeated attempts to write an entry, with the tag {@link #KIND}. */
    public static final String REPEATED = "torg.history.entries.repeated";
    /** The counter of the entries whose text of the user the database refused, with the tag {@link #KIND}. */
    public static final String DEFAULTED = "torg.history.entries.defaulted";
    /** The tag with the kind of the data object. */
    public static final String KIND = "kind";
    /** The code of the toast about a missing entry. */
    public static final String TOAST = "history-entry-missing";
    /** How often the entries of an event are tried. */
    static final int ATTEMPTS = 3;
    /** No repetition starts later than this after the first attempt, for all events of an action together. */
    static final Duration BUDGET = Duration.ofMillis(900);
    /** The pause before the first repetition; it doubles with each further one. */
    static final Duration INITIAL_PAUSE = Duration.ofMillis(100);
    private static final Supplier<Long> NO_REVISION = () -> null;

    /** Runs an action in a new transaction. */
    @NonNull
    private final TransactionOperations transactions;
    @NonNull
    private final MeterRegistry meters;
    /** Publishes the toast; the application delivers it to the user of the current request. */
    @NonNull
    private final Consumer<UserToastRequested> toasts;
    /** Whether a user profile is the one of the user of the current request. */
    @NonNull
    private final Predicate<UUID> currentUser;
    /** Writes the entries of a transaction without a boundary. */
    @NonNull
    private final Executor executor;
    /** Waits; {@code false} if the thread was interrupted. */
    @NonNull
    private final Predicate<Duration> pause;
    /** The time in nanoseconds for the measurement of the {@link #BUDGET}. */
    @NonNull
    private final LongSupplier nanoTime;
    /** Finds the revision of the running action in the change log (ADR-066); its number is known after the commit. */
    @NonNull
    @Builder.Default
    private final Supplier<Supplier<Long>> revisions = () -> NO_REVISION;
    /** The committed entries of the use case that runs in this thread; no value outside of a boundary. */
    private final ThreadLocal<Deque<Pending>> committed = new ThreadLocal<>();

    /**
     * Registers the counters of a kind with the value zero, so that an alert sees the first missing entry.
     *
     * @param kind a kind of data objects.
     */
    public void register(final String kind) {
        counter(MISSING, kind);
        counter(REPEATED, kind);
        counter(DEFAULTED, kind);
    }

    /**
     * Takes the entries of an event. Within a transaction, they are written after its commit and forgotten at its rollback;
     * without one, the change is stored already, and they are written at once.
     *
     * @param task the entries of the event.
     */
    public void write(final HistoryTask task) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            store(List.of(new Pending(task, NO_REVISION)));
            return;
        }
        // No @TransactionalEventListener: an event publication registry on the class path of an application, for example of
        // Spring Modulith, would store every event of such a listener in the database of the application.
        Pending pending = new Pending(task, revisions.get());
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(final int status) {
                if (status == STATUS_COMMITTED) {
                    committed(pending);
                }
            }
        });
    }

    /**
     * Starts the boundary of a use case in this thread.
     *
     * @return {@code false} if a use case further out in this thread has a boundary already.
     */
    boolean open() {
        if (committed.get() != null) {
            return false;
        }
        committed.set(new ArrayDeque<>());
        return true;
    }

    /** Ends the boundary of the outermost use case and writes its committed entries. */
    void close() {
        Deque<Pending> tasks = committed.get();
        committed.remove();
        if (tasks.isEmpty()) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            // The use case committed a transaction of its own inside another one, which still holds a connection.
            handOver(tasks);
        } else {
            store(tasks);
        }
    }

    private void committed(final Pending task) {
        Deque<Pending> tasks = committed.get();
        if (tasks == null) {
            handOver(List.of(task));
        } else {
            tasks.add(task);
        }
    }

    /** The other thread has neither a request nor a security context, and it needs none: the event names the actor. */
    private void handOver(final Collection<Pending> tasks) {
        try {
            executor.execute(() -> store(tasks));
        } catch (RuntimeException rejected) {
            tasks.forEach(pending -> missing(pending.task(), rejected, 0));
        }
    }

    private void store(final Collection<Pending> tasks) {
        Run run = new Run(nanoTime.getAsLong());
        tasks.forEach(run::store);
        if (run.userMisses) {
            toast();
        }
    }

    private void toast() {
        try {
            toasts.accept(UserToastRequested.of(UserToastRequested.Severity.WARNING, TOAST));
        } catch (RuntimeException failure) {
            log.warn("No toast about a missing history entry. error={}", failure.getClass().getName());
        }
    }

    private void missing(final HistoryTask task, final RuntimeException failure, final int attempts) {
        for (HistoryTask.Line line : task.lines()) {
            counter(MISSING, line.kind()).increment();
            // The class of the exception only: its message may hold the text of the entry (ADR-022).
            log.warn("History entry not written. object={}, kind={}, entry={}, attempts={}, error={}", line.object(),
                    line.kind(), line.entry(), attempts, failure.getClass().getName());
        }
    }

    private void defaulted(final List<HistoryTask.Line> lines) {
        for (HistoryTask.Line line : lines) {
            counter(DEFAULTED, line.kind()).increment();
            log.warn("History entry written with its default text: the database refused the text of the user. object={},"
                    + " kind={}, entry={}", line.object(), line.kind(), line.entry());
        }
    }

    /** The data itself is refused, so a repetition with the same data fails again. */
    private static boolean isDataError(final RuntimeException failure) {
        return failure instanceof DataIntegrityViolationException || failure instanceof UncategorizedDataAccessException;
    }

    private Counter counter(final String name, final String kind) {
        return meters.counter(name, KIND, kind);
    }

    /**
     * The entries of an event with the revision of their action.
     *
     * @param task     the entries.
     * @param revision gives the number of the revision after the commit.
     */
    private record Pending(HistoryTask task, Supplier<Long> revision) {
    }

    /** The entries of one action, one event after the other. */
    private final class Run {
        private final long start;
        /** The earliest time of the next entry, so that the order of the events stays. */
        private Instant next = Instant.MIN;
        /** Set when the database gave no connection until the budget was used up: each further attempt would wait again. */
        private CannotCreateTransactionException unreachable;
        private boolean userMisses;

        private Run(final long start) {
            this.start = start;
        }

        private void store(final Pending pending) {
            HistoryTask task = pending.task();
            Instant time = task.occurredAt().isBefore(next) ? next : task.occurredAt();
            next = time.plus(task.lines().size(), ChronoUnit.MICROS);
            if (!stored(task, time, pending.revision().get())) {
                userMisses |= currentUser.test(task.actor());
            }
        }

        private boolean stored(final HistoryTask task, final Instant time, final Long revision) {
            if (unreachable != null) {
                missing(task, unreachable, 0);
                return false;
            }
            Duration wait = INITIAL_PAUSE;
            int attempt = 1;
            List<HistoryTask.Line> refused = List.of();
            while (true) {
                try {
                    transactions.executeWithoutResult(status -> task.store(time, revision));
                    defaulted(refused);
                    return true;
                } catch (RuntimeException failure) {
                    List<HistoryTask.Line> replaced = isDataError(failure) ? task.dropUserText() : List.of();
                    if (!replaced.isEmpty()) {
                        refused = replaced;
                        continue;
                    }
                    boolean spent = nanoTime.getAsLong() - start > BUDGET.minus(wait).toNanos();
                    if (spent && failure instanceof CannotCreateTransactionException connection) {
                        unreachable = connection;
                    }
                    if (attempt == ATTEMPTS || spent || !pause.test(wait)) {
                        missing(task, failure, attempt);
                        return false;
                    }
                    log.debug("History entry not written yet; trying again. attempt={}, error={}", attempt,
                            failure.getClass().getName());
                    task.lines().forEach(line -> counter(REPEATED, line.kind()).increment());
                    wait = wait.multipliedBy(2);
                    attempt++;
                }
            }
        }
    }
}
