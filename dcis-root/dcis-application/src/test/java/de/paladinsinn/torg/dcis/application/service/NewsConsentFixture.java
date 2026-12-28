/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.NewsConsentEvidenceFilter;
import de.paladinsinn.torg.dcis.application.port.out.NewsConsentDeclarationPort;
import de.paladinsinn.torg.dcis.application.port.out.NewsConsentEvidencePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.NewsConsentRepeatPort;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentDeclaration;
import de.paladinsinn.torg.dcis.domain.model.NewsConsentEvidence;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** The driven ports of the consents in memory (ADR-041), with the conditions of the database. */
class NewsConsentFixture implements NewsConsentEvidencePersistencePort, NewsConsentRepeatPort,
        NewsConsentDeclarationPort {
    final Map<UUID, NewsConsentEvidence> evidences = new LinkedHashMap<>();
    final Map<UUID, Plan> plans = new HashMap<>();
    final Set<UUID> closedProfiles = new HashSet<>();
    String version = "2026-12-28";
    RuntimeException failure;

    private void failIfWanted() {
        if (failure != null) {
            throw failure;
        }
    }

    List<NewsConsentEvidence> all() {
        return new ArrayList<>(evidences.values());
    }

    @Override
    public boolean lockOpenProfile(final UUID profile) {
        return !closedProfiles.contains(profile);
    }

    @Override
    public void add(final NewsConsentEvidence evidence) {
        failIfWanted();
        evidences.put(evidence.getId(), evidence);
    }

    @Override
    public int end(final UUID operative, final OffsetDateTime ended) {
        failIfWanted();
        List<NewsConsentEvidence> open = all().stream()
                .filter(found -> found.getOperative().equals(operative) && found.getEnded() == null).toList();
        open.forEach(found -> evidences.put(found.getId(), found.toBuilder().ended(ended).build()));
        return open.size();
    }

    @Override
    public Page<NewsConsentEvidence> find(final NewsConsentEvidenceFilter filter, final PageRequest request) {
        return new Page<>(all(), request.page(), request.size(), evidences.size());
    }

    @Override
    public boolean setHold(final UUID id, final OffsetDateTime held) {
        NewsConsentEvidence found = evidences.get(id);
        if (found == null || found.isHeld() == (held != null)) {
            return false;
        }
        evidences.put(id, found.toBuilder().heldSince(held).build());
        return true;
    }

    @Override
    public boolean exists(final UUID id) {
        return evidences.containsKey(id);
    }

    @Override
    public int startRetention(final UUID profile, final OffsetDateTime deleted, final OffsetDateTime deleteAfter) {
        List<NewsConsentEvidence> own = all().stream().filter(found -> found.getProfile().equals(profile)).toList();
        own.forEach(found -> evidences.put(found.getId(),
                found.toBuilder().profileDeleted(deleted).deleteAfter(deleteAfter).build()));
        return own.size();
    }

    @Override
    public List<UUID> findDue(final OffsetDateTime now) {
        return all().stream().filter(found -> isDue(found, now)).map(NewsConsentEvidence::getId).toList();
    }

    private static boolean isDue(final NewsConsentEvidence evidence, final OffsetDateTime now) {
        return evidence.getDeleteAfter() != null && !evidence.getDeleteAfter().isAfter(now) && !evidence.isHeld();
    }

    @Override
    public boolean deleteDue(final UUID id, final OffsetDateTime now) {
        return evidences.containsKey(id) && isDue(evidences.get(id), now) && evidences.remove(id) != null;
    }

    @Override
    public void plan(final UUID operative, final Instant changed, final Instant next) {
        plans.put(operative, new Plan(changed, next));
    }

    /** The operatives with a consent. */
    Set<UUID> consented = Set.of();

    @Override
    public int planAll(final Instant now) {
        consented.forEach(operative -> plan(operative, now, now));
        return consented.size();
    }

    @Override
    public List<UUID> findDue(final Instant now) {
        return plans.entrySet().stream().filter(plan -> !plan.getValue().next().isAfter(now)).map(Map.Entry::getKey)
                .toList();
    }

    @Override
    public Optional<Plan> find(final UUID operative) {
        return Optional.ofNullable(plans.get(operative));
    }

    @Override
    public boolean take(final UUID operative, final Instant due, final Instant next) {
        Plan plan = plans.get(operative);
        if (plan == null || !plan.next().equals(due)) {
            return false;
        }
        if (next == null) {
            plans.remove(operative);
        } else {
            plans.put(operative, new Plan(plan.changed(), next));
        }
        return true;
    }

    @Override
    public String presentVersion() {
        return version;
    }

    @Override
    public Optional<NewsConsentDeclaration> find(final String wanted, final String language) {
        return Set.of("en", "de").contains(language)
                ? Optional.of(new NewsConsentDeclaration(wanted, language, List.of("Text " + wanted + " " + language)))
                : Optional.empty();
    }
}
