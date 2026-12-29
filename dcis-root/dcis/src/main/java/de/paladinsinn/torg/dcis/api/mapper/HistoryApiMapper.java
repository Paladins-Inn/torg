/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.dcis.api.dto.HistoryChangesDto;
import de.paladinsinn.torg.dcis.api.dto.HistoryEntryDto;
import de.paladinsinn.torg.dcis.api.dto.HistoryPageDto;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.HistoryChanges;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.List;

/**
 * Maps the history entries to their representations of the REST API (ADR-014, ADR-053).
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface HistoryApiMapper {
    /**
     * @param entry the entry.
     * @return its representation.
     */
    @Mapping(target = "hasChanges", expression = "java(entry.getRevision() != null)")
    HistoryEntryDto toDto(HistoryEntry entry);

    /**
     * @param changes the changes of an entry that the caller may see.
     * @return their representation.
     */
    HistoryChangesDto toChangesDto(HistoryChanges changes);

    /**
     * @param change the change of one field.
     * @return its representation.
     */
    @Mapping(target = "beforeHidden", expression = "java(change.beforeHidden() ? Boolean.TRUE : null)")
    HistoryChangesDto.Change toChangeDto(HistoryChanges.Change change);

    /**
     * @param page the page of entries.
     * @return the page representation.
     */
    @Mapping(target = "totalPages", expression = "java(page.totalPages())")
    HistoryPageDto toPage(Page<HistoryEntry> page);

    /**
     * @param entries the entries of a page.
     * @return their representations.
     */
    List<HistoryEntryDto> toDtos(List<HistoryEntry> entries);

    /**
     * @param type the type.
     * @return its slug, for example {@code public}.
     */
    default String toSlug(final HistoryType type) {
        return type.getSlug();
    }

    /**
     * @param slug the type slug of a request, may be {@code null} or blank.
     * @return the type; {@code null} for {@code null} or blank.
     * @throws IllegalArgumentException if the slug names no type (answered with 400).
     */
    default HistoryType toType(final String slug) {
        return slug == null || slug.isBlank() ? null : HistoryType.fromSlug(slug);
    }
}
