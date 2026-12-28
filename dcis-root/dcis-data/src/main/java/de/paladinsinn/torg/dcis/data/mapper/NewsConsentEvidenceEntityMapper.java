/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

/**
 * Maps the evidences of the consents between the domain model and the JPA entities (ADR-014).
 *
 * @author klenkes74
 * @since 4.2.0
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface NewsConsentEvidenceEntityMapper {
    /**
     * @param entity the entity.
     * @return the domain model.
     */
    de.paladinsinn.torg.dcis.domain.model.NewsConsentEvidence toDomain(
            de.paladinsinn.torg.dcis.data.model.NewsConsentEvidence entity);

    /**
     * @param evidence the domain model.
     * @return a new entity.
     */
    de.paladinsinn.torg.dcis.data.model.NewsConsentEvidence toEntity(
            de.paladinsinn.torg.dcis.domain.model.NewsConsentEvidence evidence);
}
