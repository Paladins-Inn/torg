/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.operations;

import de.paladinsinn.torg.codex.application.port.out.EditorialAccountLifecyclePort;
import de.paladinsinn.torg.codex.data.repository.editorial.EditorialIdentityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnNotWebApplication;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

/** Bulk repository operations never load identities, nor touch catalog rows. */
@Repository
@ConditionalOnNotWebApplication
@Transactional
@RequiredArgsConstructor
class JpaEditorialAccountLifecycle implements EditorialAccountLifecyclePort {
    private static final int RETENTION_YEARS = 3;
    private final EditorialIdentityRepository identities;

    @Override
    public int close(UUID account, Instant now) {
        return identities.close(account, now, now.atZone(ZoneOffset.UTC).plusYears(RETENTION_YEARS).toInstant());
    }

    @Override
    public int setHold(UUID account, boolean held) {
        return identities.setHold(account, held);
    }

    @Override
    public int purge(Instant now) {
        // PostgreSQL cascades the actor's audit deletion in this same transaction.
        return identities.purge(now);
    }
}
