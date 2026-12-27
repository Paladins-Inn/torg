/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.service;

import de.paladinsinn.torg.core.notifications.api.NotificationRequest;
import de.paladinsinn.torg.core.notifications.api.NotificationRequested;
import de.paladinsinn.torg.core.notifications.api.Recipient;
import de.paladinsinn.torg.core.notifications.api.UserContact;
import de.paladinsinn.torg.core.notifications.api.UserContactResolver;
import de.paladinsinn.torg.core.notifications.api.UserNotificationRequested;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;

import java.util.Locale;
import java.util.Optional;

/**
 * The central listener of the notifications to users (ADR-055): the only code that turns a user profile into
 * destinations. The business code publishes {@link UserNotificationRequested} with the id of the profile; this listener
 * asks the {@link UserContactResolver} of the application for the destinations of the profile in the order of its
 * preferred notification channel and publishes a {@link NotificationRequested} with the policy
 * {@link de.paladinsinn.torg.core.notifications.api.DeliveryPolicy#IN_ORDER}: the preferred channel first, the other one
 * only after a failure.
 *
 * <p>The listener runs synchronously, in the transaction of the publisher; the notification service starts the
 * delivery only after the commit. A failure never reaches the publisher: the listener logs the class of the failure and
 * goes on. An unknown or inactive profile and a profile without a usable address get nothing. The logs name the
 * profile id, the template, and the reference, never an address or a Discord id (ADR-022).</p>
 */
@Slf4j
@RequiredArgsConstructor
public class UserNotificationListener {
    @NonNull
    private final UserContactResolver contacts;
    @NonNull
    private final ApplicationEventPublisher publisher;
    /** The language of a user without a language of their own. */
    @NonNull
    private final Locale defaultLocale;

    /**
     * @param event the request to notify a user.
     */
    @EventListener
    public void onUserNotificationRequested(final UserNotificationRequested event) {
        try {
            Optional<UserContact> contact = contacts.contactOf(event.profileId());
            if (contact.isEmpty()) {
                log.info("No notification for an unknown or inactive profile. profile={} template={} reference={}",
                        event.profileId(), event.templateId(), event.reference());
                return;
            }
            if (contact.get().destinations().isEmpty()) {
                log.info("No notification for a profile without a usable address. profile={} template={} "
                        + "reference={}", event.profileId(), event.templateId(), event.reference());
                return;
            }
            Locale locale = contact.get().locale() == null ? defaultLocale : contact.get().locale();
            NotificationRequest request = NotificationRequest.of(event.tenant(), event.templateId(), event.model(),
                    Recipient.inOrder(locale, contact.get().destinations()));
            publisher.publishEvent(new NotificationRequested(request));
            log.debug("Notification requested. notificationId={} profile={} template={} reference={} destinations={}",
                    request.id(), event.profileId(), event.templateId(), event.reference(),
                    contact.get().destinations().size());
        } catch (RuntimeException failure) {
            // Only the class: the message may contain data of the recipient. The publisher stays intact.
            log.warn("Notification of a user failed. profile={} template={} reference={} failure={}",
                    event.profileId(), event.templateId(), event.reference(), failure.getClass().getName());
        }
    }
}
