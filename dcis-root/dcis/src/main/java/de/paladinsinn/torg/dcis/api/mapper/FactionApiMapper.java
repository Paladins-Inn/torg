/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.core.application.image.ImageUrls;
import de.paladinsinn.torg.dcis.api.dto.FactionImageDto;
import de.paladinsinn.torg.dcis.domain.model.FactionImage;
import de.paladinsinn.torg.core.i18n.MessageLocalizer;
import de.paladinsinn.torg.dcis.api.dto.FactionDetailDto;
import de.paladinsinn.torg.dcis.api.dto.FactionPageDto;
import de.paladinsinn.torg.dcis.api.dto.FactionSummaryDto;
import de.paladinsinn.torg.dcis.api.dto.FactionWriteDto;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.List;

/**
 * Maps between the domain faction and the DTOs of the faction resource (ADR-014, ADR-043). The display name is the
 * translation of the catalog bundle key {@code faction.<slug>}; a faction without a translation shows its stored name.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface FactionApiMapper {
    /** The prefix of the catalog bundle keys of the factions. */
    String CATALOG_PREFIX = "faction.";

    /**
     * @param faction the faction.
     * @param t       the localizer of the request.
     * @return the list representation.
     */
    @Mapping(target = "name", expression = "java(FactionApiMapper.displayName(faction, t))")
    @Mapping(target = "xp", ignore = true)
    FactionSummaryDto toSummary(Faction faction, @Context MessageLocalizer t);

    /**
     * @param faction the faction.
     * @param t       the localizer of the request.
     * @return the detail representation.
     */
    @Mapping(target = "name", expression = "java(FactionApiMapper.displayName(faction, t))")
    @Mapping(target = "xp", ignore = true)
    FactionDetailDto toDetail(Faction faction, @Context MessageLocalizer t);

    /**
     * @param page the page of factions.
     * @param t    the localizer of the request.
     * @return the page representation.
     */
    @Mapping(target = "totalPages", expression = "java(page.totalPages())")
    FactionPageDto toPage(Page<Faction> page, @Context MessageLocalizer t);

    /**
     * @param factions the factions of a page.
     * @param t        the localizer of the request.
     * @return their list representations.
     */
    default List<FactionSummaryDto> toSummaries(final List<Faction> factions, @Context final MessageLocalizer t) {
        return factions.stream().map(faction -> toSummary(faction, t)).toList();
    }

    /**
     * The fields of a new faction; id and times are set by the use case.
     *
     * @param dto the submitted fields.
     * @return the faction with slug, name, description, cosm, and system name.
     */
    default Faction toFaction(final FactionWriteDto dto) {
        return Faction.builder()
                .slug(dto.slug())
                .name(dto.name())
                .description(dto.description())
                .cosm(dto.cosm())
                .systemName(dto.systemName())
                .build();
    }

    /**
     * @param faction the faction.
     * @param t       the localizer of the request.
     * @return the translation of {@code faction.<slug>} in the language of the request, else the stored name.
     */
    static String displayName(final Faction faction, final MessageLocalizer t) {
        String key = CATALOG_PREFIX + faction.getSlug();
        String translation = t.lookup(key);
        return key.equals(translation) ? faction.getName() : translation;
    }

    /**
     * @param image the image of a faction; {@code null} for none.
     * @return the representation with the image URL of the DCIS, without the source URL, which only {@code ORGA} and
     *         {@code ADMIN} see ({@link #toDetail(Faction, MessageLocalizer, boolean)}); {@code null} for none (ADR-042).
     */
    default FactionImageDto toImage(final FactionImage image) {
        return image == null ? null : new FactionImageDto(ImageUrls.urlOf(image.imageId()), image.imageId(), null,
                image.alt());
    }

    /**
     * @param faction    the faction.
     * @param t          the localizer of the request.
     * @param privileged whether the caller is {@code ORGA} or {@code ADMIN}, who also see the source URLs of the
     *                   imported images.
     * @return the detail representation; the source URLs only for privileged callers (ADR-042).
     */
    default FactionDetailDto toDetail(final Faction faction, final MessageLocalizer t, final boolean privileged) {
        FactionDetailDto dto = toDetail(faction, t);
        if (!privileged) {
            return dto;
        }
        return new FactionDetailDto(dto.id(), dto.slug(), dto.name(), dto.description(), dto.cosm(), dto.cosmId(),
                dto.systemName(), dto.created(), dto.modified(), withSource(dto.logo(), faction.getLogo()),
                withSource(dto.favicon(), faction.getFavicon()), withSource(dto.symbol(), faction.getSymbol()),
                dto.xp());
    }

    private static FactionImageDto withSource(final FactionImageDto dto, final FactionImage image) {
        return dto == null ? null : new FactionImageDto(dto.url(), dto.imageId(), image.sourceUrl(), dto.alt());
    }
}
