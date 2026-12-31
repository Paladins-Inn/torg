/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.out.BriefingHandlerBlockPersistencePort;
import de.paladinsinn.torg.dcis.data.mapper.BriefingHandlerBlockEntityMapper;
import de.paladinsinn.torg.dcis.data.model.BriefingHandlerBlock;
import de.paladinsinn.torg.dcis.data.repository.BriefingHandlerBlockRepository;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA implementation of the {@link BriefingHandlerBlockPersistencePort}: the handlers blocked from the briefings
 * (ADR-056). One entity after the other, never a bulk statement.
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 *
 * @author klenkes74
 * @since 5.0.1
 */
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaBriefingHandlerBlockAdapter implements BriefingHandlerBlockPersistencePort {
    @NonNull
    private final BriefingHandlerBlockRepository repository;
    @NonNull
    private final BriefingHandlerBlockEntityMapper mapper;

    @Override
    public List<de.paladinsinn.torg.dcis.domain.model.BriefingHandlerBlock> findByBriefing(final UUID briefing) {
        return repository.findByBriefingOrderByCreatedAscHandlerAsc(briefing).stream().map(mapper::toDomain).toList();
    }

    @Override
    @Transactional
    public boolean save(final de.paladinsinn.torg.dcis.domain.model.BriefingHandlerBlock block) {
        if (repository.existsById(new BriefingHandlerBlock.Key(block.briefing(), block.handler()))) {
            return false;
        }
        repository.save(mapper.toEntity(block));
        log.debug("Handler block stored. briefing={}, handler={}", block.briefing(), block.handler());
        return true;
    }

    @Override
    @Transactional
    public boolean delete(final UUID briefing, final UUID handler) {
        Optional<BriefingHandlerBlock> stored = repository.findById(new BriefingHandlerBlock.Key(briefing, handler));
        stored.ifPresent(repository::delete);
        log.debug("Handler block removed. briefing={}, handler={}, found={}", briefing, handler, stored.isPresent());
        return stored.isPresent();
    }
}
