/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.service;

import de.paladinsinn.torg.core.notifications.api.BodyType;
import de.paladinsinn.torg.core.notifications.api.ChannelOptions;
import de.paladinsinn.torg.core.notifications.api.Delivered;
import de.paladinsinn.torg.core.notifications.api.DeliveryPolicy;
import de.paladinsinn.torg.core.notifications.api.DeliveryResult;
import de.paladinsinn.torg.core.notifications.api.Destination;
import de.paladinsinn.torg.core.notifications.api.DiscordUserDestination;
import de.paladinsinn.torg.core.notifications.api.EmailDestination;
import de.paladinsinn.torg.core.notifications.api.NotificationChannel;
import de.paladinsinn.torg.core.notifications.api.NotificationRequest;
import de.paladinsinn.torg.core.notifications.api.OutputFormat;
import de.paladinsinn.torg.core.notifications.api.Recipient;
import de.paladinsinn.torg.core.notifications.api.Rejected;
import de.paladinsinn.torg.core.notifications.api.RenderedBody;
import de.paladinsinn.torg.core.notifications.api.RenderedNotification;
import de.paladinsinn.torg.core.notifications.api.SenderProfile;
import de.paladinsinn.torg.core.notifications.api.TemplateModel;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The delivery policy {@link DeliveryPolicy#IN_ORDER} (ADR-055): the destinations in their given order, so the email
 * may come before the Discord direct message, and the first delivery ends the notification.
 */
class InOrderDeliveryTest {
    private static final Instant NOW = Instant.parse("2026-12-27T10:00:00Z");
    private static final Locale EN = Locale.forLanguageTag("en-GB");
    private static final EmailDestination EMAIL = EmailDestination.of("operative@example.org");
    private static final DiscordUserDestination DM = new DiscordUserDestination("100000000000000001");
    private static final SenderProfile SENDER =
            new SenderProfile("faction-a", "Faction A", null, null, null, null, null, null, null, null);
    private static final TemplateModel MODEL = new TemplateModel() {
    };

    private final List<Destination> delivered = new ArrayList<>();
    private final FakeChannel mail = new FakeChannel(OutputFormat.EMAIL, EmailDestination.class);
    private final FakeChannel discord = new FakeChannel(OutputFormat.DISCORD, DiscordUserDestination.class);

    private NotificationService service() {
        return new NotificationService(List.of(mail, discord), (id, locale, model, format, sender) ->
                new RenderedNotification(format, locale, "Subject", List.of(new RenderedBody(BodyType.PLAIN_TEXT,
                        "x"))), tenant -> Optional.of(SENDER), new RecordingScheduler(),
                Clock.fixed(NOW, ZoneOffset.UTC), new DeliverySettings(1, Duration.ofSeconds(1), 2.0,
                Duration.ofSeconds(2)), event -> { }, List.of());
    }

    private static NotificationRequest inOrder(final Destination... destinations) {
        return NotificationRequest.of("faction-a", "welcome", MODEL, Recipient.inOrder(EN, List.of(destinations)));
    }

    @Test
    void theRecipientKeepsThePolicy() {
        assertThat(Recipient.inOrder(EN, List.of(EMAIL, DM)).policy()).isEqualTo(DeliveryPolicy.IN_ORDER);
        assertThat(Recipient.inOrder(EN, List.of(EMAIL, DM)).destinations()).containsExactly(EMAIL, DM);
    }

    @Test
    void theEmailComesFirstWhenItIsFirstAndADeliveryEndsTheNotification() {
        service().send(inOrder(EMAIL, DM));

        assertThat(delivered).containsExactly(EMAIL);
    }

    @Test
    void aFailureOfTheFirstDestinationFallsBackToTheNext() {
        mail.results.add(new Rejected("smtp-550"));

        service().send(inOrder(EMAIL, DM));

        assertThat(delivered).containsExactly(EMAIL, DM);
    }

    private final class FakeChannel implements NotificationChannel {
        private final OutputFormat format;
        private final Class<? extends Destination> type;
        private final Deque<DeliveryResult> results = new ArrayDeque<>();

        private FakeChannel(final OutputFormat format, final Class<? extends Destination> type) {
            this.format = format;
            this.type = type;
        }

        @Override
        public String name() {
            return format.name();
        }

        @Override
        public OutputFormat format() {
            return format;
        }

        @Override
        public boolean accepts(final Destination destination) {
            return type.isInstance(destination);
        }

        @Override
        public DeliveryResult deliver(final RenderedNotification content, final Destination destination,
                                      final SenderProfile sender, final List<ChannelOptions> options) {
            delivered.add(destination);
            return results.isEmpty() ? new Delivered() : results.poll();
        }
    }
}
