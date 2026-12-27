/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.profiles;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.dcis.api.configuration.ProfilePurgeConfiguration;
import de.paladinsinn.torg.dcis.application.port.in.ProfilePurgeCommand;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.FormerProfilePort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.application.port.out.ProfileReferencePort;
import de.paladinsinn.torg.dcis.application.service.TitleImages;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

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
 * The scheduled purge of closed user profiles of the DCIS (ADR-064): each due profile is purged on its own, a failure
 * stops neither the run nor the other profiles, and the schedule runs the job in UTC until it is closed.
 */
class ProfilePurgeJobTest {
    private static final UUID FIRST = UUID.fromString("00000000-0000-4000-8000-0000000000b1");
    private static final UUID SECOND = UUID.fromString("00000000-0000-4000-8000-0000000000b2");
    private static final UUID THIRD = UUID.fromString("00000000-0000-4000-8000-0000000000b3");

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2030-01-31T10:00:00Z"), ZoneOffset.UTC);

    private final AccountLifecycle accounts = mock(AccountLifecycle.class);
    private final FormerProfilePort formerProfiles = mock(FormerProfilePort.class);
    private final ProfilePurgeJob job = new ProfilePurgeJob(accounts, formerProfiles, CLOCK);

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
    void theFormerCopiesOfPurgedProfilesGoAtLastAndAFailureDoesNotStopTheRun() {
        when(accounts.findPurgeDue()).thenReturn(List.of(FIRST));
        when(accounts.purge(FIRST)).thenReturn(true);
        when(formerProfiles.deleteExpired(CLOCK.instant())).thenReturn(2)
                .thenThrow(new IllegalStateException("syn failure"));

        assertThat(job.purge()).isEqualTo(new ProfilePurgeJob.Result(1, 1, 0));
        InOrder order = inOrder(accounts, formerProfiles);
        order.verify(accounts).purge(FIRST);
        order.verify(accounts).purgeExpiredLinkCodes();
        order.verify(formerProfiles).deleteExpired(CLOCK.instant());

        assertThat(job.purge()).isEqualTo(new ProfilePurgeJob.Result(1, 1, 0));
        verify(formerProfiles, times(2)).deleteExpired(CLOCK.instant());
    }

    @Test
    void theHookOfTheFormerTablesDeletesTheCopyOfTheProfile() {
        when(formerProfiles.delete(FIRST)).thenReturn(1);

        new FormerProfilePurgeHook(formerProfiles).beforePurge(FIRST);

        verify(formerProfiles).delete(FIRST);
        assertThatNullPointerException().isThrownBy(() -> new FormerProfilePurgeHook(null));
    }

    @Test
    void theHookPseudonymizesTheProfileThroughTheUseCase() {
        ProfilePurgeCommand command = mock(ProfilePurgeCommand.class);

        new DcisProfilePurgeHook(command).beforePurge(FIRST);

        verify(command).pseudonymizeForPurge(FIRST);
        assertThatNullPointerException().isThrownBy(() -> new DcisProfilePurgeHook(null));
        assertThatNullPointerException().isThrownBy(() -> new ProfilePurgeJob(null, formerProfiles, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new ProfilePurgeJob(accounts, null, CLOCK));
        assertThatNullPointerException().isThrownBy(() -> new ProfilePurgeJob(accounts, formerProfiles, null));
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

    @Test
    void theConfigurationWiresTheUseCaseTheHookTheJobAndTheSchedule() {
        ProfilePurgeConfiguration configuration = new ProfilePurgeConfiguration();
        ProfilePurgeProperties properties = new ProfilePurgeProperties();
        assertThat(properties.isEnabled()).isTrue();
        assertThat(properties.getCron()).isEqualTo(ProfilePurgeProperties.DEFAULT_CRON);

        assertThat(configuration.profileReferenceAdapter(mock(EntityManager.class))).isNotNull();
        ProfilePurgeCommand command = configuration.profilePurgeService(mock(OperativePersistencePort.class),
                new TitleImages(mock(OperativePortraitPort.class), mock(ImageReferencePort.class)),
                DcisEventPort.NONE, mock(ProfileReferencePort.class), Clock.systemUTC());
        assertThat(configuration.dcisProfilePurgeHook(command)).isNotNull();
        assertThat(configuration.formerProfileAdapter(mock(EntityManager.class))).isNotNull();
        assertThat(configuration.formerProfilePurgeHook(formerProfiles)).isNotNull();
        ProfilePurgeJob configured = configuration.profilePurgeJob(accounts, formerProfiles, CLOCK);
        properties.setCron("0 0 4 * * *");
        ProfilePurgeSchedule schedule = configuration.profilePurgeSchedule(configured, properties);
        try {
            assertThat(schedule.isRunning()).isTrue();
        } finally {
            schedule.close();
        }
    }
}
