/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.mapper;

import de.paladinsinn.torg.dcis.data.model.CampaignFaction;
import de.paladinsinn.torg.dcis.data.model.CampaignSide;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

/** Maps the campaign between the domain and JPA (ADR-014, ADR-062). */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface CampaignEntityMapper {
    /**
     * @param entity the entity.
     * @return the campaign.
     */
    @Mapping(target = "heroFaction", ignore = true) // Lombok @Singular adder; the collection is mapped as a whole
    @Mapping(target = "villainFaction", ignore = true) // Lombok @Singular adder; the collection is mapped as a whole
    @Mapping(target = "heroFactions", expression = "java(factions(entity, de.paladinsinn.torg.dcis.data.model.CampaignSide.HERO))")
    @Mapping(target = "villainFactions", expression = "java(factions(entity, de.paladinsinn.torg.dcis.data.model.CampaignSide.VILLAIN))")
    de.paladinsinn.torg.dcis.domain.model.Campaign toDomain(de.paladinsinn.torg.dcis.data.model.Campaign entity);

    /**
     * @param campaign the campaign.
     * @param entity   the new or stored entity to fill.
     */
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "factions", ignore = true) // replaced by transfer(...)
    void update(de.paladinsinn.torg.dcis.domain.model.Campaign campaign,
                @MappingTarget de.paladinsinn.torg.dcis.data.model.Campaign entity);

    /**
     * Fills the entity; only the factions that changed are written, so the change log shows only them.
     *
     * @param campaign the campaign.
     * @param entity   the new or stored entity to fill.
     */
    default void transfer(final de.paladinsinn.torg.dcis.domain.model.Campaign campaign,
                          final de.paladinsinn.torg.dcis.data.model.Campaign entity) {
        update(campaign, entity);
        Set<CampaignFaction> wanted = new HashSet<>();
        campaign.getHeroFactions().forEach(slug -> wanted.add(new CampaignFaction(slug, CampaignSide.HERO)));
        campaign.getVillainFactions().forEach(slug -> wanted.add(new CampaignFaction(slug, CampaignSide.VILLAIN)));
        entity.getFactions().retainAll(wanted);
        entity.getFactions().addAll(wanted);
    }

    /**
     * @param entity the entity.
     * @param side   the side.
     * @return the slugs of the factions of the side, sorted.
     */
    default Set<String> factions(final de.paladinsinn.torg.dcis.data.model.Campaign entity, final CampaignSide side) {
        return entity.getFactions().stream().filter(row -> row.getSide() == side).map(CampaignFaction::getFaction).sorted()
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
