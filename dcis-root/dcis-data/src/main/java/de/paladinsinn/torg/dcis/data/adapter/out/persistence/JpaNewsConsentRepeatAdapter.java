/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.out.NewsConsentRepeatPort;
import de.paladinsinn.torg.dcis.data.model.NewsConsentRepeat;
import de.paladinsinn.torg.dcis.data.repository.NewsConsentRepeatRepository;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * JPA implementation of the {@link NewsConsentRepeatPort} (ADR-041). Taking a repetition is one statement with the time
 * that the caller read as its condition: of several replicas, only one takes it.
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 *
 * @author klenkes74
 * @since 4.2.0
 */
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaNewsConsentRepeatAdapter implements NewsConsentRepeatPort {
    @NonNull
    private final NewsConsentRepeatRepository repository;

    @Override
    @Transactional
    public void plan(final UUID operative, final Instant changed, final Instant next) {
        NewsConsentRepeat plan = new NewsConsentRepeat();
        plan.setOperative(operative);
        plan.setChanged(changed);
        plan.setNext(next);
        repository.saveAndFlush(plan);
    }

    @Override
    public List<UUID> findDue(final Instant now) {
        return repository.findDue(now);
    }

    @Override
    public Optional<Plan> find(final UUID operative) {
        return repository.findById(operative).map(plan -> new Plan(plan.getChanged(), plan.getNext()));
    }

    @Override
    @Transactional
    public boolean take(final UUID operative, final Instant due, final Instant next) {
        return (next == null ? repository.finish(operative, due) : repository.moveOn(operative, due, next)) > 0;
    }
}
