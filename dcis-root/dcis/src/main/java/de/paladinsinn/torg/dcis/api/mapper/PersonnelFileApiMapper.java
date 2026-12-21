/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.core.domain.rules.SuccessState;
import de.paladinsinn.torg.dcis.api.dto.PersonnelFileEntryDto;
import de.paladinsinn.torg.dcis.api.dto.PersonnelFilePageDto;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.PersonnelFileEntry;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.List;
import java.util.Locale;

/**
 * Maps the personnel file of an operative (missions and reports) to its representations of the REST API (ADR-014).
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface PersonnelFileApiMapper {
    /** The value of the query parameter {@code type} for missions. */
    String MISSIONS = "missions";
    /** The value of the query parameter {@code type} for reports. */
    String REPORTS = "reports";

    /**
     * @param entry the entry.
     * @return its representation.
     */
    PersonnelFileEntryDto toDto(PersonnelFileEntry entry);

    /**
     * @param page the page of entries.
     * @return the page representation.
     */
    @Mapping(target = "totalPages", expression = "java(page.totalPages())")
    PersonnelFilePageDto toPage(Page<PersonnelFileEntry> page);

    /**
     * @param entries the entries of a page.
     * @return their representations.
     */
    List<PersonnelFileEntryDto> toDtos(List<PersonnelFileEntry> entries);

    /**
     * @param kind the kind.
     * @return its slug: {@code mission} or {@code report}.
     */
    default String toSlug(final PersonnelFileEntry.Kind kind) {
        return kind.name().toLowerCase(Locale.ROOT);
    }

    /**
     * @param success the success rating.
     * @return its slug, for example {@code good}.
     */
    default String toSlug(final SuccessState success) {
        return success.name().toLowerCase(Locale.ROOT);
    }

    /**
     * @param type the query parameter {@code type}, may be {@code null} or blank.
     * @return the kind; {@code null} for both kinds.
     * @throws IllegalArgumentException if the value is neither {@code missions} nor {@code reports} (answered with
     *                                  400).
     */
    default PersonnelFileEntry.Kind toKind(final String type) {
        if (type == null || type.isBlank()) {
            return null;
        }
        return switch (type) {
            case MISSIONS -> PersonnelFileEntry.Kind.MISSION;
            case REPORTS -> PersonnelFileEntry.Kind.REPORT;
            default -> throw new IllegalArgumentException("Unknown personnel file type. type=" + type);
        };
    }
}
