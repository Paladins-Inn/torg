/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.history;

import de.paladinsinn.torg.core.application.message.UserToastRequested;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.aopalliance.intercept.MethodInvocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The writer of the history entries (ADR-053): when it writes, how it repeats, and what it reports. The transactions are
 * played with the synchronisations of Spring; {@code HistoryDecouplingIT} uses real ones.
 */
@ExtendWith(OutputCaptureExtension.class)
class HistoryWriterTest {
    private static final UUID ACTOR = UUID.fromString("0f000000-0000-4000-8000-000000000001");
    private static final UUID OBJECT = UUID.fromString("0f000000-0000-4000-8000-000000000002");
    private static final Instant TIME = Instant.parse("2026-12-28T10:00:00Z");

    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final List<UserToastRequested> toasts = new ArrayList<>();
    private final List<Runnable> handedOver = new ArrayList<>();
    private final List<Duration> pauses = new ArrayList<>();
    /** The entries that reached the store, as {@code <name>@<microseconds after TIME>}. */
    private final List<String> stored = new ArrayList<>();
    private long elapsed;
    private boolean interrupted;
    private TransactionOperations transactions = TransactionOperations.withoutTransaction();
    private Consumer<UserToastRequested> toastPublisher = toasts::add;
    private Executor executor = handedOver::add;

    @AfterEach
    void noTransactionStays() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private HistoryWriter writer() {
        return HistoryWriter.builder().transactions(transactions).meters(meters).toasts(toastPublisher)
                .currentUser(ACTOR::equals).executor(executor).nanoTime(() -> elapsed)
                .pause(duration -> {
                    pauses.add(duration);
                    elapsed += duration.toNanos();
                    return !interrupted;
                }).build();
    }

    private double count(final String name) {
        return meters.counter(name, HistoryWriter.KIND, "syn").count();
    }

    /** Runs the action in a played transaction and completes it with the status. */
    private static void inTransaction(final int status, final Runnable action) {
        TransactionSynchronizationManager.initSynchronization();
        action.run();
        List<TransactionSynchronization> registered = TransactionSynchronizationManager.getSynchronizations();
        registered.forEach(synchronization -> synchronization.afterCompletion(status));
        TransactionSynchronizationManager.clearSynchronization();
    }

    private static Object inBoundary(final HistoryWriter writer, final Runnable action) throws Throwable {
        MethodInvocation invocation = mock(MethodInvocation.class);
        when(invocation.proceed()).thenAnswer(call -> {
            action.run();
            return "result";
        });
        return new HistoryBoundary(() -> writer).invoke(invocation);
    }

    /** A task with one or more entries that fails as often as given. */
    private class Task implements HistoryTask {
        private final String name;
        private final UUID actor;
        private final Instant time;
        private final int entries;
        private final List<RuntimeException> failures;
        private boolean userText;

        private Task(final String name, final UUID actor, final Instant time, final int entries,
                     final RuntimeException... failures) {
            this.name = name;
            this.actor = actor;
            this.time = time;
            this.entries = entries;
            this.failures = new ArrayList<>(List.of(failures));
        }

        private Task(final String name, final RuntimeException... failures) {
            this(name, ACTOR, TIME, 1, failures);
        }

        @Override
        public Instant occurredAt() {
            return time;
        }

        @Override
        public UUID actor() {
            return actor;
        }

        @Override
        public List<Line> lines() {
            return java.util.Collections.nCopies(entries, new Line(OBJECT, "syn", "CHANGED"));
        }

        @Override
        public List<Line> dropUserText() {
            List<Line> replaced = userText ? List.of(new Line(OBJECT, "syn", "CHANGED")) : List.of();
            userText = false;
            return replaced;
        }

        @Override
        public void store(final Instant first, final Long revision) {
            if (!failures.isEmpty()) {
                elapsed += Duration.ofMillis(1).toNanos();
                throw failures.removeFirst();
            }
            stored.add(name + "@" + Duration.between(TIME, first).toNanos() / 1000);
        }
    }

    private static RuntimeException[] failures(final int count) {
        RuntimeException[] result = new RuntimeException[count];
        java.util.Arrays.setAll(result, i -> new IllegalStateException("SYN secret text"));
        return result;
    }

    @Test
    void withoutATransactionTheChangeIsStoredAndTheEntryFollowsAtOnce() {
        writer().write(new Task("a"));
        assertThat(stored).containsExactly("a@0");
        assertThat(toasts).isEmpty();
    }

    @Test
    void theEntriesFollowTheEndOfTheTransactionInTheSameThread() throws Throwable {
        HistoryWriter writer = writer();
        Object result = inBoundary(writer, () -> {
            inTransaction(TransactionSynchronization.STATUS_COMMITTED, () -> {
                writer.write(new Task("a"));
                writer.write(new Task("b"));
                assertThat(stored).as("nothing before the commit").isEmpty();
            });
            assertThat(stored).as("nothing while the connection may be held").isEmpty();
        });
        assertThat(result).isEqualTo("result");
        assertThat(stored).containsExactly("a@0", "b@1");
        assertThat(handedOver).isEmpty();
    }

    @Test
    void aRollbackAndAnUnknownResultWriteNothing() throws Throwable {
        HistoryWriter writer = writer();
        inBoundary(writer, () -> {
            inTransaction(TransactionSynchronization.STATUS_ROLLED_BACK, () -> writer.write(new Task("a")));
            inTransaction(TransactionSynchronization.STATUS_UNKNOWN, () -> writer.write(new Task("b")));
        });
        assertThat(stored).isEmpty();
        assertThat(count(HistoryWriter.MISSING)).isZero();
    }

    @Test
    void aFailureAfterTheCommitKeepsTheEntryAndTheFailure() {
        HistoryWriter writer = writer();
        assertThatThrownBy(() -> inBoundary(writer, () -> {
            inTransaction(TransactionSynchronization.STATUS_COMMITTED, () -> writer.write(new Task("a")));
            throw new IllegalStateException("later");
        })).hasMessage("later");
        assertThat(stored).containsExactly("a@0");
    }

    @Test
    void onlyTheOutermostUseCaseWrites() throws Throwable {
        HistoryWriter writer = writer();
        inBoundary(writer, () -> {
            try {
                inBoundary(writer, () -> inTransaction(TransactionSynchronization.STATUS_COMMITTED,
                        () -> writer.write(new Task("inner"))));
            } catch (Throwable failure) {
                throw new AssertionError(failure);
            }
            assertThat(stored).isEmpty();
        });
        assertThat(stored).containsExactly("inner@0");
    }

    @Test
    void aTransactionWithoutABoundaryHandsItsEntriesToAnotherThread() {
        HistoryWriter writer = writer();
        inTransaction(TransactionSynchronization.STATUS_COMMITTED, () -> writer.write(new Task("a")));
        assertThat(stored).isEmpty();
        assertThat(handedOver).hasSize(1);
        handedOver.getFirst().run();
        assertThat(stored).containsExactly("a@0");
    }

    @Test
    void anOuterTransactionThatStillRunsHandsTheEntriesToAnotherThread() throws Throwable {
        HistoryWriter writer = writer();
        inBoundary(writer, () -> {
            inTransaction(TransactionSynchronization.STATUS_COMMITTED, () -> writer.write(new Task("a")));
            TransactionSynchronizationManager.initSynchronization();
        });
        assertThat(stored).isEmpty();
        assertThat(handedOver).hasSize(1);
    }

    @Test
    void aRejectedHandOverIsAMissingEntry(final CapturedOutput output) {
        executor = task -> {
            throw new RejectedExecutionException("stopped");
        };
        HistoryWriter writer = writer();
        inTransaction(TransactionSynchronization.STATUS_COMMITTED, () -> writer.write(new Task("a")));
        assertThat(count(HistoryWriter.MISSING)).isEqualTo(1);
        assertThat(output).contains("attempts=0, error=java.util.concurrent.RejectedExecutionException");
    }

    @Test
    void theEntriesKeepTheTimeOfTheirEventAndTheirOrder() throws Throwable {
        HistoryWriter writer = writer();
        inBoundary(writer, () -> inTransaction(TransactionSynchronization.STATUS_COMMITTED, () -> {
            writer.write(new Task("three", ACTOR, TIME, 3));
            writer.write(new Task("same", ACTOR, TIME, 1));
            writer.write(new Task("later", ACTOR, TIME.plusSeconds(1), 1));
        }));
        assertThat(stored).containsExactly("three@0", "same@3", "later@1000000");
    }

    @Test
    void aRepetitionSucceedsWithoutAReport(final CapturedOutput output) {
        writer().write(new Task("a", failures(2)));
        assertThat(stored).containsExactly("a@0");
        assertThat(pauses).containsExactly(Duration.ofMillis(100), Duration.ofMillis(200));
        assertThat(count(HistoryWriter.REPEATED)).isEqualTo(2);
        assertThat(count(HistoryWriter.MISSING)).isZero();
        assertThat(toasts).isEmpty();
        assertThat(output).doesNotContain("History entry not written. ");
    }

    @Test
    void aMissingEntryIsLoggedCountedAndShownToTheUserWhoActed(final CapturedOutput output) {
        writer().write(new Task("a", ACTOR, TIME, 2, failures(3)));
        assertThat(stored).isEmpty();
        assertThat(count(HistoryWriter.MISSING)).as("both entries of the event").isEqualTo(2);
        assertThat(output).contains("WARN").contains("History entry not written. object=" + OBJECT
                        + ", kind=syn, entry=CHANGED, attempts=3, error=java.lang.IllegalStateException")
                .doesNotContain("SYN secret text");
        assertThat(toasts).containsExactly(UserToastRequested.of(UserToastRequested.Severity.WARNING,
                "history-entry-missing"));
    }

    @Test
    void nobodyElseGetsTheToastAndTheOtherEntriesFollow() throws Throwable {
        HistoryWriter writer = writer();
        inBoundary(writer, () -> inTransaction(TransactionSynchronization.STATUS_COMMITTED, () -> {
            writer.write(new Task("job", null, TIME, 1, failures(3)));
            writer.write(new Task("next"));
        }));
        assertThat(toasts).isEmpty();
        assertThat(stored).containsExactly("next@1");
    }

    @Test
    void theToastComesOnceForSeveralMissingEntries() throws Throwable {
        HistoryWriter writer = writer();
        inBoundary(writer, () -> inTransaction(TransactionSynchronization.STATUS_COMMITTED, () -> {
            writer.write(new Task("a", failures(3)));
            writer.write(new Task("b", failures(3)));
        }));
        assertThat(toasts).hasSize(1);
        assertThat(elapsed).as("all repetitions together").isLessThan(HistoryWriter.BUDGET.toNanos());
    }

    @Test
    void aFailingToastDoesNotReachTheAction(final CapturedOutput output) {
        toastPublisher = toast -> {
            throw new IllegalStateException("no toast");
        };
        writer().write(new Task("a", failures(3)));
        assertThat(output).contains("No toast about a missing history entry. error=java.lang.IllegalStateException");
    }

    @Test
    void anInterruptedThreadDoesNotRepeat() {
        interrupted = true;
        writer().write(new Task("a", failures(1)));
        assertThat(stored).isEmpty();
        assertThat(count(HistoryWriter.MISSING)).isEqualTo(1);
        assertThat(count(HistoryWriter.REPEATED)).isZero();
    }

    @Test
    void aSlowAttemptUsesTheBudgetUpAndTheNextEventIsStillTriedOnce() throws Throwable {
        HistoryWriter writer = writer();
        inBoundary(writer, () -> inTransaction(TransactionSynchronization.STATUS_COMMITTED, () -> {
            elapsed = 0;
            writer.write(new Task("slow", failures(1)) {
                @Override
                public void store(final Instant first, final Long revision) {
                    elapsed += Duration.ofSeconds(2).toNanos();
                    super.store(first, revision);
                }
            });
            writer.write(new Task("next"));
        }));
        assertThat(pauses).isEmpty();
        assertThat(count(HistoryWriter.MISSING)).isEqualTo(1);
        assertThat(stored).containsExactly("next@1");
    }

    @Test
    void aDatabaseWithoutConnectionsIsNotAskedForEveryEntry() throws Throwable {
        List<String> asked = new ArrayList<>();
        transactions = new TransactionOperations() {
            @Override
            public <T> T execute(final org.springframework.transaction.support.TransactionCallback<T> action) {
                asked.add("connection");
                elapsed += Duration.ofSeconds(30).toNanos();
                throw new CannotCreateTransactionException("no connection");
            }
        };
        HistoryWriter writer = writer();
        inBoundary(writer, () -> inTransaction(TransactionSynchronization.STATUS_COMMITTED, () -> {
            writer.write(new Task("a"));
            writer.write(new Task("b"));
        }));
        assertThat(asked).hasSize(1);
        assertThat(count(HistoryWriter.MISSING)).isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(classes = {DataIntegrityViolationException.class, UncategorizedSQLException.class})
    void aRefusedTextOfTheUserDoesNotCostTheEntry(final Class<?> type, final CapturedOutput output) {
        Task task = new Task("a", type == DataIntegrityViolationException.class
                ? new DataIntegrityViolationException("SYN secret text")
                : new UncategorizedSQLException("syn", null, new SQLException("SYN secret text")));
        task.userText = true;

        writer().write(task);

        assertThat(stored).containsExactly("a@0");
        assertThat(pauses).as("at once").isEmpty();
        assertThat(count(HistoryWriter.DEFAULTED)).isEqualTo(1);
        assertThat(count(HistoryWriter.MISSING)).isZero();
        assertThat(output).contains("History entry written with its default text").contains("object=" + OBJECT)
                .doesNotContain("SYN secret text");
    }

    @Test
    void anotherFailureKeepsTheTextOfTheUserAndIsRepeated() {
        Task task = new Task("a", new DataAccessResourceFailureException("down"), new TransientDataAccessResourceException(
                "busy"));
        task.userText = true;

        writer().write(task);

        assertThat(task.userText).isTrue();
        assertThat(pauses).hasSize(2);
        assertThat(count(HistoryWriter.DEFAULTED)).isZero();
    }

    @Test
    void aDataErrorWithoutATextOfTheUserIsRepeatedAndThenMissing() {
        writer().write(new Task("a", new DataIntegrityViolationException("1"), new DataIntegrityViolationException("2"),
                new DataIntegrityViolationException("3")));

        assertThat(count(HistoryWriter.MISSING)).isEqualTo(1);
        assertThat(new HistoryTask() {
            @Override
            public Instant occurredAt() {
                return TIME;
            }

            @Override
            public UUID actor() {
                return ACTOR;
            }

            @Override
            public List<Line> lines() {
                return List.of();
            }

            @Override
            public void store(final Instant time, final Long revision) {
                // nothing to store
            }
        }.dropUserText()).as("the default").isEmpty();
    }

    @Test
    void theCountersExistBeforeTheFirstMissingEntry() {
        writer().register("early");
        assertThat(meters.get(HistoryWriter.MISSING).tag(HistoryWriter.KIND, "early").counter().count()).isZero();
        assertThat(meters.get(HistoryWriter.REPEATED).tag(HistoryWriter.KIND, "early").counter().count()).isZero();
    }

    @Test
    void theBoundaryNeedsAWriter() {
        assertThatNullPointerException().isThrownBy(() -> new HistoryBoundary(null));
    }
}
