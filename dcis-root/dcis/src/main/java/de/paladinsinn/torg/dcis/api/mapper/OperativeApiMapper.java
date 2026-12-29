/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.dcis.api.dto.ClearanceDto;
import de.paladinsinn.torg.dcis.api.dto.CosmDto;
import de.paladinsinn.torg.dcis.api.dto.OperativeDetailDto;
import de.paladinsinn.torg.dcis.api.dto.OperativePageDto;
import de.paladinsinn.torg.dcis.api.dto.OperativeSummaryDto;
import de.paladinsinn.torg.dcis.api.dto.OperativeWriteDto;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.support.PortraitUrls;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.List;

/**
 * Maps between the domain operative and the DTOs of the REST API (ADR-014). Money and faction are never mapped;
 * owner and notes only for those who may see them.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR,
        imports = {OperativeVisibility.class, PortraitUrls.class})
public interface OperativeApiMapper {
    /**
     * @param operative the operative.
     * @param ctx       the request context.
     * @return the list representation.
     */
    @Mapping(target = "portraitUrl",
            expression = "java(PortraitUrls.resolve(operative.getPortraitUrl(), ctx.contextPath()))")
    OperativeSummaryDto toSummary(Operative operative, @Context ApiContext ctx);

    /**
     * @param operative the operative.
     * @param ctx       the request context.
     * @return the detail representation.
     */
    @Mapping(target = "portraitUrl",
            expression = "java(PortraitUrls.resolve(operative.getPortraitUrl(), ctx.contextPath()))")
    @Mapping(target = "hired", source = "created")
    @Mapping(target = "retiredAt", source = "deleted")
    @Mapping(target = "owner",
            expression = "java(OperativeVisibility.canSeeOwner(operative, ctx.caller()) ? operative.getOwner() : null)")
    @Mapping(target = "ownerName",
            expression = "java(OperativeVisibility.canSeeOwner(operative, ctx.caller()) ? operative.getOwnerName() : null)")
    @Mapping(target = "notes",
            expression = "java(OperativeVisibility.canSeeNotes(operative, ctx.caller()) ? operative.getNotes() : null)")
    @Mapping(target = "newsConsent", expression =
            "java(OperativeVisibility.canSeeNewsConsent(operative, ctx.caller()) ? operative.hasNewsConsent() : null)")
    OperativeDetailDto toDetail(Operative operative, @Context ApiContext ctx);

    /**
     * @param page the page of operatives.
     * @param ctx  the request context.
     * @return the page representation.
     */
    @Mapping(target = "totalPages", expression = "java(page.totalPages())")
    OperativePageDto toPage(Page<Operative> page, @Context ApiContext ctx);

    /**
     * @param operatives the operatives of a page.
     * @param ctx        the request context.
     * @return their list representations.
     */
    default List<OperativeSummaryDto> toSummaries(final List<Operative> operatives, @Context final ApiContext ctx) {
        return operatives.stream().map(operative -> toSummary(operative, ctx)).toList();
    }

    /**
     * @param slug the cosm slug.
     * @param ctx  the request context.
     * @return the cosm with its display name in the language of the request.
     */
    default CosmDto toCosm(final String slug, @Context final ApiContext ctx) {
        return new CosmDto(slug, ctx.cosmLabel().apply(slug));
    }

    /**
     * @param level the clearance level.
     * @return the clearance.
     */
    default ClearanceDto toClearance(final ClearanceLevel level) {
        return new ClearanceDto(level.getFullName(), level.getSymbol());
    }

    /**
     * Applies the submitted fields to an operative. Name, occupation, portrait and description are replaced; cosm, XP
     * and notes keep their value when absent. The API carries no version (to-do 37), so the result has none: the use
     * case compares the state it reads itself, which also avoids a version read from the read-only database.
     *
     * @param dto         the submitted fields.
     * @param base        the operative to change.
     * @param contextPath the context path of the request, removed from portrait URLs of uploaded images.
     * @return the changed copy of the operative.
     */
    default Operative apply(final OperativeWriteDto dto, final Operative base, final String contextPath) {
        Operative.OperativeBuilder builder = base.toBuilder()
                .version(null)
                .name(dto.name())
                .occupation(dto.occupation())
                .portraitUrl(PortraitUrls.relativize(dto.portraitUrl(), contextPath))
                .description(dto.description());
        if (dto.cosm() != null) {
            builder.cosm(dto.cosm());
        }
        if (dto.xp() != null) {
            builder.xp(dto.xp());
        }
        if (dto.notes() != null) {
            builder.notes(dto.notes());
        }
        return builder.build();
    }
}
