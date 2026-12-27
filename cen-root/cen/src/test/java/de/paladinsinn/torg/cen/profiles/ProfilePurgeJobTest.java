/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.profiles;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The scheduled purge of closed user profiles (ADR-064): each due profile is purged on its own, and a failure stops
 * neither the run nor the other profiles.
 */
class ProfilePurgeJobTest {
    private static final UUID FIRST = new UUID(0, 1);
    private static final UUID SECOND = new UUID(0, 2);
    private static final UUID THIRD = new UUID(0, 3);

    private final AccountLifecycle accounts = mock(AccountLifecycle.class);
    private final ProfilePurgeJob job = new ProfilePurgeJob(accounts);

    @Test
    void everyDueProfileIsPurgedOnItsOwnAndAFailureIsCounted() {
        when(accounts.findPurgeDue()).thenReturn(List.of(FIRST, SECOND, THIRD));
        when(accounts.purge(FIRST)).thenReturn(true);
        when(accounts.purge(SECOND)).thenThrow(new IllegalStateException("syn failure"));
        when(accounts.purge(THIRD)).thenReturn(false);

        assertThat(job.run()).isEqualTo(new ProfilePurgeJob.Result(3, 1, 1));
        verify(accounts).purge(THIRD);
    }

    @Test
    void aFailingSearchEndsTheRunWithoutPurging() {
        when(accounts.findPurgeDue()).thenThrow(new IllegalStateException("syn"));

        assertThat(job.run()).isEqualTo(new ProfilePurgeJob.Result(0, 0, 0));
    }
}
