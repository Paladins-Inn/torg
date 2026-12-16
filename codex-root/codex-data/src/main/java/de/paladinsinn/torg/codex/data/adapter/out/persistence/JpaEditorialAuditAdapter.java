/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.adapter.out.persistence;

import de.paladinsinn.torg.codex.data.model.EditorialAudit;
import de.paladinsinn.torg.codex.data.repository.editorial.EditorialAuditRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.UUID;

/**
 * Appends metadata-only editorial audit entries inside the caller's write transaction, so a rolled-back write
 * leaves no audit entry. No content, credential or token material is stored.
 */
@Repository
@RequiredArgsConstructor
public class JpaEditorialAuditAdapter {
    private final EditorialAuditRepository audits;
    private final Clock clock = Clock.systemUTC();

    @Transactional(propagation = Propagation.MANDATORY)
    public void append(UUID actor, String targetCategory, UUID target, String action, long resultingRevision) {
        audits.save(new EditorialAudit(actor, targetCategory, target, clock.instant(), action, resultingRevision));
    }
}
