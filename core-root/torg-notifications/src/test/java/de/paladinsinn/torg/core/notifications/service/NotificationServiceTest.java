/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.service;

import de.paladinsinn.torg.core.notifications.api.BodyType;
import de.paladinsinn.torg.core.notifications.api.ChannelOptions;
import de.paladinsinn.torg.core.notifications.api.Delivered;
import de.paladinsinn.torg.core.notifications.api.DeliveryResult;
import de.paladinsinn.torg.core.notifications.api.Destination;
import de.paladinsinn.torg.core.notifications.api.DiscordChannelDestination;
import de.paladinsinn.torg.core.notifications.api.DiscordUserDestination;
import de.paladinsinn.torg.core.notifications.api.EmailDestination;
import de.paladinsinn.torg.core.notifications.api.NotificationChannel;
import de.paladinsinn.torg.core.notifications.api.NotificationObserver;
import de.paladinsinn.torg.core.notifications.api.NotificationOutcome;
import de.paladinsinn.torg.core.notifications.api.NotificationOutcome.Outcome;
import de.paladinsinn.torg.core.notifications.api.NotificationRequest;
import de.paladinsinn.torg.core.notifications.api.NotificationRequested;
import de.paladinsinn.torg.core.notifications.api.OutputFormat;
import de.paladinsinn.torg.core.notifications.api.Recipient;
import de.paladinsinn.torg.core.notifications.api.Rejected;
import de.paladinsinn.torg.core.notifications.api.RenderedBody;
import de.paladinsinn.torg.core.notifications.api.RenderedNotification;
import de.paladinsinn.torg.core.notifications.api.RetryLater;
import de.paladinsinn.torg.core.notifications.api.SenderProfile;
import de.paladinsinn.torg.core.notifications.api.SenderProfiles;
import de.paladinsinn.torg.core.notifications.api.TemplateModel;
import de.paladinsinn.torg.core.notifications.api.TemplateRenderer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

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
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/** The asynchronous delivery with policy, retry, and outcomes. Only synthetic data. */
class NotificationServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-21T10:00:00Z");
    private static final Locale EN = Locale.forLanguageTag("en-GB");
    private static final EmailDestination EMAIL = EmailDestination.of("operative@example.org");
    private static final DiscordUserDestination DM = new DiscordUserDestination("100000000000000001");
    private static final DiscordChannelDestination CHANNEL =
            new DiscordChannelDestination("200000000000000002", "300000000000000003");
    private static final SenderProfile SENDER =
            new SenderProfile("faction-a", "Faction A", null, null, null, null, null, null, null, null);
    private static final TemplateModel MODEL = new TemplateModel() {
    };

    private final RecordingScheduler scheduler = new RecordingScheduler();
    private final List<Object> events = new ArrayList<>();
    private final List<NotificationOutcome> observed = new ArrayList<>();
    private final AtomicInteger renders = new AtomicInteger();
    private final FakeChannel mail = new FakeChannel("mail", OutputFormat.EMAIL, EmailDestination.class);
    private final FakeChannel discord = new FakeChannel("discord", OutputFormat.DISCORD, DiscordUserDestination.class);
    private TemplateRenderer renderer = (templateId, locale, model, format, sender) -> {
        renders.incrementAndGet();
        return new RenderedNotification(format, locale, "Subject", List.of(new RenderedBody(BodyType.PLAIN_TEXT, "x")));
    };
    private SenderProfiles profiles = tenant -> "faction-a".equals(tenant) ? Optional.of(SENDER) : Optional.empty();

    @AfterEach
    void clearTransaction() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private NotificationService service(int maxAttempts, NotificationObserver... observers) {
        ApplicationEventPublisher publisher = events::add;
        return new NotificationService(List.of(mail, discord), (id, locale, model, format, sender) ->
                renderer.render(id, locale, model, format, sender), tenant -> profiles.find(tenant), scheduler,
                Clock.fixed(NOW, ZoneOffset.UTC), new DeliverySettings(maxAttempts, Duration.ofSeconds(2), 2.0,
                Duration.ofSeconds(5)), publisher, List.of(observers));
    }

    private static NotificationRequest person(Destination... destinations) {
        return NotificationRequest.of("faction-a", "welcome", MODEL, Recipient.person(EN, destinations));
    }

    @Test
    void theDirectMessageComesFirstAndAPermanentFailureFallsBackToTheEmail() {
        discord.results.add(new Rejected("discord-50007"));
        var service = service(3, observed::add);

        var receipt = service.send(person(EMAIL, DM));

        assertThat(discord.delivered).containsExactly(DM);
        assertThat(mail.delivered).containsExactly(EMAIL);
        assertThat(observed).extracting(NotificationOutcome::channel, NotificationOutcome::outcome,
                NotificationOutcome::reasonCode).containsExactly(
                org.assertj.core.groups.Tuple.tuple("discord", Outcome.REJECTED, "discord-50007"),
                org.assertj.core.groups.Tuple.tuple("mail", Outcome.DELIVERED, "ok"));
        assertThat(observed).allMatch(outcome -> outcome.notificationId().equals(receipt.notificationId()));
        assertThat(events).containsExactlyElementsOf(observed);
        assertThat(scheduler.starts).containsExactly(NOW);
    }

    @Test
    void aDeliveredDirectMessageEndsTheDelivery() {
        service(3).send(person(EMAIL, DM));

        assertThat(discord.delivered).containsExactly(DM);
        assertThat(mail.delivered).isEmpty();
    }

    @Test
    void aGroupGetsTheNotificationOnEveryDestinationAndRendersEachFormatOnce() {
        var second = EmailDestination.of("second@example.org");
        service(3).send(NotificationRequest.of("faction-a", "welcome", MODEL, Recipient.group(EN, EMAIL, DM, second)));

        assertThat(mail.delivered).containsExactly(EMAIL, second);
        assertThat(discord.delivered).containsExactly(DM);
        assertThat(renders).hasValue(2);
    }

    @Test
    void aDestinationWithoutChannelIsReportedAndSkipped() {
        service(3).onNotificationRequested(new NotificationRequested(person(CHANNEL, EMAIL)));

        assertThat(events).extracting(event -> ((NotificationOutcome) event).outcome())
                .containsExactly(Outcome.UNSUPPORTED, Outcome.DELIVERED);
        assertThat(mail.delivered).containsExactly(EMAIL);
    }

    @Test
    void anUnknownTenantFails() {
        service(3).send(NotificationRequest.of("unknown", "welcome", MODEL, Recipient.person(EN, EMAIL)));

        assertThat(events).singleElement().satisfies(event -> {
            var outcome = (NotificationOutcome) event;
            assertThat(outcome.outcome()).isEqualTo(Outcome.FAILED);
            assertThat(outcome.reasonCode()).isEqualTo("unknown-tenant");
        });
        assertThat(mail.delivered).isEmpty();
    }

    @Test
    void aTemplateErrorStopsTheNotification() {
        renderer = (templateId, locale, model, format, sender) -> {
            throw new IllegalArgumentException("unknown template");
        };
        service(3).send(person(DM, EMAIL));

        assertThat(events).singleElement().extracting(event -> ((NotificationOutcome) event).reasonCode())
                .isEqualTo("template-error");
        assertThat(discord.delivered).isEmpty();
        assertThat(mail.delivered).isEmpty();
    }

    @Test
    void temporaryFailuresAreRetriedWithBackoffOrTheWaitOfTheChannel() {
        mail.results.add(new RetryLater(Duration.ZERO, "smtp-4xx"));
        mail.results.add(new RetryLater(Duration.ofSeconds(30), "smtp-4xx"));
        service(3, observed::add).send(person(EMAIL));

        assertThat(mail.delivered).hasSize(3);
        assertThat(scheduler.starts).containsExactly(NOW, NOW.plusSeconds(2), NOW.plusSeconds(30));
        assertThat(observed).singleElement().satisfies(outcome -> {
            assertThat(outcome.outcome()).isEqualTo(Outcome.DELIVERED);
            assertThat(outcome.attempts()).isEqualTo(3);
        });
    }

    @Test
    void usedUpAttemptsMoveOnToTheNextDestination() {
        discord.failure = new IllegalStateException("broken channel");
        service(2, observed::add).send(person(DM, EMAIL));

        assertThat(discord.delivered).hasSize(2);
        assertThat(observed).extracting(NotificationOutcome::outcome, NotificationOutcome::reasonCode)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(Outcome.EXHAUSTED, "channel-error"),
                        org.assertj.core.groups.Tuple.tuple(Outcome.DELIVERED, "ok"));
    }

    @Test
    void aFailingObserverDoesNotStopTheOthers() {
        NotificationObserver failing = outcome -> {
            throw new IllegalStateException("metrics down");
        };
        service(1, failing, observed::add).send(person(EMAIL));

        assertThat(observed).hasSize(1);
    }

    @Test
    void theDeliveryStartsOnlyAfterTheCommit() {
        TransactionSynchronizationManager.initSynchronization();
        service(1).send(person(EMAIL));

        assertThat(mail.delivered).isEmpty();
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        assertThat(mail.delivered).containsExactly(EMAIL);
    }

    @Test
    void sendReturnsBeforeTheDelivery() {
        scheduler.hold = true;
        var receipt = service(1).send(person(EMAIL));

        assertThat(receipt.notificationId()).isNotNull();
        assertThat(mail.delivered).isEmpty();
        scheduler.held.forEach(Runnable::run);
        assertThat(mail.delivered).containsExactly(EMAIL);
    }

    private static final class FakeChannel implements NotificationChannel {
        private final String name;
        private final OutputFormat format;
        private final Class<? extends Destination> type;
        private final Deque<DeliveryResult> results = new ArrayDeque<>();
        private final List<Destination> delivered = new ArrayList<>();
        private RuntimeException failure;

        private FakeChannel(String name, OutputFormat format, Class<? extends Destination> type) {
            this.name = name;
            this.format = format;
            this.type = type;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public OutputFormat format() {
            return format;
        }

        @Override
        public boolean accepts(Destination destination) {
            return type.isInstance(destination);
        }

        @Override
        public DeliveryResult deliver(RenderedNotification content, Destination destination, SenderProfile sender,
                                      List<ChannelOptions> options) {
            delivered.add(destination);
            assertThat(content.format()).isEqualTo(format);
            if (failure != null) {
                throw failure;
            }
            return results.isEmpty() ? new Delivered() : results.poll();
        }
    }
}
