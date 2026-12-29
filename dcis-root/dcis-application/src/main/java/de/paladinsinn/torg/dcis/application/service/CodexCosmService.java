/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.CodexCosmCommand;
import de.paladinsinn.torg.dcis.application.port.out.CosmPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Cosm;
import de.paladinsinn.torg.dcis.domain.model.FactionNamingPolicy;
import de.paladinsinn.torg.dcis.domain.model.FactionSlug;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;

/** Takes over the cosms of the Torg Codex (ADR-003, ADR-043). */
@Slf4j
@RequiredArgsConstructor
public class CodexCosmService implements CodexCosmCommand {
    @NonNull
    private final CosmPersistencePort persistence;
    @NonNull
    private final Clock clock;

    @Override
    public void takeOver(final Cosm source, final boolean deleted) {
        Optional<Cosm> stored = persistence.findById(source.id());
        Long known = stored.map(Cosm::codexRevision).orElse(null);
        if (known != null && known > source.codexRevision()) {
            log.debug("Outdated cosm of the Torg Codex ignored. cosm={}, revision={}, known={}", source.id(),
                    source.codexRevision(), known);
            return;
        }
        if (stored.isEmpty() && persistence.findBySlug(source.slug()).isPresent()) {
            log.warn("Cosm of the Torg Codex refused: another cosm has the slug. cosm={}, slug={}", source.id(),
                    source.slug());
            return;
        }
        if (!FactionSlug.isValid(source.slug()) || source.name().isBlank()
                || source.name().length() > FactionNamingPolicy.NAME_MAX_LENGTH) {
            log.warn("Cosm of the Torg Codex refused: data is invalid. cosm={}", source.id());
            return;
        }
        OffsetDateTime since = stored.map(Cosm::deleted).orElse(null);
        OffsetDateTime deletion = since == null ? OffsetDateTime.now(clock) : since;
        Cosm changed = new Cosm(source.id(), stored.map(Cosm::slug).orElse(source.slug()), source.name(),
                deleted ? deletion : null, source.codexRevision());
        if (stored.filter(changed::equals).isEmpty()) {
            persistence.save(changed);
            log.info("Cosm of the Torg Codex taken over. cosm={}, slug={}, deleted={}", changed.id(), changed.slug(),
                    deleted);
        }
    }
}
