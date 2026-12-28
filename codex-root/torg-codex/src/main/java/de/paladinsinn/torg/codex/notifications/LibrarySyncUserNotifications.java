/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.notifications;

import de.paladinsinn.security.LibrarySyncFailedForProfile;
import de.paladinsinn.torg.core.notifications.api.NotificationLink;
import de.paladinsinn.torg.core.notifications.api.UserNotificationRequested;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.util.StringUtils;

/**
 * Tells a user profile about a failed background library sync by its preferred notification channel (ADR-023,
 * ADR-055). Of the in-app notifications of the sessions (ADR-024), only the end of a run without the library concerns
 * the user after the session: the user may have left before the run ended. The progress, the success, and the cancel
 * stay in-app only; a DriveThruRPG sign-in without a user profile never gets an email or a Discord message.
 *
 * <p>The listener decides who gets which notification, never how: it publishes one {@link UserNotificationRequested}
 * with the id of the profile. The central listener of {@code torg-notifications} resolves the destinations in the
 * order of the preferred notification channel ({@link CodexProfileContacts}).</p>
 *
 * @author klenkes74
 * @since 3.2.0
 */
@Slf4j
@RequiredArgsConstructor
public class LibrarySyncUserNotifications {
    private static final String REFERENCE = "library-sync:";
    private static final String SIGN_IN_PATH = "/login";

    @NonNull
    private final ApplicationEventPublisher publisher;
    @NonNull
    private final CodexUserNotificationProperties properties;

    /**
     * @param event the failed library sync of a user profile.
     */
    @EventListener
    public void onLibrarySyncFailed(final LibrarySyncFailedForProfile event) {
        publisher.publishEvent(new UserNotificationRequested(event.profileId(), properties.getTenant(),
                LibrarySyncTemplates.FAILED, new LibrarySyncTemplates.Failed(event.reauthRequired(), signIn()),
                REFERENCE + event.runId()));
        log.debug("Notification of a user requested. template={} run={}", LibrarySyncTemplates.FAILED, event.runId());
    }

    private NotificationLink signIn() {
        String base = properties.getBaseUrl();
        if (base == null || base.isBlank()) {
            return null;
        }
        return new NotificationLink(StringUtils.trimTrailingCharacter(base.strip(), '/') + SIGN_IN_PATH);
    }
}
