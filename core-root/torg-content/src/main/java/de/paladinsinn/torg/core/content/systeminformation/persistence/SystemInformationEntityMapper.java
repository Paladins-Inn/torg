/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation.persistence;

import de.paladinsinn.torg.core.domain.systeminformation.SystemInformation;
import org.mapstruct.Mapper;

/** Converts between the domain {@link SystemInformation} and the {@link SystemInformationEntity} (ADR-014). */
@Mapper(componentModel = "spring")
public interface SystemInformationEntityMapper {
    SystemInformation toDomain(SystemInformationEntity entity);

    SystemInformationEntity toEntity(SystemInformation message);
}
