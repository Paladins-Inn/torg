/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.service;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import de.paladinsinn.torg.core.notifications.api.DeliveryPolicy;
import de.paladinsinn.torg.core.notifications.api.DiscordUserDestination;
import de.paladinsinn.torg.core.notifications.api.EmailDestination;
import de.paladinsinn.torg.core.notifications.api.NotificationRequest;
import de.paladinsinn.torg.core.notifications.api.NotificationRequested;
import de.paladinsinn.torg.core.notifications.api.TemplateModel;
import de.paladinsinn.torg.core.notifications.api.UserContact;
import de.paladinsinn.torg.core.notifications.api.UserContactResolver;
import de.paladinsinn.torg.core.notifications.api.UserNotificationRequested;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The central listener of the notifications to users (ADR-055): it asks the resolver of the application for the
 * destinations, keeps their order, and logs no address.
 */
class UserNotificationListenerTest {
    private static final String ADDRESS = "syn-user@example.org";
    private static final String DISCORD = "123456789012345678";
    private static final TemplateModel MODEL = new TemplateModel() {
    };

    private final Map<UUID, UserContact> contacts = new HashMap<>();
    private final List<Object> events = new ArrayList<>();
    private UserContactResolver resolver = profile -> Optional.ofNullable(contacts.get(profile));
    private ListAppender<ILoggingEvent> logs;
    private Logger logger;

    @BeforeEach
    void attachLogs() {
        logger = (Logger) LoggerFactory.getLogger(UserNotificationListener.class);
        logger.setLevel(Level.DEBUG);
        logs = new ListAppender<>();
        logs.start();
        logger.addAppender(logs);
    }

    @AfterEach
    void detachLogs() {
        logger.detachAppender(logs);
        logger.setLevel(null);
    }

    private UserNotificationListener listener() {
        return new UserNotificationListener(profile -> resolver.contactOf(profile), events::add, Locale.GERMAN);
    }

    private static UserNotificationRequested request(final UUID profile) {
        return new UserNotificationRequested(profile, "dcis", "syn-template", MODEL, "syn:1");
    }

    private List<String> messages() {
        return logs.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
    }

    @Test
    void theDestinationsKeepTheOrderOfTheResolver() {
        UUID profile = UUID.randomUUID();
        contacts.put(profile, new UserContact(Locale.FRENCH, List.of(EmailDestination.of(ADDRESS),
                new DiscordUserDestination(DISCORD))));

        listener().onUserNotificationRequested(request(profile));

        assertThat(events).singleElement().satisfies(event -> {
            NotificationRequest sent = ((NotificationRequested) event).request();
            assertThat(sent.tenant()).isEqualTo("dcis");
            assertThat(sent.templateId()).isEqualTo("syn-template");
            assertThat(sent.model()).isSameAs(MODEL);
            assertThat(sent.recipient().locale()).isEqualTo(Locale.FRENCH);
            assertThat(sent.recipient().policy()).isEqualTo(DeliveryPolicy.IN_ORDER);
            assertThat(sent.recipient().destinations()).containsExactly(EmailDestination.of(ADDRESS),
                    new DiscordUserDestination(DISCORD));
        });
        assertThat(messages()).anySatisfy(message -> assertThat(message).contains("Notification requested"))
                .noneSatisfy(message -> assertThat(message).contains(ADDRESS))
                .noneSatisfy(message -> assertThat(message).contains(DISCORD));
    }

    @Test
    void aContactWithoutLanguageGetsTheDefaultLanguage() {
        UUID profile = UUID.randomUUID();
        contacts.put(profile, new UserContact(null, List.of(new DiscordUserDestination(DISCORD))));

        listener().onUserNotificationRequested(request(profile));

        assertThat(((NotificationRequested) events.getFirst()).request().recipient().locale())
                .isEqualTo(Locale.GERMAN);
    }

    @Test
    void anUnknownProfileAndAProfileWithoutAddressGetNothing() {
        UUID withoutAddress = UUID.randomUUID();
        contacts.put(withoutAddress, new UserContact(null, null));

        listener().onUserNotificationRequested(request(UUID.randomUUID()));
        listener().onUserNotificationRequested(request(withoutAddress));

        assertThat(events).isEmpty();
        assertThat(messages()).anySatisfy(message -> assertThat(message).contains("unknown or inactive profile"))
                .anySatisfy(message -> assertThat(message).contains("without a usable address")
                        .contains(withoutAddress.toString()).contains("syn:1"));
    }

    @Test
    void aFailureStaysInTheListenerAndLogsOnlyItsClass() {
        resolver = profile -> {
            throw new IllegalStateException(ADDRESS);
        };

        listener().onUserNotificationRequested(request(UUID.randomUUID()));

        assertThat(events).isEmpty();
        assertThat(messages()).anySatisfy(message -> assertThat(message).contains("failed")
                        .contains("IllegalStateException"))
                .noneSatisfy(message -> assertThat(message).contains(ADDRESS));
    }

    @Test
    void theRequestAndTheContactAreValidatedAndShowNoAddress() {
        assertThatThrownBy(() -> new UserNotificationRequested(null, "t", "x", MODEL, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new UserNotificationRequested(UUID.randomUUID(), " ", "x", MODEL, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new UserNotificationRequested(UUID.randomUUID(), "t", " ", MODEL, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new UserNotificationRequested(UUID.randomUUID(), "t", "x", null, null))
                .isInstanceOf(NullPointerException.class);
        UserContact contact = new UserContact(Locale.ENGLISH, List.of(EmailDestination.of(ADDRESS)));
        assertThat(contact.toString()).doesNotContain(ADDRESS).contains("destinations=1");
        assertThat(new UserContact(null, null).destinations()).isEmpty();
    }
}
