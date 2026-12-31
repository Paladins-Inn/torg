/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.mcp;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.InvalidNoteToOperativesException;
import de.paladinsinn.torg.dcis.application.port.in.ParticipantTile;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.OperativeDebrief;
import de.paladinsinn.torg.dcis.domain.model.OutcomeLevel;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import de.paladinsinn.torg.dcis.mcp.dto.BriefingMcpDto;
import de.paladinsinn.torg.dcis.mcp.dto.BriefingMcpWriteDto;
import de.paladinsinn.torg.dcis.mcp.dto.DebriefMcpDto;
import de.paladinsinn.torg.dcis.mcp.dto.DebriefMcpWriteDto;
import de.paladinsinn.torg.dcis.mcp.dto.McpPage;
import de.paladinsinn.torg.dcis.mcp.dto.NoteMcpDto;
import de.paladinsinn.torg.dcis.mcp.dto.NoteMcpWriteDto;
import de.paladinsinn.torg.dcis.mcp.dto.OperativeDebriefMcpDto;
import de.paladinsinn.torg.dcis.mcp.dto.ReportMcpDto;
import de.paladinsinn.torg.dcis.mcp.dto.ReportMcpWriteDto;
import de.paladinsinn.torg.dcis.support.PortraitUrls;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Maps the briefings, reports, debriefs, and notes to operatives to the DTOs of the MCP tools and back (ADR-014,
 * ADR-070). The DTOs carry no version of the optimistic locking (ADR-006), and the success levels and periods are
 * slugs and ISO 8601 texts.
 */
@Mapper(componentModel = "spring")
public interface DcisMcpMapper {
    /**
     * @param briefing     the briefing as the caller may see it.
     * @param participants the registered operatives the caller may see.
     * @return the DTO.
     */
    @Mapping(target = "deleted", expression = "java(briefing.getDeleted())")
    BriefingMcpDto toBriefing(Briefing briefing, List<ParticipantTile> participants);

    /**
     * @param report       the report as the caller may see it.
     * @param participants the registered operatives the caller may see.
     * @return the DTO.
     */
    @Mapping(target = "deleted", expression = "java(report.getDeleted())")
    ReportMcpDto toReport(Report report, List<ParticipantTile> participants);

    /**
     * @param debrief the debrief with the personal ratings the caller may read.
     * @return the DTO.
     */
    @Mapping(target = "deleted", expression = "java(debrief.getDeleted())")
    DebriefMcpDto toDebrief(Debrief debrief);

    /**
     * @param rating a personal rating.
     * @return the DTO.
     */
    OperativeDebriefMcpDto toRating(OperativeDebrief rating);

    /**
     * @param note the note.
     * @return the DTO with the internal note.
     */
    @Mapping(target = "deleted", expression = "java(note.getDeleted())")
    NoteMcpDto toNote(NoteToOperatives note);

    /**
     * @param note     the note.
     * @param internal whether the caller sees the internal note.
     * @return the DTO; without the internal note for a caller who is no manager.
     */
    default NoteMcpDto toNote(final NoteToOperatives note, final boolean internal) {
        NoteMcpDto full = toNote(note);
        return internal ? full : new NoteMcpDto(full.id(), full.name(), full.factions(), full.description(), null,
                full.ced(), full.publishDate(), full.start(), full.period(), full.imageUrl(), full.created(),
                full.modified(), full.deleted());
    }

    /**
     * @param page      a page of the use case.
     * @param converter the mapping of an entry.
     * @param <S>       the type of the entries of the use case.
     * @param <T>       the type of the entries of the DTO.
     * @return the page of the DTOs.
     */
    default <S, T> McpPage<T> toPage(final Page<S> page, final Function<S, T> converter) {
        return new McpPage<>(page.content().stream().map(converter).toList(), page.page(), page.size(),
                page.totalElements(), page.totalPages());
    }

    /**
     * @param level a success level; {@code null} for none.
     * @return its slug.
     */
    default String slug(final OutcomeLevel level) {
        return level == null ? null : level.getSlug();
    }

    /**
     * @param slug a success level slug; {@code null} or blank for none.
     * @return the success level.
     */
    default OutcomeLevel level(final String slug) {
        return slug == null || slug.isBlank() ? null : OutcomeLevel.fromSlug(slug);
    }

    /**
     * @param period a period; {@code null} for none.
     * @return its ISO 8601 text.
     */
    default String text(final Period period) {
        return period == null ? null : period.toString();
    }

    /**
     * @param dto the fields of the briefing.
     * @return the builder of the briefing with the fields; the date in UTC with its time zone.
     */
    default Briefing.BriefingBuilder briefing(final BriefingMcpWriteDto dto) {
        Briefing.BriefingBuilder builder = Briefing.builder()
                .faction(blankToNull(dto.faction()))
                .location(blankToNull(dto.location()))
                .ced(dto.ced())
                .timeZone(blankToNull(dto.timeZone()))
                .date(utc(dto.date()));
        if (dto.maxOperatives() != null) {
            builder.maxOperatives(dto.maxOperatives());
        }
        if (dto.reservedPlaces() != null) {
            builder.reservedPlaces(dto.reservedPlaces());
        }
        return builder;
    }

    /**
     * @param dto         the fields of the report.
     * @param base        the stored report, or an empty one for a new report.
     * @param faction     the faction of the report.
     * @param contextPath the context path of the image URLs.
     * @return the report with the fields.
     */
    default Report report(final ReportMcpWriteDto dto, final Report base, final String faction,
                          final String contextPath) {
        return base.toBuilder().name(blankToNull(dto.name())).faction(faction).note(dto.note()).ced(dto.ced())
                .date(utc(dto.date())).success(level(dto.success()))
                .imageUrl(PortraitUrls.relativize(dto.imageUrl(), contextPath)).build();
    }

    /**
     * @param dto the fields of the debrief.
     * @return the debrief with the fields and the personal ratings.
     */
    default Debrief debrief(final DebriefMcpWriteDto dto) {
        Debrief.DebriefBuilder builder = Debrief.builder().ced(dto.ced()).success(level(dto.success()))
                .description(blankToNull(dto.description()));
        Objects.requireNonNullElse(dto.team(), List.<OperativeDebriefMcpDto>of()).forEach(rating ->
                builder.operativeDebrief(OperativeDebrief.builder().operative(rating.operative())
                        .success(level(rating.success())).description(blankToNull(rating.description())).build()));
        return builder.build();
    }

    /**
     * @param dto         the fields of the note.
     * @param base        the stored note, or the new note of the use case.
     * @param contextPath the context path of the image URLs.
     * @return the note with the fields.
     */
    default NoteToOperatives note(final NoteMcpWriteDto dto, final NoteToOperatives base, final String contextPath) {
        return base.toBuilder().name(blankToNull(dto.name())).description(blankToNull(dto.description()))
                .internalNote(blankToNull(dto.internalNote())).ced(dto.ced()).publishDate(utc(dto.publishDate()))
                .start(utc(dto.start())).period(period(dto.period(), base.getPeriod()))
                .clearFactions().factions(new LinkedHashSet<>(Objects.requireNonNullElse(dto.factions(), List.of())))
                .imageUrl(PortraitUrls.relativize(dto.imageUrl(), contextPath)).build();
    }

    private static Period period(final String text, final Period fallback) {
        if (text == null || text.isBlank()) {
            return fallback;
        }
        try {
            return Period.parse(text.trim());
        } catch (DateTimeParseException malformed) {
            throw new InvalidNoteToOperativesException(List.of(Violation.of("period", Violation.PERIOD)));
        }
    }

    private static OffsetDateTime utc(final OffsetDateTime value) {
        return value == null ? null : value.withOffsetSameInstant(ZoneOffset.UTC);
    }

    private static String blankToNull(final String text) {
        return text == null || text.isBlank() ? null : text;
    }
}
