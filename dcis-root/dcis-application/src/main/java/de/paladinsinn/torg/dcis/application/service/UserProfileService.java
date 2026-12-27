/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationBlacklistNotice;
import de.paladinsinn.torg.dcis.application.port.in.BlacklistEntry;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.InvalidUserProfileException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileVisibility;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileSearch;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.UserProfileDataEvent;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserProfilePolicy;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The use cases of the user profiles that only the DCIS has (ADR-056, ADR-064): reading the DCIS read model of the
 * profiles, the blacklist, and the commander factions.
 *
 * <p>The shared user profiles of {@code torg-security} own the profiles: the login, the name, the visibility, the time
 * zone, the roles and their synchronisation with the identity provider, the lifecycle, the API keys, and the Discord
 * link. Its events of a lost role {@code judge} reach the arbitrations through the event adapter of the DCIS (ADR-060).
 * The visibility rules of this service are those of ADR-056, which {@code torg-security} applies with the DCIS
 * configuration as well ({@link UserProfileVisibility}). Every change publishes the domain event
 * {@link UserProfileDataEvent} in the transaction of the change; the history recorder writes its entry into the history
 * of the shared profile in the same transaction (ADR-053). Logs carry ids only, never names or email addresses (data
 * protection concept).</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Slf4j
@RequiredArgsConstructor
public class UserProfileService implements UserProfileQuery, UserProfileCommand {
    private static final Comparator<UserProfile> BY_NAME = Comparator.comparing(
            (UserProfile profile) -> Objects.requireNonNullElse(profile.getName(), ""), String.CASE_INSENSITIVE_ORDER)
            .thenComparing(UserProfile::getId);

    @NonNull
    private final UserProfilePersistencePort persistence;
    @NonNull
    private final UserProfilePolicy policy;
    /** The domain events of the changes; their listeners write the history (ADR-053). */
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final Clock clock;
    @NonNull
    private final CatalogReferencePort catalog;
    /** Notes a new blacklist entry in the arbitrations; {@link ArbitrationBlacklistNotice#NONE} without arbitrations. */
    @NonNull
    private final ArbitrationBlacklistNotice arbitrations;

    /**
     * The use cases without arbitrations: a new blacklist entry reaches no arbitration.
     *
     * @param persistence the directory of the profiles.
     * @param policy      the DCIS rules of the profiles.
     * @param events      the domain events of the changes.
     * @param clock       the clock.
     * @param catalog     the known factions.
     */
    // Explicit constructor: it delegates to the generated constructor with a notice that notes nothing.
    public UserProfileService(
            final UserProfilePersistencePort persistence, final UserProfilePolicy policy, final DcisEventPort events,
            final Clock clock, final CatalogReferencePort catalog) {
        this(persistence, policy, events, clock, catalog, ArbitrationBlacklistNotice.NONE);
    }

    @Override
    public UserProfile get(final UUID id, final OperativeCaller caller) {
        return requireVisible(id, caller);
    }

    @Override
    public Optional<UserProfile> findOwn(final OperativeCaller caller) {
        if (caller.isAnonymous() || caller.issuer() == null || caller.subject() == null) {
            return Optional.empty();
        }
        return persistence.findByIdentity(caller.issuer(), caller.subject());
    }

    @Override
    public Page<UserProfile> list(final UserProfileFilter filter, final PageRequest request,
                                  final OperativeCaller caller) {
        boolean everyone = UserProfileVisibility.managesAll(caller);
        if (filter.includeDeleted() && !UserProfileVisibility.listsDeleted(caller)) {
            log.info("User profile list denied: deactivated profiles requested. caller={}", caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
        UserProfileSearch search = new UserProfileSearch(filter.role(), everyone, caller.issuer(), caller.subject(),
                filter.includeDeleted());
        Page<UserProfile> result = persistence.find(search, request);
        log.debug("Loaded page of user profiles. role={}, everyone={}, includeDeleted={}, page={}/{}, total={}",
                filter.role(), everyone, filter.includeDeleted(), result.page(), result.totalPages(),
                result.totalElements());
        return result;
    }

    @Override
    public List<BlacklistEntry> blacklisted(final UUID id, final OperativeCaller caller) {
        UserProfile profile = requireManaged(id, caller);
        return entries(persistence.findAllById(profile.getBlacklist()), caller);
    }

    @Override
    public List<UUID> arbitrationsKeepingJudge(
            final UUID id, final Collection<UUID> blocked, final OperativeCaller caller) {
        requireVisible(id, caller);
        return arbitrations.affected(id, blocked);
    }

    @Override
    public List<BlacklistEntry> blacklistCandidates(final UUID id, final OperativeCaller caller) {
        UserProfile profile = requireManaged(id, caller);
        Map<UUID, UserProfile> result = new LinkedHashMap<>();
        persistence.findAll(new UserProfileSearch(null, UserProfileVisibility.managesAll(caller), caller.issuer(),
                        caller.subject(), false))
                .forEach(candidate -> result.put(candidate.getId(), candidate));
        persistence.findAllById(profile.getBlacklist()).forEach(blocked -> result.put(blocked.getId(), blocked));
        result.remove(id);
        return entries(result.values(), caller);
    }

    /**
     * Names only the profiles the caller may see; the others carry their id only and follow at the end, ordered by id,
     * so not even their position reveals their name (ADR-056).
     */
    private static List<BlacklistEntry> entries(final Collection<UserProfile> profiles, final OperativeCaller caller) {
        List<BlacklistEntry> visible = sorted(profiles.stream()
                .filter(profile -> UserProfileVisibility.sees(caller, profile)).toList()).stream()
                .map(profile -> new BlacklistEntry(profile.getId(), profile.getName())).toList();
        List<BlacklistEntry> hidden = profiles.stream()
                .filter(profile -> !UserProfileVisibility.sees(caller, profile))
                .map(profile -> new BlacklistEntry(profile.getId(), null))
                .sorted(Comparator.comparing(BlacklistEntry::id)).toList();
        List<BlacklistEntry> result = new ArrayList<>(visible);
        result.addAll(hidden);
        return List.copyOf(result);
    }

    @Override
    public UserProfile updateBlacklist(final UUID id, final Set<UUID> blacklist, final Integer version,
                                       final String historyEntry, final OperativeCaller caller) {
        log.debug("Changing blacklist of user profile. profile={}, caller={}", id, caller.logId());
        UserProfile stored = requireManaged(id, caller);
        checkVersion(stored, version);

        UserProfile toSave = stored.toBuilder().blacklist(blacklist == null ? Set.of() : Set.copyOf(blacklist))
                .build();
        List<Violation> violations = new ArrayList<>(policy.violationsOf(toSave));
        // Only profiles the caller may see, or that are blocked already, count as known: any other id is rejected like
        // an unknown one, so the answer never reveals a profile the caller may not see (ADR-056).
        Set<UUID> known = persistence.findAllById(toSave.getBlacklist()).stream()
                .filter(blocked -> UserProfileVisibility.sees(caller, blocked)
                        || stored.getBlacklist().contains(blocked.getId()))
                .map(UserProfile::getId)
                .collect(Collectors.toSet());
        toSave.getBlacklist().stream().filter(blocked -> !known.contains(blocked)).sorted()
                .forEach(blocked -> violations.add(Violation.of("blacklist", UserProfilePolicy.UNKNOWN_USER, blocked)));
        violations.addAll(HistoryEntry.violationsOf("historyEntry", historyEntry));
        reject(id, violations);

        UserProfile result = persistence.save(toSave);
        events.publish(new UserProfileDataEvent(DcisChange.UPDATED, result, EventHistory.of(caller.profileId(),
                historyEntry, HistoryEntries.change(UserProfileQuery.historyOwner(toSave), HistoryAction.MODIFIED))));
        Set<UUID> added = new HashSet<>(toSave.getBlacklist());
        added.removeAll(stored.getBlacklist());
        int kept = added.isEmpty() ? 0 : arbitrations.judgesStay(caller, id, added).size();
        log.info("Blacklist of user profile changed. profile={}, caller={}, arbitrationsKeepingJudge={}", id,
                caller.logId(), kept);
        return result;
    }

    @Override
    public UserProfile updateCommanderFactions(
            final UUID id, final Set<String> factionSlugs, final Integer version, final OperativeCaller caller) {
        log.debug("Changing commander factions of user profile. profile={}, factions={}, caller={}",
                id, factionSlugs, caller.logId());
        UserProfile stored = require(id);
        if (!UserProfileVisibility.changesCommanderFactions(caller, stored)) {
            log.info("Commander factions change denied: the caller is neither owner nor admin. profile={}, caller={}",
                    id, caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        checkVersion(stored, version);
        if (!stored.hasRole(UserRole.COMMANDER)) {
            throw invalid(id, Violation.of("commanderFactions", UserProfilePolicy.COMMANDER_ROLE_REQUIRED));
        }
        Set<String> wanted = factionSlugs == null ? Set.of()
                : factionSlugs.stream().filter(Objects::nonNull).collect(Collectors.toCollection(TreeSet::new));
        wanted.stream().filter(slug -> !catalog.isKnownFaction(slug)).findFirst().ifPresent(slug -> {
            log.info("Commander factions not changed: unknown faction. profile={}, faction={}", id, slug);
            throw new UnknownFactionException(slug);
        });
        Set<String> added = new TreeSet<>(wanted);
        added.removeAll(stored.getCommanderFactions());
        Set<String> removed = new TreeSet<>(stored.getCommanderFactions());
        removed.removeAll(wanted);
        if (added.isEmpty() && removed.isEmpty()) {
            log.debug("Commander factions of user profile unchanged. profile={}", id);
            return stored;
        }
        UserProfile toSave = stored.withCommanderFactions(wanted, clock);
        UserProfile result = persistence.save(toSave);
        events.publish(new UserProfileDataEvent(DcisChange.UPDATED, result, EventHistory.of(caller.profileId(), null,
                HistoryEntries.commanderFactions(id, added, removed))));
        log.info("Commander factions of user profile changed. profile={}, added={}, removed={}, caller={}",
                id, added, removed, caller.logId());
        return result;
    }

    private UserProfile require(final UUID id) {
        return persistence.findById(id).orElseThrow(() -> {
            log.info("User profile not found. profile={}", id);
            return new UserProfileNotFoundException(id);
        });
    }

    /** A profile that the caller may not see answers like a missing one, so the answer never reveals it. */
    private UserProfile requireVisible(final UUID id, final OperativeCaller caller) {
        UserProfile result = require(id);
        if (!UserProfileVisibility.sees(caller, result)) {
            log.info("User profile not found: not visible to the caller. profile={}, caller={}", id, caller.logId());
            throw new UserProfileNotFoundException(id);
        }
        return result;
    }

    /** A profile that the caller may not see answers like a missing one (404); a visible one may still be denied. */
    private UserProfile requireManaged(final UUID id, final OperativeCaller caller) {
        UserProfile result = requireVisible(id, caller);
        authorizeManage(result, caller);
        return result;
    }

    private static void authorizeManage(final UserProfile profile, final OperativeCaller caller) {
        if (!UserProfileVisibility.manages(caller, profile)) {
            log.info("User profile change denied: the caller neither owns nor manages it. profile={}, caller={}",
                    profile.getId(), caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), profile.getId());
        }
    }

    private static void checkVersion(final UserProfile stored, final Integer version) {
        if (version != null && !version.equals(stored.getVersion())) {
            log.info("User profile not changed: changed concurrently. profile={}, expected={}, actual={}",
                    stored.getId(), version, stored.getVersion());
            throw new ConcurrentChangeException(HistoryOwnerType.USER_PROFILE, stored.getId(), version,
                    stored.getVersion());
        }
    }

    private static void reject(final UUID id, final List<Violation> violations) {
        if (!violations.isEmpty()) {
            throw invalid(id, violations.toArray(Violation[]::new));
        }
    }

    /** The rejection of invalid data; the caller throws it, so the rejection is visible where it happens. */
    private static InvalidUserProfileException invalid(final UUID id, final Violation... violations) {
        log.info("User profile not saved: data is invalid. profile={}, errors={}", id, List.of(violations));
        return new InvalidUserProfileException(List.of(violations));
    }

    private static List<UserProfile> sorted(final Collection<UserProfile> profiles) {
        return profiles.stream().sorted(BY_NAME).toList();
    }
}
