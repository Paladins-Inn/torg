/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.dcis.api.dto.CampaignDto;
import de.paladinsinn.torg.dcis.api.dto.CampaignWriteDto;
import de.paladinsinn.torg.dcis.domain.model.Campaign;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

/** Maps the campaign to its REST representation (ADR-014, ADR-062). */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface CampaignApiMapper {
    /**
     * @param campaign the campaign.
     * @return its representation.
     */
    CampaignDto toDto(Campaign campaign);

    /**
     * @param body the new values.
     * @return a campaign with only these values; the use case keeps the other fields.
     */
    default Campaign toCampaign(final CampaignWriteDto body) {
        return Campaign.builder().name(body.name()).shortDescription(blankToNull(body.shortDescription()))
                .ced(body.ced()).heroFactions(orEmpty(body.heroFactions())).villainFactions(orEmpty(body.villainFactions()))
                .build();
    }

    /**
     * @param time a time.
     * @return the instant.
     */
    default Instant toInstant(final OffsetDateTime time) {
        return time == null ? null : time.toInstant();
    }

    /**
     * @param slugs the slugs.
     * @return the slugs, sorted.
     */
    default List<String> toSlugs(final Set<String> slugs) {
        return slugs.stream().sorted().toList();
    }

    private static String blankToNull(final String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static List<String> orEmpty(final List<String> slugs) {
        return slugs == null ? List.of() : slugs;
    }
}
