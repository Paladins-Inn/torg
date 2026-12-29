/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.mapper;

import de.paladinsinn.torg.dcis.api.dto.ArbitrationBlockDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationConcludeDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationDetailDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationPageDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationPartyDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationSubjectDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationSummaryDto;
import de.paladinsinn.torg.dcis.api.dto.ArbitrationWriteDto;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationShown;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Maps between the domain arbitration and the DTOs of the REST API (ADR-014, ADR-060). Timestamps leave the API in UTC
 * as {@link Instant}; parties and blocklist are sorted, so that the representation is stable.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ArbitrationApiMapper {
    /**
     * @param arbitration the arbitration.
     * @return the list representation.
     */
    @Mapping(target = "concluded", expression = "java(arbitration.isConcluded())")
    @Mapping(target = "created", expression = "java(utc(arbitration.getCreated()))")
    @Mapping(target = "modified", expression = "java(utc(arbitration.getModified()))")
    @Mapping(target = "deleted", expression = "java(arbitration.isDeleted())")
    @Mapping(target = "deletedAt", expression = "java(utc(arbitration.getDeleted()))")
    ArbitrationSummaryDto toSummary(Arbitration arbitration);

    /**
     * @param arbitration the arbitration.
     * @return the detail representation.
     */
    @Mapping(target = "judgeAssignedAt", expression = "java(utc(arbitration.getJudgeAssignedAt()))")
    @Mapping(target = "concluded", expression = "java(arbitration.isConcluded())")
    @Mapping(target = "parties", expression = "java(parties(arbitration.getParties()))")
    @Mapping(target = "blocklist", expression = "java(blocklist(arbitration.getBlocklist()))")
    @Mapping(target = "created", expression = "java(utc(arbitration.getCreated()))")
    @Mapping(target = "modified", expression = "java(utc(arbitration.getModified()))")
    @Mapping(target = "deleted", expression = "java(arbitration.isDeleted())")
    @Mapping(target = "deletedAt", expression = "java(utc(arbitration.getDeleted()))")
    ArbitrationDetailDto toDetail(Arbitration arbitration);

    /**
     * @param subject the subject.
     * @return its representation.
     */
    ArbitrationSubjectDto toSubject(ArbitrationSubject subject);

    /**
     * @param subject the representation of a subject.
     * @return the subject.
     */
    ArbitrationSubject toSubject(ArbitrationSubjectDto subject);

    /**
     * @param page the page of arbitrations.
     * @return the page representation.
     */
    default ArbitrationPageDto toPage(final Page<Arbitration> page) {
        return new ArbitrationPageDto(page.content().stream().map(this::toSummary).toList(), page.page(), page.size(),
                page.totalElements(), page.totalPages());
    }

    /**
     * The draft of a new arbitration: name, claim, and subject of the body; the use case sets everything else.
     *
     * @param dto the submitted fields.
     * @return the draft.
     */
    default Arbitration toDraft(final ArbitrationWriteDto dto) {
        return Arbitration.builder().name(dto.name()).claim(dto.claim())
                .subject(dto.subject() == null ? null : toSubject(dto.subject())).build();
    }

    /**
     * @param expected what the caller read; {@code null} if the body does not say it.
     * @return the state that the use case compares; it matches no arbitration if the body does not say it.
     */
    default ArbitrationShown toShown(final ArbitrationConcludeDto.Expected expected) {
        return expected == null ? ArbitrationShown.NOTHING : new ArbitrationShown(expected.claim(),
                expected.parties() == null ? Set.of()
                        : expected.parties().stream().filter(Objects::nonNull).collect(Collectors.toSet()),
                expected.judgment());
    }

    /**
     * Applies the submitted fields to a stored arbitration: name and claim are replaced, the parties only if the body
     * names them.
     *
     * @param dto  the submitted fields.
     * @param base the stored arbitration.
     * @return the changed copy.
     */
    default Arbitration apply(final ArbitrationWriteDto dto, final Arbitration base) {
        Arbitration.ArbitrationBuilder builder = base.toBuilder().name(dto.name())
                .claim(dto.claim());
        if (dto.parties() != null) {
            builder.clearParties().parties(dto.parties().stream()
                    .map(party -> ArbitrationParty.of(party.profile(), party.role())).toList());
        }
        return builder.build();
    }

    /**
     * @param value a timestamp, or {@code null}.
     * @return the instant of the timestamp (UTC), or {@code null}.
     */
    default Instant utc(final OffsetDateTime value) {
        return value == null ? null : value.toInstant();
    }

    /**
     * @param parties the parties.
     * @return their representation, sorted by profile id.
     */
    default List<ArbitrationPartyDto> parties(final Set<ArbitrationParty> parties) {
        return parties.stream().sorted(Comparator.comparing(ArbitrationParty::getProfile))
                .map(party -> new ArbitrationPartyDto(party.getProfile(), party.getName(), party.getRole())).toList();
    }

    /**
     * @param blocklist the arbitration-blocklist.
     * @return its representation, sorted by the pair.
     */
    default List<ArbitrationBlockDto> blocklist(final Set<ArbitrationBlock> blocklist) {
        return blocklist.stream()
                .sorted(Comparator.comparing(ArbitrationBlock::first).thenComparing(ArbitrationBlock::second))
                .map(block -> new ArbitrationBlockDto(block.first(), block.second(), block.addedBy())).toList();
    }
}
