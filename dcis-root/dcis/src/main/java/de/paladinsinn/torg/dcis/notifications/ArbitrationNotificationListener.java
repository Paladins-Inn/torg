/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.notifications;

import de.paladinsinn.torg.core.notifications.api.NotificationLink;
import de.paladinsinn.torg.core.notifications.api.TemplateModel;
import de.paladinsinn.torg.core.notifications.api.UserNotificationRequested;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileSearch;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationCreated;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationEvent;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationJudgeAssigned;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationWithoutJudge;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Turns the domain events of the arbitrations into notification requests (ADR-055, ADR-060): the parties learn about a
 * new arbitration, a new judge learns about the assignment, the admins learn that no judge is free, and the
 * claimants, the respondents, and the preceding judge learn that the arbitration is concluded or deleted.
 *
 * <p>The listener decides who gets which notification, never how: it publishes one {@link UserNotificationRequested}
 * per recipient with the id of the user profile. The central listener of {@code torg-notifications} resolves the
 * destinations of the profile in the order of its preferred notification channel ({@link SharedProfileContacts}) and
 * leaves out a locked or closed profile and a profile without a usable address.</p>
 *
 * <p>The listener runs synchronously, in the transaction of the use case, so it reads the arbitration with the data
 * of this transaction; the notification service of {@code torg-notifications} starts the delivery only after the
 * commit of this transaction. A failure here never rolls the arbitration back: the listener logs the class of the
 * failure and goes on. Logs name arbitration ids, never addresses or Discord ids (ADR-022, ADR-055).</p>
 *
 * @author klenkes74
 * @since 2.2.0
 */
@Slf4j
@RequiredArgsConstructor
public class ArbitrationNotificationListener {
    private static final String NO_ROLE = "none";
    private static final String ARBITRATION_PATH = "/arbitrations/";
    private static final String REFERENCE = "arbitration:";

    @NonNull
    private final ArbitrationPersistencePort arbitrations;
    /** The directory of the user profiles: it lists the admins. */
    @NonNull
    private final UserProfilePersistencePort profiles;
    @NonNull
    private final ApplicationEventPublisher publisher;
    @NonNull
    private final DcisNotificationProperties properties;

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
            if (arbitration.isEmpty()) {
                return;
            }
            request(ArbitrationTemplates.JUDGE_ASSIGNED, event.judge(), new ArbitrationTemplates.JudgeAssigned(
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
                    .forEach(admin -> request(ArbitrationTemplates.WITHOUT_JUDGE, admin.getId(), model,
                            event.arbitration()));
        });
    }

    /**
     * Informs about the first judgment and about the deletion of an arbitration: the claimants and the respondents,
     * also if one of them did the change, and the preceding judge only if an orga or an admin did the change. A
     * judge, a party, or any other user who did the change does not notify the judge. Witnesses, experts, and other
     * parties are not told. One profile gets one notification, even if it is a party and the judge: the role as party
     * wins. Every other change is no concern of this listener.
     *
     * @param event the change of an arbitration with its state after the change and the acting profile.
     */
    @EventListener
    public void onChanged(final ArbitrationEvent event) {
        switch (event.change()) {
            case CONCLUDED -> notifyOutcome(event, ArbitrationTemplates.CONCLUDED,
                    (arbitration, role) -> new ArbitrationTemplates.Concluded(arbitration.getName(), role,
                            linkTo(arbitration)));
            // A deleted arbitration is not reachable any more: the message has no link.
            case DELETED -> notifyOutcome(event, ArbitrationTemplates.DELETED,
                    (arbitration, role) -> new ArbitrationTemplates.Deleted(arbitration.getName(), role));
            default -> {
                // No other change of an arbitration notifies anybody.
            }
        }
    }

    private void notifyOutcome(final ArbitrationEvent event, final String template,
                               final BiFunction<Arbitration, String, TemplateModel> model) {
        Arbitration arbitration = event.arbitration();
        guarded(arbitration.getId(), () -> outcomeRecipients(arbitration, event.history().actor())
                .forEach((profile, role) -> request(template, profile, model.apply(arbitration, role),
                        arbitration.getId())));
    }

    /**
     * Decides who learns about the outcome: the claimants and the respondents, and the preceding judge if an orga or
     * an admin did the change. A profile is listed once, with its role as party first.
     */
    private Map<UUID, String> outcomeRecipients(final Arbitration arbitration, final UUID actor) {
        Map<UUID, String> recipients = new LinkedHashMap<>();
        for (ArbitrationParty party : arbitration.getParties()) {
            if (party.getRole() == ArbitrationPartyRole.CLAIMANT
                    || party.getRole() == ArbitrationPartyRole.RESPONDENT) {
                recipients.putIfAbsent(party.getProfile(), roleOf(party));
            }
        }
        UUID judge = arbitration.getJudge();
        if (judge != null && !judge.equals(actor) && isOrgaOrAdmin(actor)) {
            recipients.putIfAbsent(judge, ArbitrationTemplates.ROLE_JUDGE);
        }
        return recipients;
    }

    /** {@code true} if the profile exists and holds the role {@code ORGA} or {@code ADMIN}; no actor is neither. */
    private boolean isOrgaOrAdmin(final UUID actor) {
        return actor != null && profiles.findById(actor)
                .filter(profile -> profile.hasRole(UserRole.ORGA) || profile.hasRole(UserRole.ADMIN)).isPresent();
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
                request(template, party.getProfile(), model.apply(party), arbitrationId);
            }
        });
    }

    private void request(final String template, final UUID profileId, final TemplateModel model,
                         final UUID arbitrationId) {
        publisher.publishEvent(new UserNotificationRequested(profileId, properties.getTenant(), template, model,
                REFERENCE + arbitrationId));
        log.debug("Notification of a user requested. template={} arbitration={}", template, arbitrationId);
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
        return new NotificationLink(StringUtils.trimTrailingCharacter(base.strip(), '/') + ARBITRATION_PATH
                + arbitration.getId());
    }

    private static String roleOf(final ArbitrationParty party) {
        return party.getRole() == null ? NO_ROLE : party.getRole().name().toLowerCase(Locale.ROOT);
    }
}
