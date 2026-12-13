/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Verifies the factories of {@link NotificationTarget}. */
class NotificationTargetTest {

    @Test
    void sessionTargetsAddressExactlyOneChannel() {
        NotificationTarget target = NotificationTarget.session("chan-7");

        assertThat(target).isInstanceOf(NotificationTarget.SessionChannel.class);
        assertThat(((NotificationTarget.SessionChannel) target).channelId()).isEqualTo("chan-7");
        assertThat(target).isEqualTo(new NotificationTarget.SessionChannel("chan-7"));
    }

    @Test
    void broadcastTargetIsTheSharedInstance() {
        assertThat(NotificationTarget.allAuthenticatedUsers()).isSameAs(NotificationTarget.ALL_AUTHENTICATED)
                .isInstanceOf(NotificationTarget.AllAuthenticatedUsers.class);
    }
}
