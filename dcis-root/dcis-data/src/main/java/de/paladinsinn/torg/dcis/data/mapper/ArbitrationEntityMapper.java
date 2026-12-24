/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.mapper;

import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

/**
 * Maps arbitrations between the domain model and the JPA entities (ADR-014). Domain and entity classes share their
 * simple names, so fully qualified names are used. The display names of the domain model are not mapped: the adapter
 * fills them from the user profiles.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ArbitrationEntityMapper {
    /**
     * @param entity the entity.
     * @return the domain model, without display names.
     */
    @Mapping(target = "subject", expression = "java(subjectOf(entity))")
    @Mapping(target = "judgeName", ignore = true)
    @Mapping(target = "startedByName", ignore = true)
    @Mapping(target = "party", ignore = true) // Lombok @Singular adder; the collection is mapped as a whole
    @Mapping(target = "block", ignore = true) // Lombok @Singular adder; the collection is mapped as a whole
    de.paladinsinn.torg.dcis.domain.model.Arbitration toDomain(de.paladinsinn.torg.dcis.data.model.Arbitration entity);

    /**
     * @param model the domain model.
     * @return a new, not yet persisted entity.
     */
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "historyEntries", ignore = true) // written by the history service, never loaded (ADR-053)
    @Mapping(target = "subjectType", source = "subject.type")
    @Mapping(target = "subjectId", source = "subject.id")
    @Mapping(target = "subjectFirst", source = "subject.first")
    @Mapping(target = "subjectSecond", source = "subject.second")
    de.paladinsinn.torg.dcis.data.model.Arbitration toEntity(de.paladinsinn.torg.dcis.domain.model.Arbitration model);

    /**
     * Transfers the domain state into an already persisted entity; id, version, and creation time are kept. The
     * subject never changes, but it is transferred for completeness.
     *
     * @param model  the domain model.
     * @param entity the persisted entity.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "created", ignore = true)
    @Mapping(target = "historyEntries", ignore = true) // written by the history service, never loaded (ADR-053)
    @Mapping(target = "subjectType", source = "subject.type")
    @Mapping(target = "subjectId", source = "subject.id")
    @Mapping(target = "subjectFirst", source = "subject.first")
    @Mapping(target = "subjectSecond", source = "subject.second")
    void update(de.paladinsinn.torg.dcis.domain.model.Arbitration model,
                @MappingTarget de.paladinsinn.torg.dcis.data.model.Arbitration entity);

    /**
     * @param party the stored party.
     * @return the domain party, without display name.
     */
    @Mapping(target = "name", ignore = true)
    de.paladinsinn.torg.dcis.domain.model.ArbitrationParty toDomain(
            de.paladinsinn.torg.dcis.data.model.ArbitrationParty party);

    /**
     * @param party the domain party.
     * @return the stored party.
     */
    de.paladinsinn.torg.dcis.data.model.ArbitrationParty toEntity(
            de.paladinsinn.torg.dcis.domain.model.ArbitrationParty party);

    /**
     * @param block the stored entry.
     * @return the domain entry.
     */
    default de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock toDomain(
            final de.paladinsinn.torg.dcis.data.model.ArbitrationBlock block) {
        return new de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock(
                block.getFirst(), block.getSecond(), block.getAddedBy());
    }

    /**
     * @param block the domain entry.
     * @return the stored entry.
     */
    @Mapping(target = "first", source = "first")
    de.paladinsinn.torg.dcis.data.model.ArbitrationBlock toEntity(
            de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock block);

    /**
     * @param entity the entity.
     * @return the subject of the arbitration.
     */
    default ArbitrationSubject subjectOf(final de.paladinsinn.torg.dcis.data.model.Arbitration entity) {
        return new ArbitrationSubject(entity.getSubjectType(), entity.getSubjectId(), entity.getSubjectFirst(),
                entity.getSubjectSecond());
    }
}
