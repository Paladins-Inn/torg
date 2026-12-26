/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.operations;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Argument checks of the editorial account jobs, which act on the user profiles of torg-security (ADR-064): the account
 * jobs need exactly one target profile that exists, and the purge job refuses a target profile.
 */
class EditorialAccountJobsTest {

    private static final UUID ACCOUNT = UUID.fromString("7d4b6c1e-2f3a-4b5c-8d9e-0f1a2b3c4d5e");

    private final AccountLifecycle accounts = mock(AccountLifecycle.class);
    private final EditorialAccountJobs jobs = new EditorialAccountJobs(accounts);

    @Test
    void purgeRefusesATargetAccount() {
        assertThatThrownBy(() -> jobs.purge().execute(args("--torg.codex.job.account=" + ACCOUNT)))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(accounts);
    }

    @Test
    void purgeReturnsTheNumberOfPurgedProfiles() {
        when(accounts.purge()).thenReturn(3);

        assertThat(jobs.purge().execute(args())).isEqualTo(3);
    }

    @Test
    void accountJobsNeedExactlyOneTargetAccount() {
        assertThatThrownBy(() -> jobs.hold().execute(args()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> jobs.release().execute(args(
                "--torg.codex.job.account=" + ACCOUNT, "--torg.codex.job.account=" + UUID.randomUUID())))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(accounts);
    }

    @Test
    void unknownTargetAccountFailsTheJob() {
        when(accounts.setRetentionHold(ACCOUNT, true)).thenReturn(false);

        assertThatThrownBy(() -> jobs.hold().execute(args("--torg.codex.job.account=" + ACCOUNT)))
                .isInstanceOf(IllegalArgumentException.class);
        verify(accounts).setRetentionHold(ACCOUNT, true);
    }

    @Test
    void holdAndReleaseChangeTheRetentionHold() {
        when(accounts.setRetentionHold(ACCOUNT, true)).thenReturn(true);
        when(accounts.setRetentionHold(ACCOUNT, false)).thenReturn(true);

        assertThat(jobs.hold().execute(args("--torg.codex.job.account=" + ACCOUNT))).isEqualTo(1);
        assertThat(jobs.release().execute(args("--torg.codex.job.account=" + ACCOUNT))).isEqualTo(1);
    }

    @Test
    void closeChangesExactlyTheTargetAccount() {
        when(accounts.close(ACCOUNT)).thenReturn(true);

        assertThat(jobs.close().execute(args("--torg.codex.job.account=" + ACCOUNT))).isEqualTo(1);
    }

    private static DefaultApplicationArguments args(final String... args) {
        return new DefaultApplicationArguments(args);
    }
}
