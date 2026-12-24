/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.mapper;

import de.paladinsinn.torg.dcis.data.model.DecisionPointFaction;
import de.paladinsinn.torg.dcis.domain.model.FactionAward;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Maps decision points between the domain model and the JPA entities (ADR-014, ADR-062). The entity keeps the factions
 * and the awards of the latest rating in one collection: a faction row carries the XP and the balance after the booking
 * once the decision point is rated. Domain and entity classes share their simple names, so fully qualified names are
 * used.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface DecisionPointEntityMapper {
    /**
     * @param entity the entity.
     * @return the domain model.
     */
    @Mapping(target = "faction", ignore = true) // Lombok @Singular adder; the collection is mapped as a whole
    @Mapping(target = "award", ignore = true) // Lombok @Singular adder; the collection is mapped as a whole
    @Mapping(target = "factions", expression = "java(factionSlugs(entity))")
    @Mapping(target = "awards", expression = "java(awards(entity))")
    de.paladinsinn.torg.dcis.domain.model.DecisionPoint toDomain(
            de.paladinsinn.torg.dcis.data.model.DecisionPoint entity);

    /**
     * @param model the domain model.
     * @return a new, not yet persisted entity.
     */
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "historyEntries", ignore = true) // written by the history service, never loaded (ADR-053)
    @Mapping(target = "factions", expression = "java(factionRows(model))")
    de.paladinsinn.torg.dcis.data.model.DecisionPoint toEntity(de.paladinsinn.torg.dcis.domain.model.DecisionPoint model);

    /**
     * Transfers the domain state, without the factions, into an already persisted entity; id, version, and creation
     * time are kept. {@link #transfer} adds the factions.
     *
     * @param model  the domain model.
     * @param entity the persisted entity.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "created", ignore = true)
    @Mapping(target = "historyEntries", ignore = true) // written by the history service, never loaded (ADR-053)
    @Mapping(target = "factions", ignore = true) // replaced by transfer(...)
    void update(de.paladinsinn.torg.dcis.domain.model.DecisionPoint model,
                @MappingTarget de.paladinsinn.torg.dcis.data.model.DecisionPoint entity);

    /**
     * Transfers the whole domain state, the factions and awards included, into an already persisted entity.
     *
     * @param model  the domain model.
     * @param entity the persisted entity.
     */
    default void transfer(final de.paladinsinn.torg.dcis.domain.model.DecisionPoint model,
                          final de.paladinsinn.torg.dcis.data.model.DecisionPoint entity) {
        update(model, entity);
        entity.getFactions().clear();
        entity.getFactions().addAll(factionRows(model));
    }

    /**
     * @param entity the entity.
     * @return the slugs of its factions.
     */
    default Set<String> factionSlugs(final de.paladinsinn.torg.dcis.data.model.DecisionPoint entity) {
        return entity.getFactions().stream().map(DecisionPointFaction::getFaction).sorted()
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /**
     * @param entity the entity.
     * @return the awards of the latest rating in the order of the faction slugs; empty while unrated.
     */
    default List<FactionAward> awards(final de.paladinsinn.torg.dcis.data.model.DecisionPoint entity) {
        if (entity.getRated() == null) {
            return List.of();
        }
        return entity.getFactions().stream()
                .filter(row -> row.getXp() != null)
                .sorted(Comparator.comparing(DecisionPointFaction::getFaction))
                .map(row -> new FactionAward(row.getFaction(), row.getXp(),
                        row.getBalanceAfter() == null ? 0 : row.getBalanceAfter()))
                .toList();
    }

    /**
     * @param model the domain model.
     * @return one row per faction, with the XP and the balance of the award of the faction, if there is one.
     */
    default Set<DecisionPointFaction> factionRows(final de.paladinsinn.torg.dcis.domain.model.DecisionPoint model) {
        Set<DecisionPointFaction> result = new LinkedHashSet<>();
        for (String slug : model.getFactions()) {
            DecisionPointFaction row = new DecisionPointFaction();
            row.setFaction(slug);
            model.award(slug).ifPresent(award -> {
                row.setXp(award.xp());
                row.setBalanceAfter(award.balanceAfter());
            });
            result.add(row);
        }
        return result;
    }
}
