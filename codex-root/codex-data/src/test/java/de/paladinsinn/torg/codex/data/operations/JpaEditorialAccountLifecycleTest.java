/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.operations;

import de.paladinsinn.torg.codex.data.repository.editorial.EditorialIdentityRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifies that {@link JpaEditorialAccountLifecycle} hands the retention rules to the repository: a closed account
 * is purged three years after the closing, a hold is passed on, and the purge uses the given time.
 */
class JpaEditorialAccountLifecycleTest {

    private final EditorialIdentityRepository identities = mock(EditorialIdentityRepository.class);
    private final JpaEditorialAccountLifecycle lifecycle = new JpaEditorialAccountLifecycle(identities);

    @Test
    void closingSetsThePurgeDeadlineThreeYearsAfterTheClosing() {
        UUID account = UUID.randomUUID();
        Instant now = Instant.parse("2026-02-28T10:15:30Z");
        when(identities.close(account, now, Instant.parse("2029-02-28T10:15:30Z"))).thenReturn(1);

        assertThat(lifecycle.close(account, now)).isEqualTo(1);
        verify(identities).close(account, now, Instant.parse("2029-02-28T10:15:30Z"));
    }

    @Test
    void holdIsPassedToTheRepository() {
        UUID account = UUID.randomUUID();
        when(identities.setHold(account, true)).thenReturn(1);

        assertThat(lifecycle.setHold(account, true)).isEqualTo(1);
        assertThat(lifecycle.setHold(account, false)).isZero();
        verify(identities).setHold(account, false);
    }

    @Test
    void purgeReturnsTheNumberOfRemovedAccounts() {
        Instant now = Instant.parse("2030-01-01T00:00:00Z");
        when(identities.purge(now)).thenReturn(4);

        assertThat(lifecycle.purge(now)).isEqualTo(4);
    }
}
