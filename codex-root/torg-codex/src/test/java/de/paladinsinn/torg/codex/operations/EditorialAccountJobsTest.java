/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.operations;

import de.paladinsinn.torg.codex.application.port.out.FormerIdentityPort;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.boot.DefaultApplicationArguments;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.inOrder;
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
    private final FormerIdentityPort identities = mock(FormerIdentityPort.class);
    /** An application context without a clock: the job uses the clock of the system. */
    private final ObjectProvider<Clock> noClock = new StaticListableBeanFactory().getBeanProvider(Clock.class);
    private final EditorialAccountJobs jobs = new EditorialAccountJobs(accounts);

    @Test
    void purgeRefusesATargetAccount() {
        assertThatThrownBy(() -> jobs.purge(identities, noClock)
                .execute(args("--torg.codex.job.account=" + ACCOUNT)))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(accounts, identities);
    }

    @Test
    void purgeReturnsTheNumberOfPurgedProfiles() {
        when(accounts.purge()).thenReturn(3);

        assertThat(jobs.purge(identities, noClock).execute(args())).isEqualTo(3);
    }

    @Test
    void purgeDeletesTheFormerIdentitiesOfEarlierPurgesAfterTheProfiles() {
        Instant now = Instant.parse("2030-01-31T10:00:00Z");
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        beans.addBean("clock", Clock.fixed(now, ZoneOffset.UTC));
        when(accounts.purge()).thenReturn(1);
        when(identities.deleteExpired(now)).thenReturn(5);

        assertThat(jobs.purge(identities, beans.getBeanProvider(Clock.class)).execute(args()))
                .as("the job counts the profiles").isEqualTo(1);

        InOrder order = inOrder(accounts, identities);
        order.verify(accounts).purge();
        order.verify(identities).deleteExpired(now);
    }

    @Test
    void theHookDeletesTheFormerIdentityOfTheProfile() {
        when(identities.delete(ACCOUNT)).thenReturn(1);

        new FormerIdentityPurgeHook(identities).beforePurge(ACCOUNT);

        verify(identities).delete(ACCOUNT);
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
