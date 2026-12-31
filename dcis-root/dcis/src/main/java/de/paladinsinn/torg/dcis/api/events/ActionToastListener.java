/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events;

import de.paladinsinn.torg.core.application.message.ActionToasts;
import de.paladinsinn.torg.core.security.security.CurrentProfile;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationEvent;
import de.paladinsinn.torg.dcis.domain.event.BriefingEvent;
import de.paladinsinn.torg.dcis.domain.event.CampaignEvent;
import de.paladinsinn.torg.dcis.domain.event.CampaignObjectsRepeated;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.DebriefEvent;
import de.paladinsinn.torg.dcis.domain.event.DecisionPointEvent;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.FactionEvent;
import de.paladinsinn.torg.dcis.domain.event.FactionXpEvent;
import de.paladinsinn.torg.dcis.domain.event.HistoryEntryAdded;
import de.paladinsinn.torg.dcis.domain.event.HistoryEvent;
import de.paladinsinn.torg.dcis.domain.event.MissionEvent;
import de.paladinsinn.torg.dcis.domain.event.NewsConsentChange;
import de.paladinsinn.torg.dcis.domain.event.NewsConsentHoldChanged;
import de.paladinsinn.torg.dcis.domain.event.NewsConsentRepetitionPlanned;
import de.paladinsinn.torg.dcis.domain.event.NoteToOperativesEvent;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.event.ReportEvent;
import de.paladinsinn.torg.dcis.domain.event.UserProfileDataEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;

import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Turns the domain events of the DCIS into toasts for the user who acted (ADR-024): the one place that maps the type of
 * an event and the kind of its change to a fixed code. The kind is the action of the first history entry of the event
 * ({@link HistoryAction}, ADR-053). The toast appears after the commit, so a change that is rolled back shows nothing.
 * The listener ignores a change of the system, for example the automatic assignment of a judge, and of another user.
 */
@RequiredArgsConstructor
public class ActionToastListener {
    /** The code of an added manual history entry. */
    static final String HISTORY_ENTRY_ADDED = "history-entry-added";
    /** The actions with the same meaning for every type of data object, as the end of the code. */
    private static final Map<HistoryAction, String> COMMON = Map.of(HistoryAction.CREATED, "-saved",
            HistoryAction.MODIFIED, "-saved", HistoryAction.DELETED, "-deleted", HistoryAction.RESTORED, "-restored");
    /** The actions on the registration of an operative for a briefing or a report. */
    private static final Map<HistoryAction, String> REGISTRATION = Map.of(
            HistoryAction.REGISTERED, "operative-registered", HistoryAction.ADDED, "operative-added",
            HistoryAction.APPROVED, "registration-approved", HistoryAction.CONFIRMED, "operative-confirmed",
            HistoryAction.DECLINED, "registration-declined", HistoryAction.UNREGISTERED, "operative-unregistered",
            HistoryAction.DEBRIEFED, "operative-debrief-saved");
    /** The handler blocks of a briefing (ADR-056) besides the changes of its registrations. */
    private static final Map<HistoryAction, String> BRIEFING = Map.of(
            HistoryAction.REGISTERED, "operative-registered", HistoryAction.ADDED, "operative-added",
            HistoryAction.APPROVED, "registration-approved", HistoryAction.CONFIRMED, "operative-confirmed",
            HistoryAction.DECLINED, "registration-declined", HistoryAction.UNREGISTERED, "operative-unregistered",
            HistoryAction.DEBRIEFED, "operative-debrief-saved",
            HistoryAction.HANDLER_BLOCKED, "briefing-handler-blocks-saved",
            HistoryAction.HANDLER_UNBLOCKED, "briefing-handler-blocks-saved");
    private static final Map<HistoryAction, String> OPERATIVE = Map.of(HistoryAction.RETIRED, "operative-retired",
            HistoryAction.RESTORED, "operative-reactivated", HistoryAction.DELETED, "operative-pseudonymized",
            HistoryAction.OWNER_ASSIGNED, "operative-owner-assigned");
    /** The changes of the consent to the naming in Core Earth News that the user made (ADR-041). */
    private static final Map<NewsConsentChange, String> NEWS_CONSENT = Map.of(
            NewsConsentChange.GRANTED, "news-consent-granted", NewsConsentChange.RENEWED, "news-consent-renewed",
            NewsConsentChange.WITHDRAWN, "news-consent-withdrawn",
            NewsConsentChange.WITHDRAWN_ON_REQUEST, "news-consent-withdrawn");
    private static final Map<HistoryAction, String> ARBITRATION = Map.of(
            HistoryAction.CONCLUDED, "arbitration-concluded",
            HistoryAction.JUDGE_ASSIGNED, "arbitration-judge-assigned",
            HistoryAction.BLOCK_ADDED, "arbitration-blocklist-saved",
            HistoryAction.BLOCK_REMOVED, "arbitration-blocklist-saved");
    private static final Map<String, HistoryAction> ACTIONS = Arrays.stream(HistoryAction.values())
            .collect(Collectors.toMap(HistoryAction::key, Function.identity()));

    private final ApplicationEventPublisher publisher;

    /**
     * @param event the event of a change.
     */
    @EventListener
    public void on(final HistoryEvent event) {
        if (CurrentProfile.is(event.history().actor())) {
            ActionToasts.publish(publisher::publishEvent, () -> code(event));
        }
    }

    /**
     * @param event the added manual history entry.
     */
    @EventListener
    public void on(final HistoryEntryAdded event) {
        if (CurrentProfile.is(event.actor())) {
            ActionToasts.publish(publisher::publishEvent, () -> Optional.of(HISTORY_ENTRY_ADDED));
        }
    }

    /**
     * @param event the hold on the deletion of an evidence of a consent, set or lifted by an admin.
     */
    @EventListener
    public void on(final NewsConsentHoldChanged event) {
        if (CurrentProfile.is(event.actor())) {
            ActionToasts.publish(publisher::publishEvent, () -> Optional.of(
                    event.held() ? "news-consent-evidence-held" : "news-consent-evidence-released"));
        }
    }

    /**
     * @param event the repetition of the events of all consents, started by an admin.
     */
    @EventListener
    public void on(final NewsConsentRepetitionPlanned event) {
        if (CurrentProfile.is(event.actor())) {
            ActionToasts.publish(publisher::publishEvent, () -> Optional.of("news-consent-repetition-planned"));
        }
    }

    /**
     * @param event the repetition of the events of the campaign and its data objects, started by an admin.
     */
    @EventListener
    public void on(final CampaignObjectsRepeated event) {
        if (CurrentProfile.is(event.actor())) {
            ActionToasts.publish(publisher::publishEvent, () -> Optional.of("campaign-repeated"));
        }
    }

    /**
     * @param event an event.
     * @return the code of its toast; empty if the change is only a consequence of another one.
     */
    static Optional<String> code(final HistoryEvent event) {
        HistoryAction action = event.history().entries().stream().findFirst().map(EventHistoryEntry::textKey)
                .map(ACTIONS::get).orElse(null);
        String code = switch (event) {
            case OperativeEvent operative -> operativeCode(operative, action);
            case MissionEvent ignored -> action(action, Map.of(), "mission");
            case BriefingEvent ignored -> action(action, BRIEFING, "briefing");
            case DebriefEvent ignored -> action(action, Map.of(), "debrief");
            case ReportEvent ignored -> action(action, REGISTRATION, "report");
            case NoteToOperativesEvent ignored -> action(action, Map.of(), "note");
            // The rating has a history text of its own, so it has no common action.
            case DecisionPointEvent point -> point.change() == DcisChange.RATED ? "decision-point-rated"
                    : action(action, Map.of(), "decision-point");
            case CampaignEvent ignored -> action(action, Map.of(), "campaign");
            case FactionEvent ignored -> action(action, Map.of(), "faction");
            // A booking is a consequence of the rating of a decision point, which has a toast of its own.
            case FactionXpEvent xp -> xp.change() == DcisChange.BOOKED ? null : "faction-xp-saved";
            case ArbitrationEvent ignored -> action(action, ARBITRATION, "arbitration");
            // The blacklist is a modified profile; the factions of a commander have a history text of their own.
            case UserProfileDataEvent ignored -> action == null ? "commander-factions-saved" : "blacklist-saved";
            default -> null;
        };
        return Optional.ofNullable(code);
    }

    /** The recorder derives the entries of an assignment, so its event has none that names the action (ADR-053). */
    private static String operativeCode(final OperativeEvent event, final HistoryAction action) {
        if (event.ownerChange() != null) {
            return OPERATIVE.get(HistoryAction.OWNER_ASSIGNED);
        }
        return action == null && event.newsConsent() != null ? NEWS_CONSENT.get(event.newsConsent())
                : action(action, OPERATIVE, "operative");
    }

    private static String action(final HistoryAction action, final Map<HistoryAction, String> special,
                                 final String object) {
        if (action == null) {
            return null;
        }
        String common = COMMON.get(action);
        return special.getOrDefault(action, common == null ? null : object + common);
    }
}
