/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import de.paladinsinn.security.SyncStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SyncIndicatorTest {

    @Test
    void pageIndicatorShowsOnlyStatesThatNeedAttentionOnAFreshPage() {
        assertThat(SyncIndicator.forPage(null)).isEqualTo(SyncIndicator.NONE);
        assertThat(SyncIndicator.forPage(SyncStatus.IDLE)).isEqualTo(SyncIndicator.NONE);
        assertThat(SyncIndicator.forPage(SyncStatus.COMPLETED)).isEqualTo(SyncIndicator.NONE);
        assertThat(SyncIndicator.forPage(SyncStatus.RUNNING)).isEqualTo(SyncIndicator.RUNNING);
        assertThat(SyncIndicator.forPage(SyncStatus.FAILED)).isEqualTo(SyncIndicator.FAILED);
        assertThat(SyncIndicator.forPage(SyncStatus.REAUTH_REQUIRED)).isEqualTo(SyncIndicator.REAUTH_REQUIRED);
    }

    @Test
    void pageIndicatorShowsRestartAndCancellationOfTheDistributedSync() {
        assertThat(SyncIndicator.forPage(SyncStatus.INTERRUPTED)).isEqualTo(SyncIndicator.INTERRUPTED);
        assertThat(SyncIndicator.forPage(SyncStatus.CANCEL_REQUESTED)).isEqualTo(SyncIndicator.CANCELLING);
        assertThat(SyncIndicator.forPage(SyncStatus.CANCELLED)).isEqualTo(SyncIndicator.NONE);
        assertThat(SyncIndicator.forLiveChange(SyncStatus.CANCELLED)).isEqualTo(SyncIndicator.NONE);
    }

    @Test
    void liveIndicatorTurnsCompletionIntoReloadPrompt() {
        assertThat(SyncIndicator.forLiveChange(SyncStatus.COMPLETED)).isEqualTo(SyncIndicator.UPDATED);
        assertThat(SyncIndicator.forLiveChange(SyncStatus.RUNNING)).isEqualTo(SyncIndicator.RUNNING);
        assertThat(SyncIndicator.forLiveChange(SyncStatus.IDLE)).isEqualTo(SyncIndicator.NONE);
        assertThat(SyncIndicator.forLiveChange(null)).isEqualTo(SyncIndicator.NONE);
    }
}
