/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.repository.editorial;

import de.paladinsinn.torg.codex.data.model.EditorialAudit;
import org.springframework.data.repository.Repository;

import java.util.UUID;

/** Append-only from the application; only account retention deletes via the cascading FK. */
public interface EditorialAuditRepository extends Repository<EditorialAudit, Long> {
    EditorialAudit save(EditorialAudit audit);
    long countByActorId(UUID actorId);
}
