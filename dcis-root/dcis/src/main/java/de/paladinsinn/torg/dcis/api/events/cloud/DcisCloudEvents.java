/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.cloud;

import de.paladinsinn.torg.core.security.domain.event.UserProfileCreated;
import de.paladinsinn.torg.core.security.domain.event.UserProfileDeleted;
import de.paladinsinn.torg.core.security.domain.event.UserProfileEvent;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRenamed;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.ArbitrationData;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.BriefingData;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.CampaignData;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.DebriefData;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.DecisionPointData;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.FactionData;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.FactionXpData;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.MissionData;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.NoteToOperativesData;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.OperativeData;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.ReportData;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.UserProfileData;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationEvent;
import de.paladinsinn.torg.dcis.domain.event.BriefingEvent;
import de.paladinsinn.torg.dcis.domain.event.CampaignEvent;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.DebriefEvent;
import de.paladinsinn.torg.dcis.domain.event.DecisionPointEvent;
import de.paladinsinn.torg.dcis.domain.event.FactionEvent;
import de.paladinsinn.torg.dcis.domain.event.FactionXpEvent;
import de.paladinsinn.torg.dcis.domain.event.HistoryEvent;
import de.paladinsinn.torg.dcis.domain.event.MissionEvent;
import de.paladinsinn.torg.dcis.domain.event.NoteToOperativesEvent;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.event.ReportEvent;

import java.util.Optional;

/**
 * Maps the domain events of the DCIS to the published events of the event catalogue (ADR-003). Only the areas of the
 * catalogue are published: notes to operatives, operatives, missions, the campaign, decision points, briefings, debriefs,
 * reports, arbitrations, factions, the XP accounts of the factions, and user profiles. The history of a domain event
 * (actor, text of the user, entries) is never published.
 * A change that the catalogue does not list for an area, such as {@link DcisChange#NOTED}, publishes nothing. The events
 * of the user profiles come from the shared user profiles of {@code torg-security}; a change of the DCIS data of a
 * profile (the blacklist and the commander factions) publishes nothing.
 *
 * @author klenkes74
 * @since 4.1.0
 */
public final class DcisCloudEvents {
    private DcisCloudEvents() {
    }

    /**
     * @param event the domain event of a use case.
     * @return the published event of the catalogue, or empty if the event is not published.
     */
    public static Optional<Object> of(final HistoryEvent event) {
        Object result = switch (event) {
            case NoteToOperativesEvent note -> note(note.change(), NoteToOperativesData.of(note.note()));
            case OperativeEvent operative -> operative(operative.change(), OperativeData.of(operative.operative()));
            case MissionEvent mission -> mission(mission.change(), MissionData.of(mission.mission()));
            case DecisionPointEvent point -> decisionPoint(point.change(), DecisionPointData.of(point.point()));
            case CampaignEvent campaign -> campaign(campaign.change(), CampaignData.of(campaign.campaign()));
            case BriefingEvent briefing -> briefing(briefing.change(), BriefingData.of(briefing.briefing()));
            case DebriefEvent debrief -> debrief(debrief.change(), DebriefData.of(debrief.debrief()));
            case ReportEvent report -> report(report.change(), ReportData.of(report.report()));
            case ArbitrationEvent arbitration ->
                    arbitration(arbitration.change(), ArbitrationData.of(arbitration.arbitration()));
            case FactionEvent faction -> faction(faction.change(), FactionData.of(faction.faction()));
            case FactionXpEvent xp -> factionXp(xp.change(), FactionXpData.of(xp.account()));
            default -> null;
        };
        return Optional.ofNullable(result);
    }

    /**
     * Maps an event of the shared user profiles of {@code torg-security} (ADR-064) to the published events of the user
     * profiles: the creation, the change of the name, and the deletion. The data is the id and the name of the profile
     * only; the change of the roles and the closing stay inside the DCIS.
     *
     * @param event the event of a shared user profile.
     * @return the published event of the catalogue, or empty if the event is not published.
     */
    public static Optional<Object> of(final UserProfileEvent event) {
        Object result = switch (event) {
            case UserProfileCreated created ->
                    new UserProfileCreatedV1(new UserProfileData(created.profileId(), created.name()));
            case UserProfileRenamed renamed ->
                    new UserProfileUpdatedV1(new UserProfileData(renamed.profileId(), renamed.name()));
            case UserProfileDeleted deleted -> new UserProfileDeletedV1(new UserProfileData(deleted.profileId(), null));
            default -> null;
        };
        return Optional.ofNullable(result);
    }

    private static Object note(final DcisChange change, final NoteToOperativesData data) {
        return switch (change) {
            case CREATED -> new NoteToOperativesCreatedV1(data);
            case UPDATED -> new NoteToOperativesUpdatedV1(data);
            case DELETED -> new NoteToOperativesDeletedV1(data);
            default -> null;
        };
    }

    private static Object operative(final DcisChange change, final OperativeData data) {
        return switch (change) {
            case CREATED -> new OperativeCreatedV1(data);
            case UPDATED -> new OperativeUpdatedV1(data);
            case DELETED -> new OperativeDeletedV1(data);
            default -> null;
        };
    }

    private static Object mission(final DcisChange change, final MissionData data) {
        return switch (change) {
            case CREATED -> new MissionCreatedV1(data);
            case UPDATED -> new MissionUpdatedV1(data);
            case DELETED -> new MissionDeletedV1(data);
            case PUBLISHED -> new MissionPublishedV1(data);
            default -> null;
        };
    }

    private static Object decisionPoint(final DcisChange change, final DecisionPointData data) {
        return switch (change) {
            case CREATED -> new DecisionPointCreatedV1(data);
            case UPDATED -> new DecisionPointUpdatedV1(data);
            case DELETED -> new DecisionPointDeletedV1(data);
            case RATED -> new DecisionPointRatedV1(data);
            default -> null;
        };
    }

    private static Object campaign(final DcisChange change, final CampaignData data) {
        return switch (change) {
            case CREATED -> new CampaignCreatedV1(data);
            case UPDATED -> new CampaignUpdatedV1(data);
            case DELETED -> new CampaignDeletedV1(data);
            default -> null;
        };
    }

    private static Object briefing(final DcisChange change, final BriefingData data) {
        return switch (change) {
            case CREATED -> new BriefingCreatedV1(data);
            case UPDATED -> new BriefingUpdatedV1(data);
            case DELETED -> new BriefingDeletedV1(data);
            case RESCHEDULED -> new BriefingRescheduledV1(data);
            case REGISTRATION_CHANGED -> new BriefingRegistrationChangedV1(data);
            default -> null;
        };
    }

    private static Object debrief(final DcisChange change, final DebriefData data) {
        return switch (change) {
            case CREATED -> new DebriefCreatedV1(data);
            case UPDATED -> new DebriefUpdatedV1(data);
            case DELETED -> new DebriefDeletedV1(data);
            default -> null;
        };
    }

    private static Object report(final DcisChange change, final ReportData data) {
        return switch (change) {
            case CREATED -> new ReportCreatedV1(data);
            case UPDATED -> new ReportUpdatedV1(data);
            case DELETED -> new ReportDeletedV1(data);
            case REGISTRATION_CHANGED -> new ReportRegistrationChangedV1(data);
            default -> null;
        };
    }

    private static Object arbitration(final DcisChange change, final ArbitrationData data) {
        return switch (change) {
            case CREATED -> new ArbitrationCreatedV1(data);
            case UPDATED -> new ArbitrationUpdatedV1(data);
            case DELETED -> new ArbitrationDeletedV1(data);
            case JUDGE_ASSIGNED -> new ArbitrationJudgeAssignedV1(data);
            case WITHOUT_JUDGE -> new ArbitrationWithoutJudgeV1(data);
            case CONCLUDED -> new ArbitrationConcludedV1(data);
            default -> null;
        };
    }

    private static Object faction(final DcisChange change, final FactionData data) {
        return switch (change) {
            case CREATED -> new FactionCreatedV1(data);
            case UPDATED -> new FactionUpdatedV1(data);
            case DELETED -> new FactionDeletedV1(data);
            default -> null;
        };
    }

    private static Object factionXp(final DcisChange change, final FactionXpData data) {
        return switch (change) {
            case CREATED -> new FactionXpCreatedV1(data);
            case UPDATED -> new FactionXpUpdatedV1(data);
            case DELETED -> new FactionXpDeletedV1(data);
            case BOOKED -> new FactionXpBookedV1(data);
            default -> null;
        };
    }
}
