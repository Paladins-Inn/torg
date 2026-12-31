/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import de.paladinsinn.torg.cen.domain.Campaign;
import de.paladinsinn.torg.cen.domain.SourceObject;
import de.paladinsinn.torg.cen.domain.TeamMember;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

/**
 * Maps the data of the DCIS events to source objects (ADR-014, ADR-065). Only the fields of the event classes reach
 * the source object; the time of the happening is the publish date of a note, the start of a mission, the target of a
 * decision point, the date of a briefing or report, and the creation of an operative. A debrief gets its time from its
 * briefing in the ingestion. The team of a report holds its confirmed members only.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR,
        imports = {de.paladinsinn.torg.cen.domain.SourceRef.class, de.paladinsinn.torg.cen.domain.SourceKind.class})
public interface DcisEventMapper {
    /**
     * @param event the event data.
     * @return the source object.
     */
    @Mapping(target = "ref", expression = "java(new SourceRef(SourceKind.NOTE_TO_OPERATIVES, event.getId()))")
    @Mapping(target = "summary", source = "description")
    @Mapping(target = "happened", source = "publishDate")
    @Mapping(target = "longText", ignore = true)
    @Mapping(target = "imageId", ignore = true)
    @Mapping(target = "outcome", ignore = true)
    @Mapping(target = "xp", ignore = true)
    @Mapping(target = "dcisPublished", ignore = true)
    @Mapping(target = "rated", ignore = true)
    @Mapping(target = "pseudonymized", ignore = true)
    @Mapping(target = "newsConsent", ignore = true)
    @Mapping(target = "newsConsentDeclaration", ignore = true)
    @Mapping(target = "cedAssigned", ignore = true)
    @Mapping(target = "parentId", ignore = true)
    @Mapping(target = "team", ignore = true)
    SourceObject toSource(NoteToOperativesEvent event);

    /**
     * @param event the event data.
     * @return the source object.
     */
    @Mapping(target = "ref", expression = "java(new SourceRef(SourceKind.MISSION, event.getId()))")
    @Mapping(target = "summary", source = "description")
    @Mapping(target = "happened", source = "start")
    @Mapping(target = "dcisPublished", source = "published")
    @Mapping(target = "longText", ignore = true)
    @Mapping(target = "imageId", ignore = true)
    @Mapping(target = "outcome", ignore = true)
    @Mapping(target = "xp", ignore = true)
    @Mapping(target = "rated", ignore = true)
    @Mapping(target = "pseudonymized", ignore = true)
    @Mapping(target = "newsConsent", ignore = true)
    @Mapping(target = "newsConsentDeclaration", ignore = true)
    @Mapping(target = "cedAssigned", ignore = true)
    @Mapping(target = "parentId", ignore = true)
    @Mapping(target = "team", ignore = true)
    SourceObject toSource(MissionEvent event);

    /**
     * @param event the event data.
     * @return the source object.
     */
    @Mapping(target = "ref", expression = "java(new SourceRef(SourceKind.DECISION_POINT, event.getId()))")
    @Mapping(target = "summary", source = "shortDescription")
    @Mapping(target = "happened", source = "target")
    @Mapping(target = "imageId", source = "image")
    @Mapping(target = "imageUrl", ignore = true)
    @Mapping(target = "outcome", ignore = true)
    @Mapping(target = "xp", ignore = true)
    @Mapping(target = "dcisPublished", ignore = true)
    @Mapping(target = "pseudonymized", ignore = true)
    @Mapping(target = "newsConsent", ignore = true)
    @Mapping(target = "newsConsentDeclaration", ignore = true)
    @Mapping(target = "cedAssigned", ignore = true)
    @Mapping(target = "parentId", ignore = true)
    @Mapping(target = "team", ignore = true)
    SourceObject toSource(DecisionPointEvent event);

    /**
     * @param event the event data.
     * @return the source object; a briefing has no name of its own.
     */
    @Mapping(target = "ref", expression = "java(new SourceRef(SourceKind.BRIEFING, event.getId()))")
    @Mapping(target = "factions", expression = "java(single(event.getFaction()))")
    @Mapping(target = "happened", source = "date")
    @Mapping(target = "name", ignore = true)
    @Mapping(target = "summary", ignore = true)
    @Mapping(target = "longText", ignore = true)
    @Mapping(target = "imageUrl", ignore = true)
    @Mapping(target = "imageId", ignore = true)
    @Mapping(target = "outcome", ignore = true)
    @Mapping(target = "xp", ignore = true)
    @Mapping(target = "dcisPublished", ignore = true)
    @Mapping(target = "rated", ignore = true)
    @Mapping(target = "pseudonymized", ignore = true)
    @Mapping(target = "newsConsent", ignore = true)
    @Mapping(target = "newsConsentDeclaration", ignore = true)
    @Mapping(target = "cedAssigned", ignore = true)
    @Mapping(target = "parentId", source = "mission")
    @Mapping(target = "team", ignore = true)
    SourceObject toSource(BriefingEvent event);

    /**
     * @param event the event data.
     * @return the source object.
     */
    @Mapping(target = "ref", expression = "java(new SourceRef(SourceKind.REPORT, event.getId()))")
    @Mapping(target = "factions", expression = "java(single(event.getFaction()))")
    @Mapping(target = "happened", source = "date")
    @Mapping(target = "outcome", source = "success")
    @Mapping(target = "summary", ignore = true)
    @Mapping(target = "longText", ignore = true)
    @Mapping(target = "imageId", ignore = true)
    @Mapping(target = "xp", ignore = true)
    @Mapping(target = "dcisPublished", ignore = true)
    @Mapping(target = "rated", ignore = true)
    @Mapping(target = "pseudonymized", ignore = true)
    @Mapping(target = "newsConsent", ignore = true)
    @Mapping(target = "newsConsentDeclaration", ignore = true)
    @Mapping(target = "cedAssigned", ignore = true)
    @Mapping(target = "parentId", ignore = true)
    @Mapping(target = "team", expression = "java(confirmed(event.getTeam()))")
    SourceObject toSource(ReportEvent event);

    /**
     * @param event the event data.
     * @return the source object.
     */
    @Mapping(target = "ref", expression = "java(new SourceRef(SourceKind.OPERATIVE, event.getId()))")
    @Mapping(target = "factions", expression = "java(single(event.getFaction()))")
    @Mapping(target = "summary", source = "description")
    @Mapping(target = "happened", source = "created")
    @Mapping(target = "imageUrl", source = "portraitUrl")
    @Mapping(target = "longText", ignore = true)
    @Mapping(target = "imageId", ignore = true)
    @Mapping(target = "outcome", ignore = true)
    @Mapping(target = "dcisPublished", ignore = true)
    @Mapping(target = "rated", ignore = true)
    @Mapping(target = "cedAssigned", ignore = true)
    @Mapping(target = "ced", ignore = true)
    @Mapping(target = "parentId", ignore = true)
    @Mapping(target = "team", ignore = true)
    SourceObject toSource(OperativeEvent event);

    /**
     * @param event the event data.
     * @return the source object; the factions, the time, and the name come from the briefing and its mission.
     */
    @Mapping(target = "ref", expression = "java(new SourceRef(SourceKind.DEBRIEF, event.getId()))")
    @Mapping(target = "parentId", source = "briefing")
    @Mapping(target = "summary", source = "description")
    @Mapping(target = "outcome", source = "success")
    @Mapping(target = "team", expression = "java(personal(event.getTeam()))")
    @Mapping(target = "factions", ignore = true)
    @Mapping(target = "happened", ignore = true)
    @Mapping(target = "name", ignore = true)
    @Mapping(target = "longText", ignore = true)
    @Mapping(target = "imageUrl", ignore = true)
    @Mapping(target = "imageId", ignore = true)
    @Mapping(target = "xp", ignore = true)
    @Mapping(target = "dcisPublished", ignore = true)
    @Mapping(target = "rated", ignore = true)
    @Mapping(target = "pseudonymized", ignore = true)
    @Mapping(target = "newsConsent", ignore = true)
    @Mapping(target = "newsConsentDeclaration", ignore = true)
    @Mapping(target = "cedAssigned", ignore = true)
    SourceObject toSource(DebriefEvent event);

    /**
     * @param event an event of the campaign.
     * @return the copy of the campaign.
     */
    Campaign toCampaign(CampaignEvent event);

    /**
     * Cuts a time to the precision of the database, so a repeated event equals the stored copy.
     *
     * @param time a time with offset; may be {@code null}.
     * @return the instant in microseconds, or {@code null}.
     */
    default Instant instant(final OffsetDateTime time) {
        return time == null ? null : time.toInstant().truncatedTo(ChronoUnit.MICROS);
    }

    /**
     * @param team the registrations of a report; may be {@code null}.
     * @return the confirmed members with their personal debriefs.
     */
    default List<TeamMember> confirmed(final List<ReportEvent.Member> team) {
        return team == null ? List.of() : team.stream().filter(ReportEvent.Member::isConfirmed)
                .filter(member -> member.getOperative() != null)
                .map(member -> new TeamMember(member.getOperative(), member.getDescription(), member.getSuccess()))
                .toList();
    }

    /**
     * @param team the personal debriefs of a debrief; may be {@code null}.
     * @return the members with their personal debriefs.
     */
    default List<TeamMember> personal(final List<DebriefEvent.PersonalDebrief> team) {
        return team == null ? List.of() : team.stream().filter(member -> member.getOperative() != null)
                .map(member -> new TeamMember(member.getOperative(), member.getDescription(), member.getSuccess()))
                .toList();
    }

    /**
     * @param faction the slug of the one faction of an object; may be {@code null}.
     * @return the set of the faction, empty without faction.
     */
    default Set<String> single(final String faction) {
        return faction == null ? Set.of() : Set.of(faction);
    }
}
