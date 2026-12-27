/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.notifications;

import de.paladinsinn.security.LibrarySyncFailedForProfile;
import de.paladinsinn.torg.core.notifications.api.UserNotificationRequested;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A failed library sync of a user profile becomes one request to notify the profile (ADR-055); the listener names the
 * profile only and decides nothing about the channel.
 */
class LibrarySyncUserNotificationsTest {
    private final List<Object> events = new ArrayList<>();
    private final CodexUserNotificationProperties properties = new CodexUserNotificationProperties();

    private UserNotificationRequested request(final LibrarySyncFailedForProfile failure) {
        events.clear();
        new LibrarySyncUserNotifications(events::add, properties).onLibrarySyncFailed(failure);
        assertThat(events).singleElement().isInstanceOf(UserNotificationRequested.class);
        return (UserNotificationRequested) events.getFirst();
    }

    @Test
    void theFailureNamesTheProfileTheTemplateAndTheRun() {
        UUID profile = UUID.randomUUID();
        UUID run = UUID.randomUUID();
        properties.setBaseUrl("https://codex.example.org//");

        UserNotificationRequested request = request(new LibrarySyncFailedForProfile(profile, run, true));

        assertThat(request.profileId()).isEqualTo(profile);
        assertThat(request.tenant()).isEqualTo("codex");
        assertThat(request.templateId()).isEqualTo(LibrarySyncTemplates.FAILED);
        assertThat(request.reference()).isEqualTo("library-sync:" + run);
        LibrarySyncTemplates.Failed model = (LibrarySyncTemplates.Failed) request.model();
        assertThat(model.reauthRequired()).isTrue();
        assertThat(model.link().url()).isEqualTo("https://codex.example.org/login");
    }

    @Test
    void withoutABaseUrlTheMessageHasNoLink() {
        properties.setBaseUrl(" ");
        assertThat(((LibrarySyncTemplates.Failed) request(new LibrarySyncFailedForProfile(UUID.randomUUID(),
                UUID.randomUUID(), false)).model()).link()).isNull();
        properties.setBaseUrl(null);
        LibrarySyncTemplates.Failed model = (LibrarySyncTemplates.Failed) request(new LibrarySyncFailedForProfile(
                UUID.randomUUID(), UUID.randomUUID(), false)).model();
        assertThat(model.link()).isNull();
        assertThat(model.reauthRequired()).isFalse();
    }
}
