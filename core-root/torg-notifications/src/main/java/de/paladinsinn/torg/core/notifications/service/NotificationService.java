/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.service;

import de.paladinsinn.torg.core.notifications.api.Delivered;
import de.paladinsinn.torg.core.notifications.api.DeliveryPolicy;
import de.paladinsinn.torg.core.notifications.api.DeliveryReceipt;
import de.paladinsinn.torg.core.notifications.api.DeliveryResult;
import de.paladinsinn.torg.core.notifications.api.Destination;
import de.paladinsinn.torg.core.notifications.api.DiscordUserDestination;
import de.paladinsinn.torg.core.notifications.api.NotificationChannel;
import de.paladinsinn.torg.core.notifications.api.NotificationCommand;
import de.paladinsinn.torg.core.notifications.api.NotificationObserver;
import de.paladinsinn.torg.core.notifications.api.NotificationOutcome;
import de.paladinsinn.torg.core.notifications.api.NotificationOutcome.Outcome;
import de.paladinsinn.torg.core.notifications.api.NotificationRequest;
import de.paladinsinn.torg.core.notifications.api.NotificationRequested;
import de.paladinsinn.torg.core.notifications.api.OutputFormat;
import de.paladinsinn.torg.core.notifications.api.Rejected;
import de.paladinsinn.torg.core.notifications.api.RenderedNotification;
import de.paladinsinn.torg.core.notifications.api.RetryLater;
import de.paladinsinn.torg.core.notifications.api.SenderProfile;
import de.paladinsinn.torg.core.notifications.api.SenderProfiles;
import de.paladinsinn.torg.core.notifications.api.TemplateRenderer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.backoff.BackOffExecution;
import org.springframework.util.backoff.ExponentialBackOff;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Delivers notifications asynchronously after the commit of the producer's transaction and retries in the process
 * (A2, ADR-055). Every destination ends with a {@link NotificationOutcome}, published as a Spring event and handed to
 * the {@link NotificationObserver}s. Logs name only the notification id, the template id, the delivery channel, the
 * attempt, and the outcome (ADR-022).
 */
@Slf4j
public class NotificationService implements NotificationCommand {
    private final List<NotificationChannel> channels;
    private final TemplateRenderer renderer;
    private final SenderProfiles profiles;
    private final TaskScheduler scheduler;
    private final Clock clock;
    private final DeliverySettings settings;
    private final ApplicationEventPublisher events;
    private final List<NotificationObserver> observers;

    // Explicit constructor: the lists are copied defensively, which Lombok cannot express.
    @SuppressWarnings("java:S107") // the collaborators of the service are its ports
    public NotificationService(List<NotificationChannel> channels, TemplateRenderer renderer, SenderProfiles profiles,
                               TaskScheduler scheduler, Clock clock, DeliverySettings settings,
                               ApplicationEventPublisher events, List<NotificationObserver> observers) {
        this.channels = List.copyOf(channels);
        this.renderer = renderer;
        this.profiles = profiles;
        this.scheduler = scheduler;
        this.clock = clock;
        this.settings = settings;
        this.events = events;
        this.observers = List.copyOf(observers);
    }

    @Override
    public DeliveryReceipt send(NotificationRequest request) {
        Objects.requireNonNull(request, "request");
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    schedule(() -> start(request), Duration.ZERO);
                }
            });
        } else {
            schedule(() -> start(request), Duration.ZERO);
        }
        log.atDebug().addKeyValue("notificationId", request.id()).addKeyValue("templateId", request.templateId())
                .log("Notification accepted");
        return new DeliveryReceipt(request.id());
    }

    /** Accepts a notification that a producer published as an event. */
    @EventListener
    public void onNotificationRequested(NotificationRequested event) {
        send(event.request());
    }

    private void schedule(Runnable task, Duration delay) {
        scheduler.schedule(task, clock.instant().plus(delay));
    }

    private void start(NotificationRequest request) {
        var sender = profiles.find(request.tenant());
        if (sender.isEmpty()) {
            report(request, NotificationOutcome.NO_CHANNEL, Outcome.FAILED, "unknown-tenant", 0);
            return;
        }
        new Delivery(request, sender.get(), order(request)).attempt();
    }

    /** @return the destinations in the order of the delivery policy */
    private static List<Destination> order(NotificationRequest request) {
        var recipient = request.recipient();
        if (recipient.policy() != DeliveryPolicy.DIRECT_MESSAGE_FIRST) {
            return recipient.destinations();
        }
        var ordered = new ArrayList<Destination>();
        recipient.destinations().stream().filter(DiscordUserDestination.class::isInstance).forEach(ordered::add);
        recipient.destinations().stream().filter(d -> !(d instanceof DiscordUserDestination)).forEach(ordered::add);
        return ordered;
    }

    private void report(NotificationRequest request, String channel, Outcome outcome, String reasonCode,
                        int attempts) {
        var result = new NotificationOutcome(request.id(), request.tenant(), request.templateId(), channel, outcome,
                reasonCode, attempts);
        // Business outcomes at INFO; a used-up retry or a defect of the configuration needs a review (ADR-022).
        var event = outcome == Outcome.EXHAUSTED || outcome == Outcome.FAILED ? log.atWarn() : log.atInfo();
        event.addKeyValue("notificationId", request.id())
                .addKeyValue("templateId", request.templateId())
                .addKeyValue("channel", channel)
                .addKeyValue("attempts", attempts)
                .addKeyValue("outcome", outcome)
                .addKeyValue("reasonCode", reasonCode)
                .log("Notification {}", outcome);
        events.publishEvent(result);
        for (var observer : observers) {
            try {
                observer.onOutcome(result);
            } catch (RuntimeException failure) {
                log.atWarn().addKeyValue("notificationId", request.id())
                        .log("Notification observer failed: {}", failure.getClass().getName());
            }
        }
    }

    /** The delivery of one notification: its destinations one after the other, each with its attempts. */
    private final class Delivery {
        private final NotificationRequest request;
        private final SenderProfile sender;
        private final List<Destination> destinations;
        private final Map<OutputFormat, RenderedNotification> rendered = new EnumMap<>(OutputFormat.class);
        private int index;
        private int attempts;
        private BackOffExecution backOff;

        // Explicit constructor: nested helper with computed state.
        private Delivery(NotificationRequest request, SenderProfile sender, List<Destination> destinations) {
            this.request = request;
            this.sender = sender;
            this.destinations = destinations;
            this.backOff = newBackOff();
        }

        private BackOffExecution newBackOff() {
            var policy = new ExponentialBackOff(settings.initialBackoff().toMillis(), settings.multiplier());
            policy.setMaxInterval(settings.maxBackoff().toMillis());
            policy.setMaxAttempts(settings.maxAttempts() - 1L);
            return policy.start();
        }

        private void attempt() {
            var destination = destinations.get(index);
            var channel = channels.stream().filter(candidate -> candidate.accepts(destination)).findFirst();
            if (channel.isEmpty()) {
                report(request, NotificationOutcome.NO_CHANNEL, Outcome.UNSUPPORTED, "no-channel", 0);
                next(false);
                return;
            }
            RenderedNotification content;
            try {
                content = rendered.computeIfAbsent(channel.get().format(), format -> renderer.render(
                        request.templateId(), request.recipient().locale(), request.model(), format, sender));
            } catch (RuntimeException failure) {
                log.atWarn().addKeyValue("notificationId", request.id()).addKeyValue("templateId",
                        request.templateId()).log("Notification template failed: {}", failure.getClass().getName());
                report(request, channel.get().name(), Outcome.FAILED, "template-error", 0);
                return;
            }
            attempts++;
            handle(channel.get(), deliver(channel.get(), content, destination));
        }

        private DeliveryResult deliver(NotificationChannel channel, RenderedNotification content,
                                       Destination destination) {
            try {
                return channel.deliver(content, destination, sender, request.options());
            } catch (RuntimeException failure) {
                log.atWarn().addKeyValue("notificationId", request.id()).addKeyValue("channel", channel.name())
                        .log("Delivery channel failed: {}", failure.getClass().getName());
                return new RetryLater(Duration.ZERO, "channel-error");
            }
        }

        private void handle(NotificationChannel channel, DeliveryResult result) {
            switch (result) {
                case Delivered ignored -> {
                    report(request, channel.name(), Outcome.DELIVERED, "ok", attempts);
                    next(true);
                }
                case Rejected rejected -> {
                    report(request, channel.name(), Outcome.REJECTED, rejected.reasonCode(), attempts);
                    next(false);
                }
                case RetryLater retry -> {
                    var wait = backOff.nextBackOff();
                    if (wait == BackOffExecution.STOP) {
                        report(request, channel.name(), Outcome.EXHAUSTED, retry.reasonCode(), attempts);
                        next(false);
                    } else {
                        log.atInfo().addKeyValue("notificationId", request.id())
                                .addKeyValue("channel", channel.name()).addKeyValue("attempts", attempts)
                                .addKeyValue("reasonCode", retry.reasonCode()).log("Notification retry scheduled");
                        var delay = Duration.ofMillis(wait);
                        schedule(this::attempt, delay.compareTo(retry.notBefore()) >= 0 ? delay : retry.notBefore());
                    }
                }
            }
        }

        /** Moves to the next destination unless the policy stops at the first delivery (every policy but ALL). */
        private void next(boolean delivered) {
            if (delivered && request.recipient().policy() != DeliveryPolicy.ALL) {
                return;
            }
            index++;
            attempts = 0;
            backOff = newBackOff();
            if (index < destinations.size()) {
                attempt();
            }
        }
    }
}
