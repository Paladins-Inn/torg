/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.notifications;

import de.paladinsinn.security.LibrarySyncFailedForProfile;
import de.paladinsinn.torg.core.notifications.api.UserNotificationRequested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * The sign-in link of a failed library sync is built from the configured base URL, which may end in any number of
 * slashes; stripping them MUST NOT take time that grows with their number.
 */
class LibrarySyncUserNotificationsLinkTest {
    private final List<Object> events = new ArrayList<>();
    private final CodexUserNotificationProperties properties = new CodexUserNotificationProperties();

    private String linkFor(final String baseUrl) {
        properties.setBaseUrl(baseUrl);
        events.clear();
        new LibrarySyncUserNotifications(events::add, properties).onLibrarySyncFailed(
                new LibrarySyncFailedForProfile(UUID.randomUUID(), UUID.randomUUID(), false));
        assertThat(events).singleElement().isInstanceOf(UserNotificationRequested.class);
        return ((LibrarySyncTemplates.Failed) ((UserNotificationRequested) events.getFirst()).model()).link().url();
    }

    @Test
    void everyTrailingSlashOfTheBaseUrlIsRemoved() {
        assertThat(linkFor("https://codex.example.org///")).isEqualTo("https://codex.example.org/login");
        assertThat(linkFor(" https://codex.example.org/ ")).isEqualTo("https://codex.example.org/login");
        assertThat(linkFor("https://codex.example.org/app")).isEqualTo("https://codex.example.org/app/login");
    }

    @Test
    void aBaseUrlWithManyTrailingSlashesIsStrippedInLinearTime() {
        // Many slashes that no end of the text follows: the worst case of the former pattern "/+$".
        String base = "https://codex.example.org" + "/".repeat(100_000) + "x";

        assertTimeoutPreemptively(Duration.ofSeconds(5), () ->
                assertThat(linkFor(base)).isEqualTo(base + "/login"));
    }
}
