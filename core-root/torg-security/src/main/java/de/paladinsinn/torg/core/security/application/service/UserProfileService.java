/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.core.security.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.core.security.application.port.in.InvalidProfileException;
import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.PageRequest;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccessDeniedException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.SignedIn;
import de.paladinsinn.torg.core.security.application.port.in.UserNameTakenException;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfileEventPublisher;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.NotificationChannelPreference;
import de.paladinsinn.torg.core.security.domain.ProfileAttributeDefinition;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.RolePolicy;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
import de.paladinsinn.torg.core.security.domain.Violation;
import de.paladinsinn.torg.core.security.domain.event.RoleChangeCause;
import de.paladinsinn.torg.core.security.domain.event.UserProfileChanged;
import de.paladinsinn.torg.core.security.domain.event.UserProfileCreated;
import de.paladinsinn.torg.core.security.domain.event.UserProfileLocked;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRenamed;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRolesChanged;
import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Use cases of the user profiles (ADR-056, ADR-064): reading and editing profiles, locking, restoring, the
 * synchronization of the roles at the login, the change of the roles at the identity provider, and the DriveThruRPG
 * API key of the owner.
 *
 * <p>The identity provider (Keycloak) leads the roles: the login copies the roles of the token into the profile, and a
 * change of the roles goes to the identity provider first and to the profile afterwards, with a compensation if the
 * profile cannot be stored. A change of a profile counts only the roles that the caller still holds
 * ({@link CurrentCaller}). Every change writes its history event in the transaction of the change. Logs carry ids and
 * role names only, never names, email addresses, credentials, or the OpenID Connect identity (ADR-022).</p>
 *
 * <p>The extensions of the role policy ({@code RolePolicy.Rules}) add the self-service and the resignation of the owner,
 * the manager roles, the restore roles, the base role of a new profile at its first web login, the public profiles,
 * and the manual entries of the history with their visibility (ADR-053, ADR-056). Every change of the stored roles
 * publishes {@link UserProfileRolesChanged} in the transaction of the change, the creation of a profile at its first
 * login {@link UserProfileCreated}, and a change of the name {@link UserProfileRenamed}.</p>
 */
@Slf4j
public class UserProfileService implements UserProfileQuery, UserProfileCommand, UserProfileLogin {
    private static final String NONE = "none";
    private static final String FIELD_ROLE = "role";
    /** The clock skew between the identity provider and the application, as at the validation of the tokens. */
    private static final Duration CLOCK_SKEW = Duration.ofMinutes(1);
    private static final String PREFERRED_CHANNEL = "preferredNotificationChannel";
    /** The values of the preferred notification channel, for the violation. */
    private static final String CHANNEL_VALUES = String.join(", ", NotificationChannelPreference.DISCORD.value(),
            NotificationChannelPreference.EMAIL.value(), NotificationChannelPreference.NONE);

    private final UserProfilePersistencePort persistence;
    private final ProfileHistoryPersistencePort history;
    private final IdentityProviderRolePort identityProvider;
    private final UserProfilePolicy policy;
    private final ProfileAccess access;
    /** The profile extensions of the application; checks of references and other rules of the attributes. */
    private final List<ProfileExtension> extensions;
    private final Clock clock;
    private final Supplier<UUID> ids;
    /** Publishes the events of the creation, the name, and the roles in the transaction of the change. */
    private final UserProfileEventPublisher events;

    /**
     * A use case that publishes no events.
     *
     * @param persistence      the profiles.
     * @param history          the history.
     * @param identityProvider the roles at the identity provider.
     * @param policy           the rules of the profiles.
     * @param access           who sees and changes what.
     * @param extensions       the profile extensions of the application.
     * @param clock            the clock.
     * @param ids              the ids of new profiles and events.
     */
    @SuppressWarnings("java:S107") // the use case of the profiles takes its ports, policies, and the clock
    public UserProfileService(final UserProfilePersistencePort persistence,
                              final ProfileHistoryPersistencePort history,
                              final IdentityProviderRolePort identityProvider, final UserProfilePolicy policy,
                              final ProfileAccess access, final List<ProfileExtension> extensions, final Clock clock,
                              final Supplier<UUID> ids) {
        this(persistence, history, identityProvider, policy, access, extensions, clock, ids,
                UserProfileEventPublisher.NONE);
    }

    /**
     * @param persistence      the profiles.
     * @param history          the history.
     * @param identityProvider the roles at the identity provider.
     * @param policy           the rules of the profiles.
     * @param access           who sees and changes what.
     * @param extensions       the profile extensions of the application.
     * @param clock            the clock.
     * @param ids              the ids of new profiles and events.
     * @param events           publishes the events of the changes of the roles.
     */
    @SuppressWarnings("java:S107") // the use case of the profiles takes its ports, policies, and the clock
    public UserProfileService(final UserProfilePersistencePort persistence,
                              final ProfileHistoryPersistencePort history,
                              final IdentityProviderRolePort identityProvider, final UserProfilePolicy policy,
                              final ProfileAccess access, final List<ProfileExtension> extensions, final Clock clock,
                              final Supplier<UUID> ids, final UserProfileEventPublisher events) {
        this.persistence = Objects.requireNonNull(persistence, "persistence");
        this.history = Objects.requireNonNull(history, "history");
        this.identityProvider = Objects.requireNonNull(identityProvider, "identityProvider");
        this.policy = Objects.requireNonNull(policy, "policy");
        this.access = Objects.requireNonNull(access, "access");
        this.extensions = Objects.requireNonNull(extensions, "extensions");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.ids = Objects.requireNonNull(ids, "ids");
        this.events = Objects.requireNonNull(events, "events");
    }

    // ---- queries ----

    @Override
    public Optional<UserProfile> findOwn(final SecurityCaller caller) {
        if (caller.isAnonymous()) {
            return Optional.empty();
        }
        return persistence.findByIdentity(caller.issuer(), caller.subject());
    }

    @Override
    public UserProfile get(final UUID id, final SecurityCaller caller) {
        return requireVisible(id, caller);
    }

    @Override
    public Page<UserProfile> list(final UserProfileFilter filter, final PageRequest request,
                                  final SecurityCaller caller) {
        Optional<UUID> searchedId = filter.searchedId();
        if (searchedId.isPresent() && access.searchesById(caller)) {
            return findBySearchedId(searchedId.get(), request, caller);
        }
        UserProfileFilter effective;
        if (access.listsAll(caller)) {
            effective = filter;
        } else if (access.listsProfiles(caller)) {
            effective = new UserProfileFilter(filter.role(), filter.text(), false, false);
        } else if (access.publicProfiles()) {
            if (filter.includeLocked() || filter.includeClosed()) {
                // Closed accounts are blocked: only admins and managers list them (ADR-056).
                log.info("User profile list denied: locked or closed profiles requested. caller={}", caller.logId());
                throw new ProfileAccessDeniedException(caller.logId(), null);
            }
            effective = filter.publicFor(caller.isAnonymous() ? null : caller.profileId());
        } else {
            log.info("User profile list denied. caller={}", caller.logId());
            throw new ProfileAccessDeniedException(caller.logId(), null);
        }
        Page<UserProfile> result = persistence.find(effective, request);
        log.debug("Loaded page of user profiles. caller={}, page={}, total={}", caller.logId(), result.page(),
                result.totalElements());
        return result;
    }

    /** The one profile of the id as a page of the list, whatever its state and visibility; an empty page for none. */
    private Page<UserProfile> findBySearchedId(final UUID id, final PageRequest request, final SecurityCaller caller) {
        List<UserProfile> found = persistence.findById(id).stream().toList();
        log.debug("Searched a user profile by its id. caller={}, profile={}, found={}", caller.logId(), id,
                !found.isEmpty());
        return new Page<>(request.page() == 0 ? found : List.of(), request.page(), request.size(), found.size());
    }

    @Override
    public Page<ProfileHistoryEvent> history(final UUID id, final HistoryVisibility visibility,
                                             final PageRequest request, final SecurityCaller caller) {
        UserProfile profile = requireHistoryReader(id, caller);
        Set<HistoryVisibility> visible = EnumSet.copyOf(access.visibleHistory(caller, profile));
        // A caller who reads only public entries also reads the private entries it created (ADR-053).
        UUID privateCreator = visible.contains(HistoryVisibility.PRIVATE) || caller.isAnonymous() ? null
                : caller.profileId();
        if (visibility != null) {
            visible.retainAll(EnumSet.of(visibility));
            if (visibility != HistoryVisibility.PRIVATE) {
                privateCreator = null;
            }
        }
        log.debug("Loading history of user profile. profile={}, visibilities={}, ownPrivate={}, page={}", id, visible,
                privateCreator != null, request.page());
        Page<ProfileHistoryEvent> result = visible.isEmpty() && privateCreator == null
                ? new Page<>(List.of(), request.page(), request.size(), 0)
                : history.findByProfile(profile.getId(), visible, privateCreator, request);
        if (access.readsAllHistory(caller) || access.owns(caller, profile)) {
            return result;
        }
        // The creator is personal data: only the creator of an entry sees it, besides the roles above (ADR-053).
        return new Page<>(result.content().stream()
                .map(event -> access.seesCreator(caller, profile, event) ? event : event.withoutCreator()).toList(),
                result.page(), result.size(), result.totalElements());
    }

    @Override
    public Set<HistoryVisibility> manualHistoryVisibilities(final UUID id, final SecurityCaller caller) {
        Set<HistoryVisibility> allowed = access.manualHistoryVisibilities(caller);
        if (allowed.isEmpty()) {
            return allowed;
        }
        Optional<UserProfile> profile = persistence.findById(id);
        return profile.isPresent() && access.readsHistory(caller, profile.get()) ? allowed
                : EnumSet.noneOf(HistoryVisibility.class);
    }

    @Override
    public List<ProfileAttributeDefinition> editableAttributes(final UUID id, final SecurityCaller caller) {
        UserProfile profile = requireManaged(id, caller);
        boolean owner = access.owns(caller, profile);
        boolean admin = access.isAdmin(caller);
        return policy.extensions().definitions().stream()
                .filter(definition -> definition.editableBy(owner, admin)).toList();
    }

    @Override
    public Map<String, String> visibleAttributes(final UserProfile profile, final SecurityCaller caller) {
        return policy.extensions().visible(profile.getAttributes(), access.owns(caller, profile),
                access.isAdmin(caller));
    }

    // ---- commands ----

    @Override
    public UserProfile update(final UUID id, final UserProfileChanges changes, final SecurityCaller requester) {
        SecurityCaller caller = CurrentCaller.of(requester, id, persistence);
        UserProfile stored = requireManaged(id, caller);
        checkVersion(stored, changes.version());
        boolean owner = access.owns(caller, stored);
        boolean admin = access.isAdmin(caller);
        Map<String, String> attributes = changes.attributes() == null ? stored.getAttributes()
                : policy.extensions().merge(stored.getAttributes(), changes.attributes(), owner, admin);
        List<Violation> violations = new ArrayList<>();
        UserProfile details = stored.withDetails(changes.name(), changes.publiclyVisible(), changes.timeZone(),
                attributes, clock);
        UserProfile toSave = owner || admin
                ? withPreferredChannel(details, changes.preferredNotificationChannel(), violations) : details;

        violations.addAll(policy.violationsOf(toSave));
        toSave.getAttributes().forEach((name, value) -> policy.extensions().definition(name)
                .ifPresent(definition -> extensions.forEach(extension ->
                        violations.addAll(extension.violationsOf(toSave, definition, value)))));
        reject(id, violations);

        List<String> changed = changedFields(stored, toSave);
        if (changed.isEmpty()) {
            log.debug("User profile unchanged. profile={}", id);
            return stored;
        }
        UserProfile result = persistence.save(toSave, event(id, caller, ProfileHistoryType.MODIFIED,
                "changed: " + String.join(", ", changed)));
        changed(id, ProfileHistoryType.MODIFIED, caller);
        if (!Objects.equals(stored.getName(), toSave.getName())) {
            events.publish(new UserProfileRenamed(id, toSave.getName(), caller.profileId(), clock.instant()));
        }
        log.info("User profile changed. profile={}, fields={}, caller={}", id, changed, caller.logId());
        return result;
    }

    /**
     * The preferred notification channel of the changes (ADR-055): {@code null} keeps the stored one; a value that
     * names no channel adds a violation and keeps the stored one.
     */
    private UserProfile withPreferredChannel(final UserProfile profile, final String value,
                                             final List<Violation> violations) {
        if (value == null) {
            return profile;
        }
        try {
            return profile.withPreferredNotificationChannel(NotificationChannelPreference.fromValue(value), clock);
        } catch (IllegalArgumentException unknown) {
            violations.add(Violation.of(PREFERRED_CHANNEL, Violation.NOT_ALLOWED, CHANNEL_VALUES));
            return profile;
        }
    }

    /** The names of the changed fields, never their values (ADR-022). */
    private static List<String> changedFields(final UserProfile stored, final UserProfile changed) {
        List<String> result = new ArrayList<>();
        if (!Objects.equals(stored.getName(), changed.getName())) {
            result.add("name");
        }
        if (stored.isPubliclyVisible() != changed.isPubliclyVisible()) {
            result.add("publiclyVisible");
        }
        if (!stored.getTimeZone().equals(changed.getTimeZone())) {
            result.add("timeZone");
        }
        if (stored.getPreferredNotificationChannel() != changed.getPreferredNotificationChannel()) {
            result.add(PREFERRED_CHANNEL);
        }
        Set<String> attributes = new TreeSet<>(stored.getAttributes().keySet());
        attributes.addAll(changed.getAttributes().keySet());
        attributes.stream()
                .filter(name -> !Objects.equals(stored.getAttributes().get(name), changed.getAttributes().get(name)))
                .forEach(name -> result.add("attribute " + name));
        return result;
    }

    @Override
    public UserProfile lock(final UUID id, final SecurityCaller requester) {
        SecurityCaller caller = CurrentCaller.of(requester, id, persistence);
        UserProfile stored = requireAdminOn(id, caller);
        if (access.owns(caller, stored)) {
            log.info("User profile lock denied: an admin does not lock the own profile. profile={}", id);
            throw new ProfileAccessDeniedException(caller.logId(), id);
        }
        if (stored.isLocked()) {
            return stored;
        }
        UserProfile result = persistence.save(stored.lock(clock), event(id, caller, ProfileHistoryType.LOCKED, null));
        events.publish(new UserProfileLocked(id, caller.profileId(), clock.instant()));
        changed(id, ProfileHistoryType.LOCKED, caller);
        log.info("User profile locked. profile={}, caller={}", id, caller.logId());
        return result;
    }

    @Override
    public UserProfile unlock(final UUID id, final SecurityCaller requester) {
        SecurityCaller caller = CurrentCaller.of(requester, id, persistence);
        UserProfile stored = requireAdminOn(id, caller);
        if (!stored.isLocked()) {
            return stored;
        }
        UserProfile result = persistence.save(stored.unlock(clock),
                event(id, caller, ProfileHistoryType.UNLOCKED, null));
        changed(id, ProfileHistoryType.UNLOCKED, caller);
        log.info("User profile unlocked. profile={}, caller={}", id, caller.logId());
        return result;
    }

    @Override
    public UserProfile restore(final UUID id, final SecurityCaller requester) {
        SecurityCaller caller = CurrentCaller.of(requester, id, persistence);
        if (!access.restoresAny(caller)) {
            log.info("User profile restore denied: the caller restores no profile. profile={}, caller={}", id,
                    caller.logId());
            throw new ProfileAccessDeniedException(caller.logId(), id);
        }
        UserProfile stored = require(id);
        if (!access.restores(caller, stored)) {
            log.info("User profile restore denied: the caller may not restore it. profile={}, caller={}", id,
                    caller.logId());
            throw new ProfileAccessDeniedException(caller.logId(), id);
        }
        if (!stored.isClosed()) {
            return stored;
        }
        UserProfile result = persistence.save(stored.reopen(clock),
                event(id, caller, ProfileHistoryType.RESTORED, null));
        changed(id, ProfileHistoryType.RESTORED, caller);
        log.info("User profile restored. profile={}, caller={}", id, caller.logId());
        return result;
    }

    @Override
    public UserProfile changeRoles(final UUID id, final Set<String> roles, final Long version,
                                   final SecurityCaller caller) {
        return changeRolesNow(id, roles, version, CurrentCaller.of(caller, id, persistence));
    }

    /** Changes the roles for a caller whose roles count now ({@link CurrentCaller}). */
    private UserProfile changeRolesNow(final UUID id, final Set<String> roles, final Long version,
                                       final SecurityCaller caller) {
        UserProfile stored = requireVisible(id, caller);
        RolePolicy rolePolicy = access.policy();
        if (roles == null) {
            throw invalid(id, List.of(Violation.of("roles", Violation.REQUIRED)));
        }
        List<Violation> unknown = roles.stream().filter(role -> !rolePolicy.catalogue().isKnown(role))
                .map(role -> Violation.of("roles", Violation.UNKNOWN_ROLE, String.valueOf(role))).toList();
        reject(id, unknown);
        Set<String> granted = difference(roles, stored.getRoles());
        Set<String> revoked = difference(stored.getRoles(), roles);
        // requireVisible admits anonymous callers to public profiles only; they hold no role, so they change none.
        boolean own = access.owns(caller, stored);
        boolean denied = granted.stream().anyMatch(role -> !rolePolicy.mayGrant(caller.roles(), role, own))
                || revoked.stream().anyMatch(role -> !rolePolicy.mayRevoke(caller.roles(), role, own));
        if (denied) {
            log.info("Role change denied: the caller may not change these roles. profile={}, caller={}", id,
                    caller.logId());
            throw new ProfileAccessDeniedException(caller.logId(), id);
        }
        checkVersion(stored, version);
        if (own) {
            reject(id, revoked.stream().filter(rolePolicy::isProtectedOwn)
                    .map(role -> Violation.of("roles", Violation.OWN_ROLE_PROTECTED, role)).toList());
        }
        if (granted.isEmpty() && revoked.isEmpty()) {
            log.debug("Roles of user profile unchanged. profile={}", id);
            return stored;
        }
        UserProfile result = writeRoles(stored, granted, revoked, caller, ProfileHistoryType.ROLES_CHANGED,
                roleChanges(granted, revoked), RoleChangeCause.CHANGED);
        log.info("Roles of user profile changed. profile={}, granted={}, revoked={}, caller={}", id, granted,
                revoked, caller.logId());
        return result;
    }

    /**
     * The identity provider leads (ADR-056): change it first. If it fails, nothing has changed. Only the authorized
     * change is applied, to the CURRENT roles of the identity provider: a role that the caller may not change keeps its
     * state in the identity provider even if the stored profile differs from it. If the profile cannot be stored, the
     * identity provider is set back.
     */
    @SuppressWarnings("java:S107") // the change, its caller, and its history event
    private UserProfile writeRoles(final UserProfile stored, final Set<String> granted, final Set<String> revoked,
                                   final SecurityCaller caller, final ProfileHistoryType type, final String data,
                                   final RoleChangeCause cause) {
        RoleCatalogue catalogue = access.policy().catalogue();
        Set<String> target = new TreeSet<>(catalogue.knownOf(identityProvider.roles(stored.getSubject())));
        target.addAll(granted);
        target.removeAll(revoked);
        Set<String> before = identityProvider.replaceRoles(stored.getSubject(), Set.copyOf(target));
        try {
            UserProfile result = persistence.save(stored.withRoles(target, clock),
                    event(stored.getId(), caller, type, data));
            rolesChanged(stored, target, cause, caller.profileId());
            return result;
        } catch (RuntimeException failure) {
            compensate(stored.getId(), stored.getSubject(), before);
            throw failure;
        }
    }

    private void changed(final UUID id, final ProfileHistoryType change, final SecurityCaller caller) {
        events.publish(new UserProfileChanged(id, change, caller.profileId(), clock.instant()));
    }

    private void rolesChanged(final UserProfile stored, final Set<String> after, final RoleChangeCause cause,
                              final UUID actor) {
        events.publish(new UserProfileRolesChanged(stored.getId(), stored.getRoles(), after, cause, actor,
                clock.instant()));
    }

    @Override
    public UserProfile resignRole(final UUID id, final String role, final SecurityCaller caller) {
        UserProfile stored = requireOwn(id, caller);
        RolePolicy rolePolicy = access.policy();
        if (role == null || role.isBlank()) {
            throw invalid(id, List.of(Violation.of(FIELD_ROLE, Violation.REQUIRED)));
        }
        if (!rolePolicy.isResignable(role)) {
            throw invalid(id, List.of(Violation.of(FIELD_ROLE, Violation.RESIGN_ROLE, role)));
        }
        if (!stored.hasRole(role)) {
            throw invalid(id, List.of(Violation.of(FIELD_ROLE, Violation.ROLE_NOT_HELD, role)));
        }
        if (rolePolicy.isProtectedOwn(role)) {
            throw invalid(id, List.of(Violation.of(FIELD_ROLE, Violation.OWN_ROLE_PROTECTED, role)));
        }
        UserProfile result = writeRoles(stored, Set.of(), Set.of(role), caller, ProfileHistoryType.ROLE_RESIGNED,
                "resigned: " + role, RoleChangeCause.RESIGNED);
        log.info("Role of user profile resigned. profile={}, role={}", id, role);
        return result;
    }

    @Override
    public UserProfile grantRole(final UUID id, final String role, final SecurityCaller requester) {
        SecurityCaller caller = CurrentCaller.of(requester, id, persistence);
        Set<String> roles = new TreeSet<>(requireVisible(id, caller).getRoles());
        roles.add(Objects.requireNonNull(role, "role"));
        return changeRolesNow(id, roles, null, caller);
    }

    @Override
    public UserProfile revokeRole(final UUID id, final String role, final SecurityCaller requester) {
        SecurityCaller caller = CurrentCaller.of(requester, id, persistence);
        Set<String> roles = new TreeSet<>(requireVisible(id, caller).getRoles());
        roles.remove(Objects.requireNonNull(role, "role"));
        return changeRolesNow(id, roles, null, caller);
    }

    @Override
    public UserProfile reloadRoles(final UUID id, final SecurityCaller requester) {
        SecurityCaller caller = CurrentCaller.of(requester, id, persistence);
        if (!access.reloadsRoles(caller)) {
            log.info("Role reload denied: the caller is neither admin nor manager. profile={}, caller={}", id,
                    caller.logId());
            throw new ProfileAccessDeniedException(caller.logId(), id);
        }
        UserProfile stored = require(id);
        Set<String> roles = access.policy().catalogue().knownOf(identityProvider.roles(stored.getSubject()));
        Set<String> granted = difference(roles, stored.getRoles());
        Set<String> revoked = difference(stored.getRoles(), roles);
        if (granted.isEmpty() && revoked.isEmpty()) {
            log.debug("Roles of user profile already match the identity provider. profile={}", id);
            return stored;
        }
        UserProfile result = persistence.save(stored.withRoles(roles, clock), event(id, caller,
                ProfileHistoryType.ROLES_RELOADED, roleChanges(granted, revoked)));
        rolesChanged(stored, roles, RoleChangeCause.RELOADED, caller.profileId());
        log.info("Roles of user profile reloaded. profile={}, granted={}, revoked={}, caller={}", id, granted,
                revoked, caller.logId());
        return result;
    }

    @Override
    public UserProfile setDriveThruRpgApiKey(final UUID id, final String key, final SecurityCaller caller) {
        UserProfile stored = requireOwn(id, caller);
        reject(id, policy.violationsOfDriveThruRpgApiKey(key));
        UserProfile result = persistence.save(stored.withDriveThruRpgApiKey(key, clock),
                event(id, caller, ProfileHistoryType.DRIVETHRU_KEY_SET, null));
        changed(id, ProfileHistoryType.DRIVETHRU_KEY_SET, caller);
        log.info("DriveThruRPG API key of user profile stored. profile={}", id);
        return result;
    }

    @Override
    public UserProfile removeDriveThruRpgApiKey(final UUID id, final SecurityCaller caller) {
        UserProfile stored = requireOwn(id, caller);
        if (!stored.hasDriveThruRpgApiKey()) {
            return stored;
        }
        UserProfile result = persistence.save(stored.withDriveThruRpgApiKey(null, clock),
                event(id, caller, ProfileHistoryType.DRIVETHRU_KEY_REMOVED, null));
        changed(id, ProfileHistoryType.DRIVETHRU_KEY_REMOVED, caller);
        log.info("DriveThruRPG API key of user profile removed. profile={}", id);
        return result;
    }

    @Override
    public ProfileHistoryEvent addHistoryEntry(final UUID id, final HistoryVisibility visibility, final String data,
                                               final SecurityCaller requester) {
        SecurityCaller caller = CurrentCaller.of(requester, id, persistence);
        UserProfile profile = requireHistoryReader(id, caller);
        Set<HistoryVisibility> allowed = access.manualHistoryVisibilities(caller);
        if (allowed.isEmpty() || visibility != null && !allowed.contains(visibility)) {
            log.info("History entry denied: the visibility is not allowed for the caller. profile={}, "
                    + "visibility={}, caller={}", id, visibility, caller.logId());
            throw new ProfileAccessDeniedException(caller.logId(), id);
        }
        List<Violation> violations = new ArrayList<>();
        if (visibility == null) {
            violations.add(Violation.of("visibility", Violation.REQUIRED));
        }
        if (data == null || data.isBlank()) {
            violations.add(Violation.of("data", Violation.REQUIRED));
        } else if (data.strip().length() > ProfileHistoryEvent.MAX_DATA_LENGTH) {
            violations.add(Violation.of("data", Violation.LENGTH, 1, ProfileHistoryEvent.MAX_DATA_LENGTH));
        }
        reject(id, violations);
        ProfileHistoryEvent result = history.append(new ProfileHistoryEvent(ids.get(), profile.getId(),
                caller.profileId(), ProfileHistoryType.NOTE, data.strip(), clock.instant(), visibility));
        changed(id, ProfileHistoryType.NOTE, caller);
        log.info("History entry added. profile={}, entry={}, visibility={}, caller={}", id, result.id(), visibility,
                caller.logId());
        return result;
    }

    // ---- login ----

    @Override
    public SignedIn signIn(final LoginIdentity identity) {
        return signIn(identity, true);
    }

    @Override
    public SignedIn signInWithBearerToken(final LoginIdentity identity) {
        return signIn(identity, false);
    }

    /**
     * The profile takes exactly the known roles of the login (ADR-056); a login without role groups creates a profile
     * without roles. A closed account changes nothing and signs in inactive. The web login records the role check of
     * the API keys (ADR-061). A bearer token that is not newer than the last change of the profile changes nothing,
     * because it must not bring back a role that was revoked after its issue; only the roles that the profile still
     * holds count (ADR-064).
     */
    private SignedIn signIn(final LoginIdentity identity, final boolean web) {
        RoleCatalogue catalogue = access.policy().catalogue();
        Set<String> roles = catalogue.knownOf(identity.roles());
        String userName = identity.userName() == null || identity.userName().isBlank()
                ? identity.subject() : identity.userName();
        userName = limit(userName, UserProfilePolicy.NAME_MAX_LENGTH);
        Optional<UserProfile> stored = persistence.findByIdentity(identity.issuer(), identity.subject());
        if (stored.isPresent() && stored.get().isClosed()) {
            log.info("Login of a closed account; nothing changes. profile={}", stored.get().getId());
            return new SignedIn(stored.get().getId(), Set.of(), false);
        }
        requireFreeUserName(identity, userName);

        UUID profileId;
        boolean active = true;
        if (stored.isEmpty()) {
            roles = withBaseRole(identity, roles, web);
            profileId = ids.get();
            UserProfile created = UserProfile.newFor(profileId,
                    new UserProfile.Identity(identity.issuer(), identity.subject()), userName,
                    limit(identity.name(), UserProfilePolicy.NAME_MAX_LENGTH), fits(identity.email()), roles,
                    web ? identity.timeZone() : null, clock);
            persistence.save(created, ProfileHistoryEvent.of(ids.get(), profileId, profileId,
                    ProfileHistoryType.CREATED, "roles: " + names(roles), clock));
            events.publish(new UserProfileCreated(profileId, created.getName(), clock.instant()));
            log.info("User profile created at sign-in. profile={}, roles={}, bearerToken={}", profileId, roles, !web);
        } else {
            profileId = stored.get().getId();
            active = stored.get().isActive();
            if (web || isNewer(identity, stored.get())) {
                synchronize(stored.get(), userName, roles);
            } else {
                roles = common(roles, stored.get().getRoles());
                log.debug("The bearer token is not newer than the last change of the profile; it changes nothing. "
                        + "profile={}, roles={}", profileId, roles);
            }
        }
        if (web) {
            // Recorded after the role sync, because a change of the roles clears the time of the check (ADR-061).
            persistence.recordRolesVerified(profileId, clock.instant());
        }
        return new SignedIn(profileId, active ? roles : Set.of(), active);
    }

    /**
     * The profile is stored after the identity provider changed its roles, so a token issued after the last change of
     * the profile carries this change. The clocks may differ as much as at the check of the expiry of a token. A token
     * without time of issue is never newer.
     */
    private static boolean isNewer(final LoginIdentity identity, final UserProfile stored) {
        return identity.issuedAt() != null
                && identity.issuedAt().isAfter(stored.getModified().plus(CLOCK_SKEW));
    }

    /**
     * The first web login gives a new profile the base role of the role policy (ADR-056) and asks the identity provider
     * for it, so that later tokens carry it as well. The request is best effort: a failure leaves the profile with the
     * base role, and the next login takes the roles of the token again. A bearer token never writes roles to the
     * identity provider, so its new profile gets no base role.
     */
    private Set<String> withBaseRole(final LoginIdentity identity, final Set<String> roles, final boolean web) {
        String base = access.policy().rules().baseRole();
        if (!web || base == null || roles.contains(base)) {
            return roles;
        }
        try {
            identityProvider.grant(identity.subject(), base);
            log.info("Base role granted at the identity provider at the first login. role={}", base);
        } catch (RuntimeException failure) {
            log.warn("Base role not granted at the identity provider; the next login takes the roles of the token. "
                    + "role={}, reason={}", base, failure.getClass().getSimpleName());
        }
        Set<String> result = new TreeSet<>(roles);
        result.add(base);
        return Set.copyOf(result);
    }

    /** The user name is unique: another identity never takes it over (ADR-056). */
    private void requireFreeUserName(final LoginIdentity identity, final String userName) {
        Optional<UserProfile> holder = persistence.findByUserName(userName);
        if (holder.isPresent() && !holder.get().identity()
                .equals(new UserProfile.Identity(identity.issuer(), identity.subject()))) {
            log.warn("Login refused: the user name belongs to the profile of another identity. profile={}",
                    holder.get().getId());
            throw new UserNameTakenException();
        }
    }

    private void synchronize(final UserProfile stored, final String userName, final Set<String> roles) {
        Set<String> granted = difference(roles, stored.getRoles());
        Set<String> revoked = difference(stored.getRoles(), roles);
        boolean renamed = !userName.equals(stored.getUserName());
        boolean rolesChanged = !granted.isEmpty() || !revoked.isEmpty();
        if (!rolesChanged && !renamed) {
            log.debug("User profile in sync with the login. profile={}", stored.getId());
            return;
        }
        UserProfile toSave = renamed ? stored.withUserName(userName, clock) : stored;
        ProfileHistoryType type = ProfileHistoryType.USER_NAME_CHANGED;
        String data = "user name changed";
        if (rolesChanged) {
            toSave = toSave.withRoles(roles, clock);
            type = ProfileHistoryType.ROLES_SYNCHRONIZED;
            data = roleChanges(granted, revoked) + (renamed ? "; user name changed" : "");
        }
        persistence.save(toSave, ProfileHistoryEvent.of(ids.get(), stored.getId(), stored.getId(), type, data, clock));
        if (rolesChanged) {
            rolesChanged(stored, roles, RoleChangeCause.SYNCHRONIZED, stored.getId());
        }
        log.info("User profile synchronized at login. profile={}, granted={}, revoked={}, renamed={}",
                stored.getId(), granted, revoked, renamed);
    }

    private void compensate(final UUID id, final String subject, final Set<String> before) {
        try {
            identityProvider.replaceRoles(subject, before);
            log.warn("Role change set back at the identity provider: the profile could not be stored. profile={}", id);
        } catch (IdentityProviderUnavailableException unavailable) {
            log.error("Role change not set back at the identity provider; reload the roles of the profile. "
                    + "profile={}, reason={}", id, unavailable.getMessage());
        }
    }

    // ---- helpers ----

    private UserProfile require(final UUID id) {
        return persistence.findById(id).orElseThrow(() -> {
            log.info("User profile not found. profile={}", id);
            return new ProfileNotFoundException(id);
        });
    }

    /** A profile that the caller may not see answers like a missing one. */
    private UserProfile requireVisible(final UUID id, final SecurityCaller caller) {
        UserProfile result = require(id);
        if (!access.sees(caller, result)) {
            log.info("User profile not found: not visible to the caller. profile={}, caller={}", id, caller.logId());
            throw new ProfileNotFoundException(id);
        }
        return result;
    }

    /** Whoever manages the profile reads its history, and with public profiles whoever sees it (ADR-053). */
    private UserProfile requireHistoryReader(final UUID id, final SecurityCaller caller) {
        UserProfile result = require(id);
        if (!access.readsHistory(caller, result)) {
            log.info("User profile history not found: not readable by the caller. profile={}, caller={}", id,
                    caller.logId());
            throw new ProfileNotFoundException(id);
        }
        return result;
    }

    /** Only the owner, an admin, and a manager see the profile in full and edit it. */
    private UserProfile requireManaged(final UUID id, final SecurityCaller caller) {
        UserProfile result = require(id);
        if (!access.manages(caller, result)) {
            log.info("User profile not found: not managed by the caller. profile={}, caller={}", id, caller.logId());
            throw new ProfileNotFoundException(id);
        }
        return result;
    }

    private UserProfile requireOwn(final UUID id, final SecurityCaller caller) {
        UserProfile result = requireManaged(id, caller);
        if (!access.owns(caller, result)) {
            log.info("User profile change denied: the caller does not own the profile. profile={}, caller={}", id,
                    caller.logId());
            throw new ProfileAccessDeniedException(caller.logId(), id);
        }
        return result;
    }

    private UserProfile requireAdminOn(final UUID id, final SecurityCaller caller) {
        if (!access.isAdmin(caller)) {
            log.info("User profile change denied: the caller is no admin. profile={}, caller={}", id, caller.logId());
            throw new ProfileAccessDeniedException(caller.logId(), id);
        }
        return require(id);
    }

    private static void checkVersion(final UserProfile stored, final Long version) {
        if (version != null && !version.equals(stored.getVersion())) {
            log.info("User profile not changed: changed concurrently. profile={}, expected={}, actual={}",
                    stored.getId(), version, stored.getVersion());
            throw new ConcurrentChangeException(stored.getId(), version, stored.getVersion());
        }
    }

    private static void reject(final UUID id, final List<Violation> violations) {
        if (!violations.isEmpty()) {
            throw invalid(id, violations);
        }
    }

    private static InvalidProfileException invalid(final UUID id, final List<Violation> violations) {
        log.info("User profile not saved: data is invalid. profile={}, errors={}", id,
                violations.stream().map(Violation::code).toList());
        return new InvalidProfileException(violations);
    }

    private ProfileHistoryEvent event(final UUID profileId, final SecurityCaller caller,
                                      final ProfileHistoryType type, final String data) {
        return ProfileHistoryEvent.of(ids.get(), profileId, caller.profileId(), type, data, clock);
    }

    private static Set<String> difference(final Set<String> minuend, final Set<String> subtrahend) {
        Set<String> result = new TreeSet<>(minuend);
        result.removeAll(subtrahend);
        return result;
    }

    private static Set<String> common(final Set<String> first, final Set<String> second) {
        Set<String> result = new TreeSet<>(first);
        result.retainAll(second);
        return result;
    }

    private static String roleChanges(final Set<String> granted, final Set<String> revoked) {
        return "granted: " + names(granted) + "; revoked: " + names(revoked);
    }

    private static String names(final Set<String> roles) {
        return roles.isEmpty() ? NONE : roles.stream().collect(Collectors.joining(", "));
    }

    private static String limit(final String value, final int maxLength) {
        return value == null || value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    /** An email address longer than the rule allows is dropped, never cut. */
    private static String fits(final String email) {
        return email == null || email.getBytes(StandardCharsets.UTF_8).length <= UserProfilePolicy.EMAIL_MAX_LENGTH
                ? email : null;
    }
}
