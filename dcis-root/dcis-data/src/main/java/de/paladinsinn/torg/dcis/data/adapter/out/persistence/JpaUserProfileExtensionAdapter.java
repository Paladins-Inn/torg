/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.dcis.application.port.out.UserProfileExtensionPersistencePort;
import de.paladinsinn.torg.dcis.data.model.UserProfileBlacklistEntry;
import de.paladinsinn.torg.dcis.data.model.UserProfileCommanderFaction;
import de.paladinsinn.torg.dcis.data.repository.UserProfileBlacklistRepository;
import de.paladinsinn.torg.dcis.data.repository.UserProfileCommanderFactionRepository;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * JPA implementation of the {@link UserProfileExtensionPersistencePort}: the blacklists and the commander factions of
 * the shared user profiles (ADR-056, ADR-064).
 *
 * <p>Not final: it has to be proxied for {@link Transactional}, so it must be registered as Spring bean.</p>
 */
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaUserProfileExtensionAdapter implements UserProfileExtensionPersistencePort {
    @NonNull
    private final UserProfileBlacklistRepository blacklists;
    @NonNull
    private final UserProfileCommanderFactionRepository factions;

    @Override
    public Map<UUID, Set<UUID>> blacklists(final Collection<UUID> profiles) {
        if (profiles.isEmpty()) {
            return Map.of();
        }
        return blacklists.findByProfileIn(Set.copyOf(profiles)).stream()
                .collect(Collectors.groupingBy(UserProfileBlacklistEntry::getProfile, TreeMap::new,
                        Collectors.mapping(UserProfileBlacklistEntry::getBlocked,
                                Collectors.toCollection(TreeSet::new))));
    }

    @Override
    public Map<UUID, Set<String>> commanderFactions(final Collection<UUID> profiles) {
        if (profiles.isEmpty()) {
            return Map.of();
        }
        return factions.findByProfileIn(Set.copyOf(profiles)).stream()
                .collect(Collectors.groupingBy(UserProfileCommanderFaction::getProfile, TreeMap::new,
                        Collectors.mapping(UserProfileCommanderFaction::getFaction,
                                Collectors.toCollection(TreeSet::new))));
    }

    @Override
    public Set<String> usedCommanderFactions(final boolean everyProfile) {
        return factions.findUsed(everyProfile);
    }

    @Override
    @Transactional
    public void replaceBlacklist(final UUID profile, final Set<UUID> blocked) {
        // One entity after the other, never a bulk statement: the change log does not see bulk statements (ADR-066).
        Map<UUID, UserProfileBlacklistEntry> stored = blacklists.findByProfileIn(Set.of(profile)).stream()
                .collect(Collectors.toMap(UserProfileBlacklistEntry::getBlocked, Function.identity()));
        blacklists.deleteAll(without(stored, blocked));
        blacklists.saveAll(blocked.stream().filter(id -> !stored.containsKey(id))
                .map(id -> new UserProfileBlacklistEntry(profile, id)).toList());
        log.debug("Blacklist of user profile stored. profile={}, entries={}", profile, blocked.size());
    }

    @Override
    @Transactional
    public void replaceCommanderFactions(final UUID profile, final Set<String> slugs) {
        Map<String, UserProfileCommanderFaction> stored = factions.findByProfileIn(Set.of(profile)).stream()
                .collect(Collectors.toMap(UserProfileCommanderFaction::getFaction, Function.identity()));
        factions.deleteAll(without(stored, slugs));
        factions.saveAll(slugs.stream().filter(slug -> !stored.containsKey(slug))
                .map(slug -> new UserProfileCommanderFaction(profile, slug)).toList());
        log.debug("Commander factions of user profile stored. profile={}, factions={}", profile, slugs.size());
    }

    /** The stored entries that are not kept. */
    private static <K, E> List<E> without(final Map<K, E> stored, final Set<K> kept) {
        return stored.entrySet().stream().filter(entry -> !kept.contains(entry.getKey())).map(Map.Entry::getValue)
                .toList();
    }
}
