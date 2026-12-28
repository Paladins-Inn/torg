/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.dcis.api.dto.NewsConsentDeclarationDto;
import de.paladinsinn.torg.dcis.api.dto.NewsConsentDto;
import de.paladinsinn.torg.dcis.api.dto.NewsConsentEvidenceDto;
import de.paladinsinn.torg.dcis.api.dto.NewsConsentEvidencePageDto;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentDeclaration;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentEvidence;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

/**
 * Maps the consents to the naming of operatives and their evidences to the DTOs of the REST API (ADR-014, ADR-041).
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface NewsConsentApiMapper {
    /**
     * @param operative the operative.
     * @param present   the present declaration.
     * @return the consent of its handler.
     */
    @Mapping(target = "granted", expression = "java(operative.hasNewsConsent())")
    @Mapping(target = "since", source = "operative.newsConsent.since")
    @Mapping(target = "declaration", source = "operative.newsConsent.declaration")
    @Mapping(target = "presentDeclaration", source = "present")
    NewsConsentDto toConsent(Operative operative, NewsConsentDeclaration present);

    /**
     * @param declaration the declaration.
     * @return its DTO.
     */
    @Mapping(target = "text", expression = "java(declaration.text())")
    NewsConsentDeclarationDto toDeclaration(NewsConsentDeclaration declaration);

    /**
     * @param evidence the evidence.
     * @return its DTO.
     */
    NewsConsentEvidenceDto toEvidence(NewsConsentEvidence evidence);

    /**
     * @param page the evidences.
     * @return the page.
     */
    @Mapping(target = "totalPages", expression = "java(page.totalPages())")
    NewsConsentEvidencePageDto toPage(Page<NewsConsentEvidence> page);
}
