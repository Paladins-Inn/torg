/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.purge;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.out.ProfilePurgeCleanup;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.ToIntFunction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The scheduled purge of closed user profiles (ADR-064): each due profile is purged on its own, a failure stops neither
 * the run nor the other parts, and the schedule runs the job in UTC until it is closed.
 */
@SuppressWarnings("unchecked")
class ProfilePurgeJobTest {
    private static final UUID FIRST = UUID.fromString("00000000-0000-4000-8000-0000000000b1");
    private static final UUID SECOND = UUID.fromString("00000000-0000-4000-8000-0000000000b2");
    private static final UUID THIRD = UUID.fromString("00000000-0000-4000-8000-0000000000b3");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2030-01-31T10:00:00Z"), ZoneOffset.UTC);

    private final AccountLifecycle accounts = mock(AccountLifecycle.class);
    private final ToIntFunction<Instant> cleanup = mock(ToIntFunction.class);
    private final ToIntFunction<Instant> other = mock(ToIntFunction.class);
    private final List<ProfilePurgeCleanup> cleanups = List.of(new ProfilePurgeCleanup("syn-first", cleanup),
            new ProfilePurgeCleanup("syn-second", other));
    private final ProfilePurgeJob job = new ProfilePurgeJob(accounts, cleanups, CLOCK);

    @Test
    void everyDueProfileIsPurgedOnItsOwnAndAFailureIsCounted() {
        when(accounts.findPurgeDue()).thenReturn(List.of(FIRST, SECOND, THIRD));
        when(accounts.purge(FIRST)).thenReturn(true);
        when(accounts.purge(SECOND)).thenThrow(new IllegalStateException("syn failure with personal data"));
        when(accounts.purge(THIRD)).thenReturn(false);

        assertThat(job.purge()).isEqualTo(new ProfilePurgeJob.Result(3, 1, 1));

        verify(accounts).purge(THIRD);
    }

    @Test
    void aFailingSearchEndsTheRunWithoutPurging() {
        when(accounts.findPurgeDue()).thenThrow(new IllegalStateException("syn"));

        job.run();

        assertThat(job.purge()).isEqualTo(new ProfilePurgeJob.Result(0, 0, 0));
    }

    @Test
    void theExpiredLinkCodesAreDeletedAfterTheProfilesAndAFailureOfOnePartDoesNotStopTheOther() {
        when(accounts.findPurgeDue()).thenReturn(List.of(FIRST));
        when(accounts.purge(FIRST)).thenReturn(true);
        when(accounts.purgeExpiredLinkCodes()).thenReturn(4);

        assertThat(job.purge()).isEqualTo(new ProfilePurgeJob.Result(1, 1, 0));

        InOrder order = inOrder(accounts);
        order.verify(accounts).purge(FIRST);
        order.verify(accounts).purgeExpiredLinkCodes();

        when(accounts.findPurgeDue()).thenThrow(new IllegalStateException("syn"));
        assertThat(job.purge()).isEqualTo(new ProfilePurgeJob.Result(0, 0, 0));
        verify(accounts, times(2)).purgeExpiredLinkCodes();

        doReturn(List.of(FIRST)).when(accounts).findPurgeDue();
        when(accounts.purgeExpiredLinkCodes()).thenThrow(new IllegalStateException("syn failure"));
        assertThat(job.purge()).isEqualTo(new ProfilePurgeJob.Result(1, 1, 0));
    }

    @Test
    void theStepsOfTheApplicationRunAtLastAndAFailureDoesNotStopTheNextOne() {
        when(accounts.findPurgeDue()).thenReturn(List.of(FIRST));
        when(accounts.purge(FIRST)).thenReturn(true);
        when(cleanup.applyAsInt(CLOCK.instant())).thenReturn(2)
                .thenThrow(new IllegalStateException("syn failure"));

        assertThat(job.purge()).isEqualTo(new ProfilePurgeJob.Result(1, 1, 0));
        InOrder order = inOrder(accounts, cleanup);
        order.verify(accounts).purge(FIRST);
        order.verify(accounts).purgeExpiredLinkCodes();
        order.verify(cleanup).applyAsInt(CLOCK.instant());

        assertThat(job.purge()).isEqualTo(new ProfilePurgeJob.Result(1, 1, 0));
        verify(cleanup, times(2)).applyAsInt(CLOCK.instant());
        verify(other, times(2)).applyAsInt(CLOCK.instant());
    }

    @Test
    void theJobNeedsItsCollaborators() {
        assertThatNullPointerException().isThrownBy(() -> new ProfilePurgeJob(null, cleanups, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new ProfilePurgeJob(accounts, null, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new ProfilePurgeJob(accounts, cleanups, null));
    }

    @Test
    void theScheduleRunsTheJobUntilItIsClosed() throws InterruptedException {
        CountDownLatch ran = new CountDownLatch(1);
        ProfilePurgeSchedule schedule = new ProfilePurgeSchedule(ran::countDown, "* * * * * *");
        try {
            assertThat(schedule.isRunning()).isTrue();
            assertThat(ran.await(5, TimeUnit.SECONDS)).isTrue();
        } finally {
            schedule.close();
        }
        assertThat(schedule.isRunning()).isFalse();
        assertThatIllegalArgumentException().isThrownBy(() -> new ProfilePurgeSchedule(() -> { }, "not a cron"));
    }
}
