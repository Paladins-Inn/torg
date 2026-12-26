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
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.ProfileAttributeDefinition;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.RolePolicy;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
import de.paladinsinn.torg.core.security.domain.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.ArrayList;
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
 * profile cannot be stored. Every change writes its history event in the transaction of the change. Logs carry ids and
 * role names only, never names, email addresses, credentials, or the OpenID Connect identity (ADR-022).</p>
 */
@Slf4j
@RequiredArgsConstructor
public class UserProfileService implements UserProfileQuery, UserProfileCommand, UserProfileLogin {
    private static final String NONE = "none";

    @NonNull
    private final UserProfilePersistencePort persistence;
    @NonNull
    private final ProfileHistoryPersistencePort history;
    @NonNull
    private final IdentityProviderRolePort identityProvider;
    @NonNull
    private final UserProfilePolicy policy;
    @NonNull
    private final ProfileAccess access;
    /** The profile extensions of the application; checks of references and other rules of the attributes. */
    @NonNull
    private final List<ProfileExtension> extensions;
    @NonNull
    private final Clock clock;
    @NonNull
    private final Supplier<UUID> ids;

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
        if (!access.listsProfiles(caller)) {
            log.info("User profile list denied. caller={}", caller.logId());
            throw new ProfileAccessDeniedException(caller.logId(), null);
        }
        UserProfileFilter effective = access.isAdmin(caller) ? filter
                : new UserProfileFilter(filter.role(), filter.text(), false, false);
        Page<UserProfile> result = persistence.find(effective, request);
        log.debug("Loaded page of user profiles. caller={}, page={}, total={}", caller.logId(), result.page(),
                result.totalElements());
        return result;
    }

    @Override
    public Page<ProfileHistoryEvent> history(final UUID id, final PageRequest request, final SecurityCaller caller) {
        UserProfile profile = requireManaged(id, caller);
        return history.findByProfile(profile.getId(), request);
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
    public UserProfile update(final UUID id, final UserProfileChanges changes, final SecurityCaller caller) {
        UserProfile stored = requireManaged(id, caller);
        checkVersion(stored, changes.version());
        boolean owner = access.owns(caller, stored);
        boolean admin = access.isAdmin(caller);
        Map<String, String> attributes = changes.attributes() == null ? stored.getAttributes()
                : policy.extensions().merge(stored.getAttributes(), changes.attributes(), owner, admin);
        UserProfile toSave = stored.withDetails(changes.name(), changes.publiclyVisible(), changes.timeZone(),
                attributes, clock);

        List<Violation> violations = new ArrayList<>(policy.violationsOf(toSave));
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
        log.info("User profile changed. profile={}, fields={}, caller={}", id, changed, caller.logId());
        return result;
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
        Set<String> attributes = new TreeSet<>(stored.getAttributes().keySet());
        attributes.addAll(changed.getAttributes().keySet());
        attributes.stream()
                .filter(name -> !Objects.equals(stored.getAttributes().get(name), changed.getAttributes().get(name)))
                .forEach(name -> result.add("attribute " + name));
        return result;
    }

    @Override
    public UserProfile lock(final UUID id, final SecurityCaller caller) {
        UserProfile stored = requireAdminOn(id, caller);
        if (access.owns(caller, stored)) {
            log.info("User profile lock denied: an admin does not lock the own profile. profile={}", id);
            throw new ProfileAccessDeniedException(caller.logId(), id);
        }
        if (stored.isLocked()) {
            return stored;
        }
        UserProfile result = persistence.save(stored.lock(clock), event(id, caller, ProfileHistoryType.LOCKED, null));
        log.info("User profile locked. profile={}, caller={}", id, caller.logId());
        return result;
    }

    @Override
    public UserProfile unlock(final UUID id, final SecurityCaller caller) {
        UserProfile stored = requireAdminOn(id, caller);
        if (!stored.isLocked()) {
            return stored;
        }
        UserProfile result = persistence.save(stored.unlock(clock),
                event(id, caller, ProfileHistoryType.UNLOCKED, null));
        log.info("User profile unlocked. profile={}, caller={}", id, caller.logId());
        return result;
    }

    @Override
    public UserProfile restore(final UUID id, final SecurityCaller caller) {
        UserProfile stored = requireAdminOn(id, caller);
        if (!stored.isClosed()) {
            return stored;
        }
        UserProfile result = persistence.save(stored.reopen(clock),
                event(id, caller, ProfileHistoryType.RESTORED, null));
        log.info("User profile restored. profile={}, caller={}", id, caller.logId());
        return result;
    }

    @Override
    public UserProfile changeRoles(final UUID id, final Set<String> roles, final Long version,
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
        // requireVisible admits signed-in callers only.
        boolean denied = granted.stream().anyMatch(role -> !rolePolicy.mayChange(caller.roles(), role))
                || revoked.stream().anyMatch(role -> !rolePolicy.mayChange(caller.roles(), role));
        if (denied) {
            log.info("Role change denied: the caller may not change these roles. profile={}, caller={}", id,
                    caller.logId());
            throw new ProfileAccessDeniedException(caller.logId(), id);
        }
        checkVersion(stored, version);
        if (access.owns(caller, stored)) {
            reject(id, revoked.stream().filter(rolePolicy::isProtectedOwn)
                    .map(role -> Violation.of("roles", Violation.OWN_ROLE_PROTECTED, role)).toList());
        }
        if (granted.isEmpty() && revoked.isEmpty()) {
            log.debug("Roles of user profile unchanged. profile={}", id);
            return stored;
        }

        // The identity provider leads (ADR-056): change it first. If it fails, nothing has changed. Only the authorized
        // change is applied, to the CURRENT roles of the identity provider: a role that the caller may not change keeps
        // its state in the identity provider even if the stored profile differs from it.
        Set<String> target = new TreeSet<>(rolePolicy.catalogue().knownOf(identityProvider.roles(stored.getSubject())));
        target.addAll(granted);
        target.removeAll(revoked);
        Set<String> before = identityProvider.replaceRoles(stored.getSubject(), Set.copyOf(target));
        try {
            UserProfile result = persistence.save(stored.withRoles(target, clock), event(id, caller,
                    ProfileHistoryType.ROLES_CHANGED, roleChanges(granted, revoked)));
            log.info("Roles of user profile changed. profile={}, granted={}, revoked={}, caller={}", id, granted,
                    revoked, caller.logId());
            return result;
        } catch (RuntimeException failure) {
            compensate(id, stored.getSubject(), before);
            throw failure;
        }
    }

    @Override
    public UserProfile grantRole(final UUID id, final String role, final SecurityCaller caller) {
        Set<String> roles = new TreeSet<>(requireVisible(id, caller).getRoles());
        roles.add(Objects.requireNonNull(role, "role"));
        return changeRoles(id, roles, null, caller);
    }

    @Override
    public UserProfile revokeRole(final UUID id, final String role, final SecurityCaller caller) {
        Set<String> roles = new TreeSet<>(requireVisible(id, caller).getRoles());
        roles.remove(Objects.requireNonNull(role, "role"));
        return changeRoles(id, roles, null, caller);
    }

    @Override
    public UserProfile reloadRoles(final UUID id, final SecurityCaller caller) {
        UserProfile stored = requireAdminOn(id, caller);
        Set<String> roles = access.policy().catalogue().knownOf(identityProvider.roles(stored.getSubject()));
        Set<String> granted = difference(roles, stored.getRoles());
        Set<String> revoked = difference(stored.getRoles(), roles);
        if (granted.isEmpty() && revoked.isEmpty()) {
            log.debug("Roles of user profile already match the identity provider. profile={}", id);
            return stored;
        }
        UserProfile result = persistence.save(stored.withRoles(roles, clock), event(id, caller,
                ProfileHistoryType.ROLES_RELOADED, roleChanges(granted, revoked)));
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
        log.info("DriveThruRPG API key of user profile removed. profile={}", id);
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
     * the API keys (ADR-061).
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
            profileId = ids.get();
            UserProfile created = UserProfile.newFor(profileId,
                    new UserProfile.Identity(identity.issuer(), identity.subject()), userName,
                    limit(identity.name(), UserProfilePolicy.NAME_MAX_LENGTH), fits(identity.email()), roles,
                    web ? identity.timeZone() : null, clock);
            persistence.save(created, ProfileHistoryEvent.of(ids.get(), profileId, profileId,
                    ProfileHistoryType.CREATED, "roles: " + names(roles), clock));
            log.info("User profile created at sign-in. profile={}, roles={}, bearerToken={}", profileId, roles, !web);
        } else {
            profileId = stored.get().getId();
            active = stored.get().isActive();
            synchronize(stored.get(), userName, roles);
        }
        if (web) {
            // Recorded after the role sync, because a change of the roles clears the time of the check (ADR-061).
            persistence.recordRolesVerified(profileId, clock.instant());
        }
        return new SignedIn(profileId, active ? roles : Set.of(), active);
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

    /** Only the owner and an admin see the profile in full and edit it. */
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
