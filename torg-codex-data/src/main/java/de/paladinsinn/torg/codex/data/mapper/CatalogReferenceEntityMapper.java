/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.mapper;

import de.paladinsinn.torg.codex.application.port.out.CatalogEntryReference;
import de.paladinsinn.torg.codex.data.model.Cosm;
import org.mapstruct.Mapper;

/**
 * Maps catalog entities to the lightweight reference projections of the application ports.
 */
@Mapper(componentModel = "spring")
public interface CatalogReferenceEntityMapper {

    /**
     * Maps a cosm entity to its reference projection.
     *
     * @param cosm the cosm entity
     * @return the reference carrying id, name and products
     */
    CatalogEntryReference toCosmReference(Cosm cosm);
}
