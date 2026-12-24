/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.api;

import de.paladinsinn.torg.core.application.systeminformation.SystemInformationDraft;
import de.paladinsinn.torg.core.application.systeminformation.SystemInformationPage;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import de.paladinsinn.torg.core.domain.systeminformation.SystemInformationStatus;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.time.OffsetDateTime;
import java.util.Locale;

/**
 * Converts between the system information and the DTOs of its REST API (ADR-014, ADR-059). All timestamps are UTC:
 * the API writes them with the suffix {@code Z} and accepts only such values ({@link UtcTimestamps}).
 */
@Mapper(componentModel = "spring", imports = SystemInformationExcerpts.class)
public interface SystemInformationDtoMapper {
    @Mapping(target = "shown", expression = "java(message.isShownAt(now))")
    SystemInformationDetailDto toDetail(SystemInformation message, @Context OffsetDateTime now);

    @Mapping(target = "excerpt", expression = "java(SystemInformationExcerpts.of(message, defaultLanguage))")
    SystemInformationSummaryDto toSummary(SystemInformation message, @Context String defaultLanguage);

    /**
     * @param page            the page of the use case.
     * @param defaultLanguage the language of the excerpts.
     * @return the page of the API.
     */
    default SystemInformationPageDto toPage(final SystemInformationPage page, @Context final String defaultLanguage) {
        return new SystemInformationPageDto(page.content().stream().map(message -> toSummary(message, defaultLanguage))
                .toList(), page.page(), page.size(), page.totalElements(), page.totalPages());
    }

    @Mapping(target = "start", source = "start", qualifiedByName = "start")
    @Mapping(target = "end", source = "end", qualifiedByName = "end")
    SystemInformationDraft toDraft(SystemInformationWriteDto body);

    /** @return the state in lower case. */
    default String status(final SystemInformationStatus status) {
        return status.name().toLowerCase(Locale.ROOT);
    }

    /** @return the timestamp in UTC with seconds and the suffix {@code Z}; {@code null} for {@code null}. */
    default String timestamp(final OffsetDateTime value) {
        return UtcTimestamps.format(value);
    }

    /** @return the parsed start; {@code null} for an absent or blank value. */
    @Named("start")
    default OffsetDateTime start(final String value) {
        return UtcTimestamps.parse("start", value);
    }

    /** @return the parsed end; {@code null} for an absent or blank value. */
    @Named("end")
    default OffsetDateTime end(final String value) {
        return UtcTimestamps.parse("end", value);
    }
}
