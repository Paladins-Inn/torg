/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.repository;

import de.paladinsinn.torg.dcis.data.model.NoteToOperatives;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

/**
 * Spring Data repository of the notes to operatives; the searches use {@link CampaignSpecifications}.
 */
public interface NoteToOperativesRepository extends JpaRepository<NoteToOperatives, UUID>, JpaSpecificationExecutor<NoteToOperatives> {
}
