/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.security.application.port.out.LinkCodePersistencePort;
import de.paladinsinn.torg.core.security.domain.LinkCode;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;

/**
 * JPA implementation of the {@link LinkCodePersistencePort} (ADR-064). No log names a digest.
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaLinkCodePersistenceAdapter implements LinkCodePersistencePort {
    @NonNull
    private final TorgLinkCodeRepository repository;
    @NonNull
    private final LinkCodeEntityMapper mapper;

    @Override
    @Transactional
    public void replace(final LinkCode code) {
        int replaced = repository.deleteByProfile(code.profileId(), code.purpose());
        repository.saveAndFlush(mapper.toEntity(code));
        log.debug("Stored a link code. profile={}, purpose={}, replaced={}", code.profileId(), code.purpose(),
                replaced);
    }

    @Override
    public Optional<LinkCode> find(final Collection<String> digests, final String purpose) {
        if (digests.isEmpty()) {
            return Optional.empty();
        }
        return repository.findFirstByCodeDigestInAndPurpose(digests, purpose).map(mapper::toDomain);
    }

    @Override
    @Transactional
    public void delete(final LinkCode code) {
        int deleted = repository.deleteByDigest(code.codeDigest());
        log.debug("Deleted a link code. profile={}, purpose={}, deleted={}", code.profileId(), code.purpose(),
                deleted);
    }

    @Override
    @Transactional
    public int purgeExpired(final Instant now) {
        int purged = repository.deleteExpired(now);
        log.debug("Purged expired link codes. count={}", purged);
        return purged;
    }
}
