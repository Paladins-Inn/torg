/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.dcis.api.dto.MissionDetailDto;
import de.paladinsinn.torg.dcis.api.dto.MissionPageDto;
import de.paladinsinn.torg.dcis.api.dto.MissionSummaryDto;
import de.paladinsinn.torg.dcis.api.dto.MissionWriteDto;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.InvalidMissionException;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.support.PortraitUrls;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Maps between the domain mission and the DTOs of the REST API (ADR-014). Timestamps leave the API in UTC as
 * {@link Instant}, the period as ISO 8601 text, and the factions as sorted slugs.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR, imports = PortraitUrls.class)
public interface MissionApiMapper {
    /**
     * @param mission     the mission.
     * @param contextPath the context path of the request, prefixed to uploaded title images.
     * @return the list representation.
     */
    @Mapping(target = "imageUrl", expression = "java(PortraitUrls.resolve(mission.getImageUrl(), contextPath))")
    @Mapping(target = "start", expression = "java(utc(mission.getStart()))")
    @Mapping(target = "end", expression = "java(utc(mission.getEnd()))")
    @Mapping(target = "period", expression = "java(text(mission.getPeriod()))")
    @Mapping(target = "factions", expression = "java(sorted(mission.getFactions()))")
    @Mapping(target = "deleted", expression = "java(mission.isDeleted())")
    @Mapping(target = "deletedAt", expression = "java(utc(mission.getDeleted()))")
    MissionSummaryDto toSummary(Mission mission, @Context String contextPath);

    /**
     * @param mission     the mission.
     * @param contextPath the context path of the request, prefixed to uploaded title images.
     * @return the detail representation.
     */
    @Mapping(target = "imageUrl", expression = "java(PortraitUrls.resolve(mission.getImageUrl(), contextPath))")
    @Mapping(target = "start", expression = "java(utc(mission.getStart()))")
    @Mapping(target = "end", expression = "java(utc(mission.getEnd()))")
    @Mapping(target = "period", expression = "java(text(mission.getPeriod()))")
    @Mapping(target = "factions", expression = "java(sorted(mission.getFactions()))")
    @Mapping(target = "created", expression = "java(utc(mission.getCreated()))")
    @Mapping(target = "modified", expression = "java(utc(mission.getModified()))")
    @Mapping(target = "deleted", expression = "java(mission.isDeleted())")
    @Mapping(target = "deletedAt", expression = "java(utc(mission.getDeleted()))")
    MissionDetailDto toDetail(Mission mission, @Context String contextPath);

    /**
     * @param page        the page of missions.
     * @param contextPath the context path of the request.
     * @return the page representation.
     */
    default MissionPageDto toPage(final Page<Mission> page, final String contextPath) {
        return new MissionPageDto(page.content().stream().map(mission -> toSummary(mission, contextPath)).toList(),
                page.page(), page.size(), page.totalElements(), page.totalPages());
    }

    /**
     * Applies the submitted fields to a mission. Name, description, DriveThruRPG URL, the success criteria, and the
     * title image are replaced; factions, start, period, and publication keep their value when absent. The version of
     * the body is the version the caller read; {@code null} skips the check.
     *
     * @param dto         the submitted fields.
     * @param base        the mission to change, or the draft of a new mission.
     * @param contextPath the context path of the request, removed from title images of uploaded images.
     * @return the changed copy of the mission.
     * @throws InvalidMissionException if the period is no ISO 8601 period.
     */
    default Mission apply(final MissionWriteDto dto, final Mission base, final String contextPath) {
        Mission.MissionBuilder builder = base.toBuilder()
                .version(dto.version())
                .ced(dto.ced())
                .name(dto.name())
                .description(dto.description())
                .driveThruUrl(dto.driveThruUrl())
                .successCriteria(dto.successCriteria())
                .goodSuccessCriteria(dto.goodSuccessCriteria())
                .outstandingSuccessCriteria(dto.outstandingSuccessCriteria())
                .imageUrl(PortraitUrls.relativize(dto.imageUrl(), contextPath));
        if (dto.factions() != null) {
            builder.clearFactions().factions(new LinkedHashSet<>(dto.factions()));
        }
        if (dto.start() != null) {
            builder.start(dto.start().withOffsetSameInstant(ZoneOffset.UTC));
        }
        if (dto.period() != null) {
            builder.period(period(dto.period()));
        }
        if (dto.published() != null) {
            builder.published(dto.published());
        }
        return builder.build();
    }

    /**
     * @param value a timestamp, or {@code null}.
     * @return the instant of the timestamp (UTC), or {@code null}.
     */
    default Instant utc(final OffsetDateTime value) {
        return value == null ? null : value.toInstant();
    }

    /**
     * @param period a period, or {@code null}.
     * @return its ISO 8601 text, or {@code null}.
     */
    default String text(final Period period) {
        return period == null ? null : period.toString();
    }

    /**
     * @param factions the slugs of the factions.
     * @return the slugs, sorted.
     */
    default List<String> sorted(final Set<String> factions) {
        return factions.stream().sorted().toList();
    }

    /**
     * @param text the ISO 8601 text of a period.
     * @return the period.
     * @throws InvalidMissionException with the violation {@code violation.period} if the text is no period.
     */
    private static Period period(final String text) {
        try {
            return Period.parse(text.trim());
        } catch (DateTimeParseException exception) {
            throw new InvalidMissionException(List.of(Violation.of("period", Violation.PERIOD)));
        }
    }
}
