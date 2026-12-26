/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.notifications;

import de.paladinsinn.torg.core.notifications.api.Destination;
import de.paladinsinn.torg.core.notifications.api.NotificationLink;
import de.paladinsinn.torg.core.notifications.api.NotificationRequest;
import de.paladinsinn.torg.core.notifications.api.NotificationRequested;
import de.paladinsinn.torg.core.notifications.api.Recipient;
import de.paladinsinn.torg.core.notifications.api.TemplateModel;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileSearch;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationConcluded;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationCreated;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationJudgeAssigned;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationWithoutJudge;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * Turns the domain events of the arbitrations into notification requests (ADR-055, ADR-060): the parties learn about a
 * new and a concluded arbitration, a new judge learns about the assignment, and the admins learn that no judge is free.
 *
 * <p>The listener runs synchronously, in the transaction of the use case, so it reads the arbitration with the data
 * of this transaction. It publishes {@link NotificationRequested}; the notification service of
 * {@code torg-notifications} starts the delivery only after the commit of this transaction. A failure here never
 * rolls the arbitration back: the listener logs the class of the failure and goes on.</p>
 *
 * <p>A recipient gets the Discord direct message first and the email as the fallback. A profile without a usable
 * address of either kind gets nothing. Logs name arbitration ids and counts, never addresses or Discord ids
 * (ADR-022, ADR-055).</p>
 *
 * @author klenkes74
 * @since 2.2.0
 */
@Slf4j
@RequiredArgsConstructor
public class ArbitrationNotificationListener {
    private static final String NO_ROLE = "none";
    private static final String ARBITRATION_PATH = "/arbitrations/";

    @NonNull
    private final ArbitrationPersistencePort arbitrations;
    @NonNull
    private final UserProfilePersistencePort profiles;
    /** The Discord link of the shared user profiles (ADR-064): the verified Discord id of a profile. */
    @NonNull
    private final DiscordLink discord;
    @NonNull
    private final ApplicationEventPublisher publisher;
    @NonNull
    private final DcisNotificationProperties properties;
    @NonNull
    private final Locale defaultLocale;

    /**
     * @param event the new arbitration; its parties are informed.
     */
    @EventListener
    public void onCreated(final ArbitrationCreated event) {
        notifyParties(event.arbitration(), ArbitrationTemplates.CREATED,
                (arbitration) -> (party) -> new ArbitrationTemplates.Created(arbitration.getName(), roleOf(party),
                        linkTo(arbitration)));
    }

    /**
     * @param event the assignment; the new judge is informed.
     */
    @EventListener
    public void onJudgeAssigned(final ArbitrationJudgeAssigned event) {
        guarded(event.arbitration(), () -> {
            Optional<Arbitration> arbitration = arbitrations.findById(event.arbitration());
            Optional<UserProfile> judge = profiles.findById(event.judge());
            if (arbitration.isEmpty() || judge.isEmpty()) {
                return;
            }
            request(ArbitrationTemplates.JUDGE_ASSIGNED, judge.get(), new ArbitrationTemplates.JudgeAssigned(
                    arbitration.get().getName(), event.automatic(), linkTo(arbitration.get())), event.arbitration());
        });
    }

    /**
     * @param event the arbitration without a free judge; every active admin is informed.
     */
    @EventListener
    public void onWithoutJudge(final ArbitrationWithoutJudge event) {
        guarded(event.arbitration(), () -> {
            Optional<Arbitration> arbitration = arbitrations.findById(event.arbitration());
            if (arbitration.isEmpty()) {
                return;
            }
            TemplateModel model = new ArbitrationTemplates.WithoutJudge(arbitration.get().getName(),
                    linkTo(arbitration.get()));
            List<UserProfile> admins = profiles.findAll(new UserProfileSearch(UserRole.ADMIN, true, null, null, false));
            admins.stream()
                    .filter(UserNotificationsRecipients::isActive)
                    .forEach(admin -> request(ArbitrationTemplates.WITHOUT_JUDGE, admin, model, event.arbitration()));
        });
    }

    /**
     * @param event the concluded arbitration; its parties are informed.
     */
    @EventListener
    public void onConcluded(final ArbitrationConcluded event) {
        notifyParties(event.arbitration(), ArbitrationTemplates.CONCLUDED,
                (arbitration) -> (party) -> new ArbitrationTemplates.Concluded(arbitration.getName(), roleOf(party),
                        linkTo(arbitration)));
    }

    private void notifyParties(final UUID arbitrationId, final String template,
                               final Function<Arbitration, Function<ArbitrationParty, TemplateModel>> models) {
        guarded(arbitrationId, () -> {
            Optional<Arbitration> arbitration = arbitrations.findById(arbitrationId);
            if (arbitration.isEmpty()) {
                return;
            }
            Function<ArbitrationParty, TemplateModel> model = models.apply(arbitration.get());
            for (ArbitrationParty party : arbitration.get().getParties()) {
                profiles.findById(party.getProfile())
                        .ifPresent(profile -> request(template, profile, model.apply(party), arbitrationId));
            }
        });
    }

    private void request(final String template, final UserProfile profile, final TemplateModel model,
                         final UUID arbitrationId) {
        if (!UserNotificationsRecipients.isActive(profile)) {
            return;
        }
        List<Destination> destinations = UserNotificationsRecipients.destinations(profile,
                discord.discordIdOf(profile.getId()).orElse(null));
        if (destinations.isEmpty()) {
            log.info("No notification for a profile without a usable address. template={} arbitration={}", template,
                    arbitrationId);
            return;
        }
        NotificationRequest request = NotificationRequest.of(properties.getTenant(), template, model,
                Recipient.person(defaultLocale, destinations.toArray(Destination[]::new)));
        publisher.publishEvent(new NotificationRequested(request));
        log.debug("Notification requested. notificationId={} template={} arbitration={}", request.id(), template,
                arbitrationId);
    }

    private void guarded(final UUID arbitrationId, final Runnable work) {
        try {
            work.run();
        } catch (RuntimeException failure) {
            // Only the class: the message may contain data of the recipient. The business transaction stays intact.
            log.warn("Notifications of an arbitration failed. arbitration={} failure={}", arbitrationId,
                    failure.getClass().getName());
        }
    }

    private NotificationLink linkTo(final Arbitration arbitration) {
        String base = properties.getBaseUrl();
        if (base == null || base.isBlank()) {
            return null;
        }
        return new NotificationLink(base.strip().replaceAll("/+$", "") + ARBITRATION_PATH + arbitration.getId());
    }

    private static String roleOf(final ArbitrationParty party) {
        return party.getRole() == null ? NO_ROLE : party.getRole().name().toLowerCase(Locale.ROOT);
    }
}
