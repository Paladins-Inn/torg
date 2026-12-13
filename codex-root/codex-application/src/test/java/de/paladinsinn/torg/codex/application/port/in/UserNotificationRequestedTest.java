/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Verifies the factories of {@link UserNotificationRequested}. */
class UserNotificationRequestedTest {

    private static final NotificationAction ACTION = NotificationAction.reloadCurrentPage("Reload");

    @Test
    void sessionFactoriesTargetTheChannelWithTheirSeverity() {
        assertSession(UserNotificationRequested.info("c", "t", "m"), NotificationSeverity.INFO, null);
        assertSession(UserNotificationRequested.success("c", "t", "m", ACTION), NotificationSeverity.SUCCESS, ACTION);
        assertSession(UserNotificationRequested.warning("c", "t", "m", ACTION), NotificationSeverity.WARNING, ACTION);
        assertSession(UserNotificationRequested.error("c", "t", "m", ACTION), NotificationSeverity.ERROR, ACTION);
    }

    @Test
    void broadcastFactoriesTargetAllAuthenticatedUsers() {
        var info = UserNotificationRequested.broadcastInfo("t", "m");
        var warning = UserNotificationRequested.broadcastWarning("t", "m");

        assertThat(info.target()).isSameAs(NotificationTarget.ALL_AUTHENTICATED);
        assertThat(info.severity()).isEqualTo(NotificationSeverity.INFO);
        assertThat(info.action()).isNull();
        assertThat(warning.target()).isSameAs(NotificationTarget.ALL_AUTHENTICATED);
        assertThat(warning.severity()).isEqualTo(NotificationSeverity.WARNING);
    }

    private static void assertSession(UserNotificationRequested event, NotificationSeverity severity,
                                      NotificationAction action) {
        assertThat(event.target()).isEqualTo(new NotificationTarget.SessionChannel("c"));
        assertThat(event.severity()).isEqualTo(severity);
        assertThat(event.title()).isEqualTo("t");
        assertThat(event.message()).isEqualTo("m");
        assertThat(event.action()).isEqualTo(action);
    }
}
