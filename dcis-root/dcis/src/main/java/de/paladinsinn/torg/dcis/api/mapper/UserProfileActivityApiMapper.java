/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.dcis.api.dto.BriefingPageDto;
import de.paladinsinn.torg.dcis.api.dto.BriefingSummaryDto;
import de.paladinsinn.torg.dcis.api.dto.ReportPageDto;
import de.paladinsinn.torg.dcis.api.dto.ReportSummaryDto;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.Activity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

/**
 * Maps the briefings and reports of a commander (the activities of {@link Activity}) to the DTOs of the sub-resources
 * of the user profile (ADR-014, ADR-056).
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UserProfileActivityApiMapper {
    /**
     * @param activity a briefing of a commander.
     * @return the list representation.
     */
    @Mapping(target = "missionName", source = "name")
    @Mapping(target = "deletedAt", source = "deleted")
    BriefingSummaryDto toBriefing(Activity activity);

    /**
     * @param page the page of briefings.
     * @return the page representation.
     */
    @Mapping(target = "totalPages", expression = "java(page.totalPages())")
    BriefingPageDto toBriefingPage(Page<Activity> page);

    /**
     * @param activity a report of a commander.
     * @return the list representation.
     */
    @Mapping(target = "deletedAt", source = "deleted")
    ReportSummaryDto toReport(Activity activity);

    /**
     * @param page the page of reports.
     * @return the page representation.
     */
    @Mapping(target = "totalPages", expression = "java(page.totalPages())")
    ReportPageDto toReportPage(Page<Activity> page);
}
