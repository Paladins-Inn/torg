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
import de.paladinsinn.torg.dcis.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidUserProfileException;
import de.paladinsinn.torg.dcis.application.port.in.LoginIdentity;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.SignedIn;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.in.UserNameTakenException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileRolePolicy;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileVisibility;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileSearch;
import de.paladinsinn.torg.dcis.domain.event.JudgeRoleLost;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserProfilePolicy;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Use cases of the user profiles (ADR-056): reading and editing profiles, deactivating and restoring them, the
 * synchronization of the roles at the login, and the change of the roles at the identity provider.
 *
 * <p>The identity provider (Keycloak) leads the roles: the login copies the roles of the token into the profile, and a
 * change of the roles goes to the identity provider first and to the profile afterwards. Every change writes its
 * history entry in the transaction of the change (ADR-053). Logs carry ids and role names only, never names, email
 * addresses, or the OpenID Connect identity (data protection concept).</p>
 *
 * <p>Every change that takes the role {@code JUDGE} from a profile publishes the domain event {@link JudgeRoleLost} in
 * the transaction of the change: the resignation, a change of an admin or an orga, a reload, and the synchronisation at
 * the login. The deactivation of a judge publishes it as well. The arbitrations of the former judge then get a new
 * preceding judge (ADR-056, ADR-060).</p>
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Slf4j
@RequiredArgsConstructor
public class UserProfileService implements UserProfileQuery, UserProfileCommand, UserProfileLogin {
    /** The default text of the history entry of a change of the roles; arguments: granted and revoked roles. */
    static final String ROLES_CHANGED = "Changed roles: granted %s; revoked %s";
    /** The text of the history entry of a synchronization at the login; arguments: granted and revoked roles. */
    static final String ROLES_SYNCHRONIZED = "Synchronised roles with the identity provider: granted %s; revoked %s";
    /** The text of the history entry of a reload of the roles; arguments: granted and revoked roles. */
    static final String ROLES_RELOADED = "Reloaded roles from the identity provider: granted %s; revoked %s";
    /** The default text of the history entry of a change of the commander factions; arguments: added and removed. */
    static final String COMMANDER_FACTIONS_CHANGED = "Changed commander factions: added %s; removed %s";
    /** The text of the history entry when the owner resigns a role; argument: the role. */
    static final String ROLE_RESIGNED = "Resigned the role %s";
    /** The text of the history entry when the identity provider renamed the user. */
    static final String USER_NAME_CHANGED = "Took the user name of the identity provider";

    private static final Comparator<UserProfile> BY_NAME = Comparator.comparing(
            (UserProfile profile) -> Objects.requireNonNullElse(profile.getName(), ""), String.CASE_INSENSITIVE_ORDER)
            .thenComparing(UserProfile::getId);

    @NonNull
    private final UserProfilePersistencePort persistence;
    @NonNull
    private final IdentityProviderRolePort identityProvider;
    @NonNull
    private final UserProfilePolicy policy;
    @NonNull
    private final HistoryService history;
    @NonNull
    private final Clock clock;
    @NonNull
    private final CatalogReferencePort catalog;
    /** The publisher of the domain events; {@link DcisEventPort#NONE} without listeners. */
    @NonNull
    private final DcisEventPort events;
    /** Notes a new blacklist entry in the arbitrations; {@link ArbitrationBlacklistNotice#NONE} without arbitrations. */
    @NonNull
    private final ArbitrationBlacklistNotice arbitrations;

    /**
     * The use cases without listeners of their domain events: a lost role {@code JUDGE} reaches no arbitration.
     *
     * @param persistence      the persistence of the profiles.
     * @param identityProvider the roles at the identity provider.
     * @param policy           the rules of the profiles.
     * @param history          the history use cases.
     * @param clock            the clock.
     * @param catalog          the known factions.
     */
    // Explicit constructor: it delegates to the generated constructor with a publisher that publishes nothing.
    public UserProfileService(
            final UserProfilePersistencePort persistence, final IdentityProviderRolePort identityProvider,
            final UserProfilePolicy policy, final HistoryService history, final Clock clock,
            final CatalogReferencePort catalog) {
        this(persistence, identityProvider, policy, history, clock, catalog, DcisEventPort.NONE);
    }

    /**
     * The use cases without arbitrations: a new blacklist entry reaches no arbitration.
     *
     * @param persistence      the persistence of the profiles.
     * @param identityProvider the roles at the identity provider.
     * @param policy           the rules of the profiles.
     * @param history          the history use cases.
     * @param clock            the clock.
     * @param catalog          the known factions.
     * @param events           the publisher of the domain events.
     */
    // Explicit constructor: it delegates to the generated constructor with a notice that notes nothing.
    public UserProfileService(
            final UserProfilePersistencePort persistence, final IdentityProviderRolePort identityProvider,
            final UserProfilePolicy policy, final HistoryService history, final Clock clock,
            final CatalogReferencePort catalog, final DcisEventPort events) {
        this(persistence, identityProvider, policy, history, clock, catalog, events, ArbitrationBlacklistNotice.NONE);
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
    public UserProfile update(
            final UUID id, final UserProfileChanges changes, final String historyEntry, final OperativeCaller caller) {
        log.debug("Changing user profile. profile={}, caller={}", id, caller.logId());
        UserProfile stored = requireManaged(id, caller);
        checkVersion(stored, changes.version());

        UserProfile toSave = stored.withDetails(changes.name(), changes.publiclyVisible(), changes.blacklist(),
                changes.timeZone(), clock);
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
        violations.addAll(history.violationsOf("historyEntry", historyEntry));
        reject(id, violations);

        UserProfile result = persistence.save(toSave,
                history.entryFor(UserProfileQuery.historyOwner(toSave), HistoryAction.MODIFIED, historyEntry, caller));
        Set<UUID> added = new HashSet<>(toSave.getBlacklist());
        added.removeAll(stored.getBlacklist());
        int kept = added.isEmpty() ? 0 : arbitrations.judgesStay(caller, id, added).size();
        log.info("User profile changed. profile={}, caller={}, arbitrationsKeepingJudge={}", id, caller.logId(), kept);
        return result;
    }

    @Override
    public void delete(final UUID id, final OperativeCaller caller) {
        log.debug("Deactivating user profile. profile={}, caller={}", id, caller.logId());
        Optional<UserProfile> stored = persistence.findById(id);
        if (stored.isEmpty()) {
            log.info("User profile not deactivated: it does not exist. profile={}", id);
            return;
        }
        if (!UserProfileVisibility.sees(caller, stored.get())) {
            // A hidden profile answers like a missing one: nothing happens, and the answer reveals nothing (ADR-056).
            log.info("User profile not deactivated: not visible to the caller. profile={}, caller={}", id,
                    caller.logId());
            return;
        }
        authorizeManage(stored.get(), caller);
        if (stored.get().isDeleted()) {
            return;
        }
        persistence.save(stored.get().delete(clock), history.entryFor(UserProfileQuery.historyOwner(stored.get()),
                HistoryAction.DELETED, null, caller));
        // A deactivated judge presides over no arbitration anymore (ADR-060).
        publishJudgeRoleLost(id, stored.get().getRoles());
        log.info("User profile deactivated. profile={}, caller={}", id, caller.logId());
    }

    @Override
    public UserProfile restore(final UUID id, final OperativeCaller caller) {
        log.debug("Restoring user profile. profile={}, caller={}", id, caller.logId());
        UserProfile stored = requireManaged(id, caller);
        if (!stored.isDeleted()) {
            return stored;
        }
        UserProfile result = persistence.save(stored.restore(clock), history.entryFor(
                UserProfileQuery.historyOwner(stored), HistoryAction.RESTORED, null, caller));
        log.info("User profile restored. profile={}, caller={}", id, caller.logId());
        return result;
    }

    @Override
    public UserProfile changeRoles(
            final UUID id, final Set<UserRole> roles, final Integer version, final String historyEntry,
            final OperativeCaller caller) {
        log.debug("Changing roles of user profile. profile={}, roles={}, caller={}", id, roles, caller.logId());
        UserProfile stored = requireVisible(id, caller);
        authorizeRoles(stored, roles == null ? Set.of() : roles, caller);
        checkVersion(stored, version);
        return replaceRoles(stored, roles, historyEntry, null, caller);
    }

    @Override
    public UserProfile changeOwnRoles(
            final UUID id, final Set<UserRole> handlerAndCommander, final Integer version,
            final OperativeCaller caller) {
        log.debug("Changing own roles of user profile. profile={}, roles={}, caller={}",
                id, handlerAndCommander, caller.logId());
        UserProfile stored = requireOwn(id, caller);
        // The request decides the self-service roles only; every other role of the profile stays as it is.
        Set<UserRole> roles = EnumSet.noneOf(UserRole.class);
        roles.addAll(stored.getRoles());
        roles.removeAll(UserProfileRolePolicy.SELF_SERVICE);
        if (handlerAndCommander != null) {
            handlerAndCommander.stream().filter(Objects::nonNull).forEach(roles::add);
        }
        authorizeRoles(stored, roles, caller);
        checkVersion(stored, version);
        return replaceRoles(stored, roles, null, null, caller);
    }

    @Override
    public UserProfile resign(final UUID id, final UserRole role, final Integer version, final OperativeCaller caller) {
        log.debug("Resigning role of user profile. profile={}, role={}, caller={}", id, role, caller.logId());
        UserProfile stored = requireOwn(id, caller);
        checkVersion(stored, version);
        if (role == null || !UserProfileRolePolicy.RESIGNABLE.contains(role)) {
            throw invalid(id, Violation.of("role", UserProfilePolicy.RESIGN_ROLE));
        }
        if (!stored.hasRole(role)) {
            throw invalid(id, Violation.of("role", UserProfilePolicy.ROLE_NOT_HELD, role.name()));
        }
        Set<UserRole> roles = EnumSet.copyOf(stored.getRoles());
        roles.remove(role);
        return replaceRoles(stored, roles, null, ROLE_RESIGNED.formatted(role.name()), caller);
    }

    /**
     * The one write path of every change of roles (ADR-056): validation, then the identity provider, then the profile
     * with its history entry, and the compensation at the identity provider if the profile cannot be stored.
     *
     * @param stored       the stored profile; the caller is authorized and the version is checked.
     * @param roles        the new roles; {@code null} counts as no role and is rejected.
     * @param historyEntry the text of the caller; {@code null} or blank for the default text.
     * @param defaultText  the default text; {@code null} for the text of {@link #ROLES_CHANGED}.
     * @param caller       the caller.
     * @return the changed profile; the stored one if the roles do not change.
     */
    private UserProfile replaceRoles(
            final UserProfile stored, final Set<UserRole> roles, final String historyEntry, final String defaultText,
            final OperativeCaller caller) {
        UUID id = stored.getId();
        List<Violation> violations = new ArrayList<>(policy.violationsOfRoles(roles));
        if (UserProfileVisibility.owns(caller, stored) && stored.hasRole(UserRole.ADMIN)
                && (roles == null || !roles.contains(UserRole.ADMIN))) {
            violations.add(Violation.of("roles", UserProfilePolicy.OWN_ADMIN_ROLE));
        }
        violations.addAll(history.violationsOf("historyEntry", historyEntry));
        reject(id, violations);

        Set<UserRole> granted = difference(roles, stored.getRoles());
        Set<UserRole> revoked = difference(stored.getRoles(), roles);
        if (granted.isEmpty() && revoked.isEmpty()) {
            log.debug("Roles of user profile unchanged. profile={}", id);
            return stored;
        }

        // The identity provider leads (ADR-056): change it first. If it fails, nothing has changed.
        Set<UserRole> before = identityProvider.replaceRoles(stored.getSubject(), roles);
        UserProfile toSave = stored.withRoles(roles, clock);
        String text = historyEntry != null && !historyEntry.isBlank() ? historyEntry
                : Objects.requireNonNullElseGet(defaultText,
                        () -> ROLES_CHANGED.formatted(names(granted), names(revoked)));
        try {
            UserProfile result = persistence.save(toSave, history.entryFor(UserProfileQuery.historyOwner(toSave),
                    HistoryAction.MODIFIED, text, caller));
            // Inside the compensation: if the arbitrations of the former judge cannot be reassigned, nothing changes.
            publishJudgeRoleLost(id, revoked);
            log.info("Roles of user profile changed. profile={}, granted={}, revoked={}, caller={}",
                    id, granted, revoked, caller.logId());
            return result;
        } catch (RuntimeException failure) {
            compensate(id, stored.getSubject(), before);
            throw failure;
        }
    }

    /** Every role that the change grants or removes needs the permission of {@link UserProfileRolePolicy}. */
    private static void authorizeRoles(final UserProfile stored, final Set<UserRole> roles,
                                       final OperativeCaller caller) {
        boolean denied = difference(roles, stored.getRoles()).stream()
                .anyMatch(role -> !UserProfileRolePolicy.mayGrant(caller, stored, role))
                || difference(stored.getRoles(), roles).stream()
                .anyMatch(role -> !UserProfileRolePolicy.mayRemove(caller, stored, role));
        if (denied) {
            log.info("Role change denied: the caller may not set these roles. profile={}, caller={}",
                    stored.getId(), caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), stored.getId());
        }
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
        UserProfile result = persistence.save(toSave, history.entryFor(UserProfileQuery.historyOwner(toSave),
                HistoryAction.MODIFIED, COMMANDER_FACTIONS_CHANGED.formatted(added, removed), caller));
        log.info("Commander factions of user profile changed. profile={}, added={}, removed={}, caller={}",
                id, added, removed, caller.logId());
        return result;
    }

    @Override
    public UserProfile reloadRoles(final UUID id, final OperativeCaller caller) {
        log.debug("Reloading roles of user profile. profile={}, caller={}", id, caller.logId());
        if (!UserProfileVisibility.reloadsRoles(caller)) {
            log.info("Role reload denied: the caller is neither judge nor admin. profile={}, caller={}",
                    id, caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        UserProfile stored = require(id);
        Set<UserRole> roles = EnumSet.noneOf(UserRole.class);
        roles.addAll(identityProvider.roles(stored.getSubject()));
        Set<UserRole> granted = difference(roles, stored.getRoles());
        Set<UserRole> revoked = difference(stored.getRoles(), roles);
        if (granted.isEmpty() && revoked.isEmpty()) {
            log.debug("Roles of user profile already match the identity provider. profile={}", id);
            return stored;
        }
        UserProfile toSave = stored.withRoles(roles, clock);
        UserProfile result = persistence.save(toSave, history.entryFor(UserProfileQuery.historyOwner(toSave),
                HistoryAction.MODIFIED, ROLES_RELOADED.formatted(names(granted), names(revoked)), caller));
        publishJudgeRoleLost(id, revoked);
        log.info("Roles of user profile reloaded. profile={}, granted={}, revoked={}, caller={}",
                id, granted, revoked, caller.logId());
        return result;
    }

    @Override
    public SignedIn signIn(final LoginIdentity identity) {
        return signIn(identity, true);
    }

    @Override
    public SignedIn signInWithBearerToken(final LoginIdentity identity) {
        return signIn(identity, false);
    }

    /**
     * The profile takes exactly the roles of the token (ADR-056). Only the first login of the web UI, which creates the
     * profile, adds the role {@link UserRole#BASE} and asks the identity provider for it; a later login never adds it
     * again, so a user who removed the role keeps it removed. The REST API never writes roles. A login of the web UI
     * records the role check of the API keys (ADR-061).
     */
    private SignedIn signIn(final LoginIdentity identity, final boolean grantsBaseRole) {
        Set<UserRole> tokenRoles = UserRole.allOf(identity.roles());
        Optional<UserProfile> stored = persistence.findByIdentity(identity.issuer(), identity.subject());
        requireFreeUserName(identity);

        UUID profileId;
        Set<UserRole> roles = tokenRoles;
        if (stored.isEmpty()) {
            roles = grantsBaseRole ? UserRole.withBase(identity.roles()) : tokenRoles;
            UserProfile created = UserProfile.newFor(identity.issuer(), identity.subject(), identity.userName(),
                    limit(identity.name(), UserProfilePolicy.NAME_MAX_LENGTH),
                    fits(identity.email(), UserProfilePolicy.EMAIL_MAX_LENGTH), roles, identity.timeZone(), clock);
            created = persistence.save(created, history.entryFor(UserProfileQuery.historyOwner(created),
                    HistoryAction.CREATED, null, self(identity, roles, created.getId())));
            profileId = created.getId();
            log.info("User profile created at sign-in. profile={}, roles={}, bearerToken={}",
                    profileId, roles, !grantsBaseRole);
        } else {
            profileId = stored.get().getId();
            synchronize(stored.get(), identity.userName(), roles, self(identity, roles, profileId));
        }

        if (grantsBaseRole && stored.isEmpty() && !tokenRoles.contains(UserRole.BASE)) {
            grantBaseRole(identity.subject());
        }
        if (grantsBaseRole) {
            // The web login brings fresh roles from the identity provider: it counts as the role check of the API keys
            // (ADR-061). Recorded after the role sync, because a change of the roles clears the time of the check.
            persistence.recordRolesVerified(profileId, OffsetDateTime.now(clock));
        }
        return new SignedIn(profileId, roles);
    }

    /** The user who signs in writes the history entries of the sign-in. */
    private static OperativeCaller self(final LoginIdentity identity, final Set<UserRole> roles, final UUID profileId) {
        return new OperativeCaller(identity.userName(), roleNames(roles), identity.issuer(), identity.subject(),
                profileId);
    }

    /** The user name is unique: another identity never takes it over (ADR-056). */
    private void requireFreeUserName(final LoginIdentity identity) {
        Optional<UserProfile> holder = persistence.findByUserName(identity.userName());
        if (holder.isPresent() && !(identity.issuer().equals(holder.get().getIssuer())
                && identity.subject().equals(holder.get().getSubject()))) {
            log.warn("Login refused: the user name belongs to the profile of another identity. profile={}",
                    holder.get().getId());
            throw new UserNameTakenException();
        }
    }

    private void synchronize(
            final UserProfile stored, final String userName, final Set<UserRole> roles, final OperativeCaller self) {
        Set<UserRole> granted = difference(roles, stored.getRoles());
        Set<UserRole> revoked = difference(stored.getRoles(), roles);
        boolean renamed = !userName.equals(stored.getUserName());
        if (granted.isEmpty() && revoked.isEmpty() && !renamed) {
            log.debug("User profile in sync with the login. profile={}", stored.getId());
            return;
        }

        UserProfile toSave = renamed ? stored.withUserName(userName, clock) : stored;
        String text = USER_NAME_CHANGED;
        if (!granted.isEmpty() || !revoked.isEmpty()) {
            toSave = toSave.withRoles(roles, clock);
            text = ROLES_SYNCHRONIZED.formatted(names(granted), names(revoked));
        }
        persistence.save(toSave, history.entryFor(UserProfileQuery.historyOwner(toSave), HistoryAction.MODIFIED, text,
                self));
        publishJudgeRoleLost(stored.getId(), revoked);
        log.info("User profile synchronized at login. profile={}, granted={}, revoked={}, renamed={}",
                stored.getId(), granted, revoked, renamed);
    }

    /**
     * A former judge presides over no arbitration anymore (ADR-056, ADR-060): the event asks the listeners to release the
     * judge from the arbitrations, in the transaction of the change.
     */
    private void publishJudgeRoleLost(final UUID profile, final Set<UserRole> revoked) {
        if (revoked.contains(UserRole.JUDGE)) {
            events.publish(new JudgeRoleLost(profile));
            log.info("Published the loss of the role JUDGE. profile={}", profile);
        }
    }

    /**
     * A new profile starts as handler; the identity provider learns it, so bearer tokens of the API carry it too. Only
     * the login that creates the profile adds the role, and it never writes other roles (ADR-056).
     */
    private void grantBaseRole(final String subject) {
        try {
            identityProvider.grant(subject, UserRole.BASE);
            log.info("Base role granted at the identity provider. role={}", UserRole.BASE);
        } catch (IdentityProviderUnavailableException unavailable) {
            log.warn("Base role not granted at the identity provider; the next login tries again. reason={}",
                    unavailable.getMessage());
        }
    }

    private void compensate(final UUID id, final String subject, final Set<UserRole> before) {
        try {
            identityProvider.replaceRoles(subject, before);
            log.warn("Role change set back at the identity provider: the profile could not be stored. profile={}", id);
        } catch (IdentityProviderUnavailableException unavailable) {
            log.error("Role change not set back at the identity provider; reload the roles of the profile. "
                    + "profile={}, reason={}", id, unavailable.getMessage());
        }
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

    private UserProfile requireOwn(final UUID id, final OperativeCaller caller) {
        UserProfile result = requireVisible(id, caller);
        if (!UserProfileVisibility.owns(caller, result)) {
            log.info("Own role change denied: the caller does not own the profile. profile={}, caller={}",
                    id, caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), id);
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

    /** Both sets are never {@code null}: the roles of a change are validated before, those of a profile never are. */
    private static Set<UserRole> difference(final Set<UserRole> minuend, final Set<UserRole> subtrahend) {
        Set<UserRole> result = EnumSet.noneOf(UserRole.class);
        result.addAll(minuend);
        result.removeAll(subtrahend);
        return result;
    }

    private static String names(final Set<UserRole> roles) {
        return roles.isEmpty() ? "none" : roles.stream().map(UserRole::name).collect(Collectors.joining(", "));
    }

    private static Set<String> roleNames(final Set<UserRole> roles) {
        return roles.stream().map(UserRole::name).collect(Collectors.toUnmodifiableSet());
    }

    private static List<UserProfile> sorted(final Collection<UserProfile> profiles) {
        return profiles.stream().sorted(BY_NAME).toList();
    }

    private static String limit(final String value, final int maxLength) {
        return value == null || value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private static String fits(final String value, final int maxLength) {
        return value == null || value.length() <= maxLength ? value : null;
    }
}
