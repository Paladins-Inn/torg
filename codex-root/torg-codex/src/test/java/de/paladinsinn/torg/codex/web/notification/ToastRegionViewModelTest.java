/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.notification;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link ToastRegionViewModel} turns a missing toast list into an empty list and a missing indicator into
 * {@link SyncIndicator#NONE} (ADR-024).
 */
class ToastRegionViewModelTest {

    @Test
    void missingToastsAndIndicatorBecomeEmptyDefaults() {
        ToastRegionViewModel region = new ToastRegionViewModel(null, "/notifications/stream", "/notifications/ack",
                null);

        assertThat(region.initialToasts()).isEmpty();
        assertThat(region.syncIndicator()).isEqualTo(SyncIndicator.NONE);
        assertThat(region.streamEndpoint()).isEqualTo("/notifications/stream");
        assertThat(region.ackEndpoint()).isEqualTo("/notifications/ack");
    }
}
