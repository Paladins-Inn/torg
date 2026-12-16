/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.operations;

import de.paladinsinn.torg.codex.application.port.out.EditorialAccountLifecyclePort;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.boot.DefaultApplicationArguments;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Argument checks of the editorial account jobs: the account jobs need exactly one target account that exists,
 * and the purge job refuses a target account.
 */
class EditorialAccountJobsTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final UUID ACCOUNT = UUID.fromString("7d4b6c1e-2f3a-4b5c-8d9e-0f1a2b3c4d5e");

    private final EditorialAccountLifecyclePort accounts = mock(EditorialAccountLifecyclePort.class);
    private final EditorialAccountJobs jobs = new EditorialAccountJobs(accounts,
            new StaticListableBeanFactory(Map.of("clock", Clock.fixed(NOW, ZoneOffset.UTC)))
                    .getBeanProvider(Clock.class));

    @Test
    void purgeRefusesATargetAccount() {
        assertThatThrownBy(() -> jobs.purge().execute(args("--torg.codex.job.account=" + ACCOUNT)))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(accounts);
    }

    @Test
    void purgeUsesTheConfiguredClock() {
        when(accounts.purge(NOW)).thenReturn(3);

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
        when(accounts.setHold(ACCOUNT, true)).thenReturn(0);

        assertThatThrownBy(() -> jobs.hold().execute(args("--torg.codex.job.account=" + ACCOUNT)))
                .isInstanceOf(IllegalArgumentException.class);
        verify(accounts).setHold(ACCOUNT, true);
    }

    @Test
    void closeChangesExactlyTheTargetAccount() {
        when(accounts.close(ACCOUNT, NOW)).thenReturn(1);

        assertThat(jobs.close().execute(args("--torg.codex.job.account=" + ACCOUNT))).isEqualTo(1);
    }

    private static DefaultApplicationArguments args(final String... args) {
        return new DefaultApplicationArguments(args);
    }
}
