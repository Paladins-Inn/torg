/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.profiles;

import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileExtensionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileSearch;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The adapter of the DCIS profile port over the shared user profiles of torg-security (ADR-056, ADR-064): the
 * anti-corruption layer of the DCIS. It reads the shared profiles with the persistence port of torg-security, which
 * checks no caller, and adds the blacklists and the commander factions of the DCIS tables. A change of the blacklist or
 * the commander factions stores the DCIS rows and the shared profile with the history event of the change in the
 * transaction of the use case: the version of the shared profile grows, so a concurrent change is refused.
 *
 * <p>A search maps to the filter of torg-security: {@code everyone} lists every profile, without it only the public,
 * active profiles and the own profile of the caller; deactivated (closed) and locked profiles count only with
 * {@code includeDeleted}.</p>
 */
@Slf4j
@RequiredArgsConstructor
public class SharedUserProfileDirectory implements UserProfilePersistencePort {
    private static final Comparator<UserProfile> BY_NAME = Comparator.comparing(
            (UserProfile profile) -> Objects.requireNonNullElse(profile.getName(), ""), String.CASE_INSENSITIVE_ORDER)
            .thenComparing(UserProfile::getId);

    @NonNull
    private final de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort profiles;
    @NonNull
    private final ProfileHistoryPersistencePort history;
    @NonNull
    private final UserProfileExtensionPersistencePort extensions;
    @NonNull
    private final Clock clock;

    @Override
    public Optional<UserProfile> findById(final UUID id) {
        return profiles.findById(id).map(this::toDcis);
    }

    @Override
    public Optional<UserProfile> findByIdentity(final String issuer, final String subject) {
        return profiles.findByIdentity(issuer, subject).map(this::toDcis);
    }

    @Override
    public Optional<UserProfile> findByUserName(final String userName) {
        return profiles.findByUserName(userName).map(this::toDcis);
    }

    @Override
    public List<UserProfile> findAllById(final Collection<UUID> ids) {
        List<de.paladinsinn.torg.core.security.domain.UserProfile> found = new LinkedHashSet<>(ids).stream()
                .filter(Objects::nonNull)
                .map(profiles::findById).flatMap(Optional::stream).toList();
        return toDcis(found).stream().sorted(BY_NAME).toList();
    }

    @Override
    public Page<UserProfile> find(final UserProfileSearch search, final PageRequest request) {
        de.paladinsinn.torg.core.security.application.port.in.Page<
                de.paladinsinn.torg.core.security.domain.UserProfile> page = profiles.find(filterOf(search),
                new de.paladinsinn.torg.core.security.application.port.in.PageRequest(request.page(), request.size()));
        return new Page<>(toDcis(page.content()), page.page(), page.size(), page.totalElements());
    }

    @Override
    public List<UserProfile> findAll(final UserProfileSearch search) {
        UserProfileFilter filter = filterOf(search);
        int size = de.paladinsinn.torg.core.security.application.port.in.PageRequest.MAX_SIZE;
        List<de.paladinsinn.torg.core.security.domain.UserProfile> result = new ArrayList<>();
        de.paladinsinn.torg.core.security.application.port.in.Page<
                de.paladinsinn.torg.core.security.domain.UserProfile> page;
        int number = 0;
        do {
            page = profiles.find(filter,
                    new de.paladinsinn.torg.core.security.application.port.in.PageRequest(number++, size));
            result.addAll(page.content());
        } while (page.content().size() == size && result.size() < page.totalElements());
        return toDcis(result);
    }

    @Override
    public UserProfile save(final UserProfile profile, final HistoryEntry entry) {
        de.paladinsinn.torg.core.security.domain.UserProfile stored = profiles.findById(profile.getId())
                .orElseThrow(() -> new NoSuchElementException("No user profile " + profile.getId()));
        Long read = profile.getVersion() == null ? stored.getVersion() : Long.valueOf(profile.getVersion());
        extensions.replaceBlacklist(profile.getId(), profile.getBlacklist());
        extensions.replaceCommanderFactions(profile.getId(), profile.getCommanderFactions());
        de.paladinsinn.torg.core.security.domain.UserProfile saved;
        try {
            saved = profiles.save(stored.toBuilder().version(read).modified(clock.instant()).build(), eventOf(entry));
        } catch (de.paladinsinn.torg.core.security.application.port.in.ConcurrentChangeException concurrent) {
            log.info("DCIS data of user profile not stored: changed concurrently. profile={}", profile.getId());
            throw new ConcurrentChangeException(HistoryOwnerType.USER_PROFILE, profile.getId(), profile.getVersion(),
                    stored.getVersion() == null ? null : Math.toIntExact(stored.getVersion()));
        }
        log.debug("DCIS data of user profile stored. profile={}, version={}", profile.getId(), saved.getVersion());
        return SharedUserProfiles.toDcis(saved, profile.getBlacklist(), profile.getCommanderFactions());
    }

    /**
     * The history entry of the DCIS becomes an event of the history of the shared profile: its type is the visibility
     * of ADR-053, its creator and text stay.
     */
    private static ProfileHistoryEvent eventOf(final HistoryEntry entry) {
        return new ProfileHistoryEvent(entry.getId(), entry.getOwnerId(), entry.getCreator(),
                ProfileHistoryType.MODIFIED, entry.getData(), entry.getCreated().toInstant(),
                HistoryVisibility.valueOf(entry.getType().name()));
    }

    private UserProfileFilter filterOf(final UserProfileSearch search) {
        String role = search.role() == null ? null : search.role().getGroup();
        UserProfileFilter all = new UserProfileFilter(role, null, search.includeDeleted(), search.includeDeleted());
        if (search.everyone()) {
            return all;
        }
        UUID own = search.ownIssuer() == null || search.ownSubject() == null ? null
                : profiles.findByIdentity(search.ownIssuer(), search.ownSubject())
                        .map(de.paladinsinn.torg.core.security.domain.UserProfile::getId).orElse(null);
        return all.publicFor(own);
    }

    private UserProfile toDcis(final de.paladinsinn.torg.core.security.domain.UserProfile shared) {
        return toDcis(List.of(shared)).getFirst();
    }

    private List<UserProfile> toDcis(final List<de.paladinsinn.torg.core.security.domain.UserProfile> shared) {
        List<UUID> ids = shared.stream().map(de.paladinsinn.torg.core.security.domain.UserProfile::getId).toList();
        Map<UUID, Set<UUID>> blacklists = extensions.blacklists(ids);
        Map<UUID, Set<String>> factions = extensions.commanderFactions(ids);
        return shared.stream().map(profile -> SharedUserProfiles.toDcis(profile,
                blacklists.getOrDefault(profile.getId(), Set.of()),
                factions.getOrDefault(profile.getId(), Set.of()))).toList();
    }
}
