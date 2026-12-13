/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies that the default routing and convenience methods of {@link UserNotificationCommand} delegate to the two
 * abstract delivery operations with the intended severity, channel and action.
 */
class UserNotificationCommandTest {

    private static final NotificationAction ACTION = NotificationAction.navigateUrl("Open", "/x");

    private final RecordingCommand command = new RecordingCommand();

    @Test
    void dispatchRejectsAMissingTarget() {
        assertThatThrownBy(() -> command.dispatch(null, NotificationSeverity.INFO, "t", "m", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("target must not be null.");
        assertThat(command.calls).isEmpty();
    }

    @Test
    void dispatchToASessionNotifiesOnlyThatChannel() {
        List<UserNotification> sent = command.dispatch(
                NotificationTarget.session("chan-1"), NotificationSeverity.WARNING, "title", "message", ACTION);

        assertThat(sent).hasSize(1);
        assertThat(sent.getFirst().severity()).isEqualTo(NotificationSeverity.WARNING);
        assertThat(command.calls).containsExactly("session:chan-1:WARNING:title:message:Open");
    }

    @Test
    void dispatchToAllAuthenticatedUsersBroadcasts() {
        List<UserNotification> sent = command.dispatch(
                NotificationTarget.allAuthenticatedUsers(), NotificationSeverity.ERROR, "title", "message", null);

        assertThat(sent).hasSize(2);
        assertThat(command.calls).containsExactly("all:ERROR:title:message:-");
    }

    @Test
    void conveniencesUseTheirSeverityAndPassTheActionThrough() {
        command.notifyInfo("c", "t", "m");
        command.notifyInfo("c", "t", "m", ACTION);
        command.notifySuccess("c", "t", "m");
        command.notifySuccess("c", "t", "m", ACTION);
        command.notifyWarning("c", "t", "m");
        command.notifyWarning("c", "t", "m", ACTION);
        command.notifyError("c", "t", "m");
        command.notifyError("c", "t", "m", ACTION);

        assertThat(command.calls).containsExactly(
                "session:c:INFO:t:m:-", "session:c:INFO:t:m:Open",
                "session:c:SUCCESS:t:m:-", "session:c:SUCCESS:t:m:Open",
                "session:c:WARNING:t:m:-", "session:c:WARNING:t:m:Open",
                "session:c:ERROR:t:m:-", "session:c:ERROR:t:m:Open");
    }

    /** Records every delivery as a compact string. */
    private static final class RecordingCommand implements UserNotificationCommand {
        private final List<String> calls = new ArrayList<>();

        @Override
        public UserNotification notifySession(String channelId, NotificationSeverity severity, String title,
                                              String message, NotificationAction action) {
            calls.add("session:" + channelId + ":" + severity + ":" + title + ":" + message + ":" + label(action));
            return new UserNotification(UUID.randomUUID(), severity, title, message, Instant.EPOCH, action);
        }

        @Override
        public List<UserNotification> notifyAllAuthenticated(NotificationSeverity severity, String title,
                                                             String message, NotificationAction action) {
            calls.add("all:" + severity + ":" + title + ":" + message + ":" + label(action));
            var one = new UserNotification(UUID.randomUUID(), severity, title, message, Instant.EPOCH, action);
            var two = new UserNotification(UUID.randomUUID(), severity, title, message, Instant.EPOCH, action);
            return List.of(one, two);
        }

        private static String label(NotificationAction action) {
            return action == null ? "-" : action.label();
        }
    }
}
