/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.dto;
import de.paladinsinn.torg.codex.data.model.ClearanceLevel;
import java.util.List;
import de.paladinsinn.torg.codex.data.model.ClearanceLevel;
import java.util.Map;
import de.paladinsinn.torg.codex.data.model.ClearanceLevel;
import java.util.UUID;
public record CosmDetailDto(UUID id, String name, CosmRefDto cosm, ClearanceLevel clearanceLevel, List<PublicationRefDto> publications, Map<String, Integer> axioms, String text, String worldLaws) {}
