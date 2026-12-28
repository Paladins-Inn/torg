/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.application.port.in.ApiKeyChange;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyCommand;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyDetails;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyLogin;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyQuery;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeySignIn;
import de.paladinsinn.torg.core.security.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.core.security.application.port.in.InvalidApiKeyException;
import de.paladinsinn.torg.core.security.application.port.in.IssuedApiKey;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccessDeniedException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.out.ApiKeyPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfileEventPublisher;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.ApiKey;
import de.paladinsinn.torg.core.security.domain.ApiKeyFormat;
import de.paladinsinn.torg.core.security.domain.ApiKeyLifetime;
import de.paladinsinn.torg.core.security.domain.ApiKeySecret;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.SecretDigest;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.Violation;
import de.paladinsinn.torg.core.security.domain.event.RoleChangeCause;
import de.paladinsinn.torg.core.security.domain.event.UserProfileChanged;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRolesChanged;
import lombok.Builder;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Use cases of the API keys of the user profiles (ADR-061, ADR-064).
 * <ul>
 *     <li>Only the owner of an active profile creates its keys and changes their description, roles, and expiry; only
 *     an admin changes the rate limit; the owner, an admin, and the key-viewer roles of the role policy list and
 *     revoke the keys.</li>
 *     <li>The roles of a key are a subset of the roles of the owner; its expiry lies in the future and within the
 *     maximum lifetime of its roles ({@link ApiKeyLifetime}).</li>
 *     <li>Creating, changing, and revoking write an event into the history of the profile that names the key by its
 *     prefix only.</li>
 *     <li>The authentication accepts a key only if it exists, is not expired, and belongs to an active profile; it
 *     compares the digests in constant time and records the last use at most once per minute. The request gets the
 *     roles of the key that the owner still holds.</li>
 *     <li>The roles stored in the profile count only while their last check at the identity provider is more recent
 *     than the role check interval. Otherwise the service reads the roles of the active account first, stores changed
 *     roles with a history event, and refuses the key if the account is disabled or missing, or if the identity
 *     provider cannot answer (fail closed). A change of the stored roles publishes {@link UserProfileRolesChanged}
 *     in the transaction.</li>
 * </ul>
 * <p>The service never logs a secret or a digest; the logs name a key by its id or prefix.</p>
 */
@Slf4j
@Builder
public class ApiKeyService implements ApiKeyQuery, ApiKeyCommand, ApiKeyLogin {
    private static final String FIELD_DESCRIPTION = "description";
    private static final String FIELD_ROLES = "roles";
    private static final String FIELD_EXPIRES = "expires";
    private static final String FIELD_RATE_LIMIT = "rateLimit";

    @NonNull
    private final ApiKeyPersistencePort persistence;
    @NonNull
    private final UserProfilePersistencePort profiles;
    @NonNull
    private final IdentityProviderRolePort identityProvider;
    @NonNull
    private final ProfileAccess access;
    @NonNull
    private final ApiKeyFormat format;
    @NonNull
    private final SecretDigest digest;
    @NonNull
    private final ApiKeyLifetime lifetime;
    /** The stored roles of a profile count for an API key only while their last check is more recent than this. */
    @NonNull
    private final Duration roleCheckInterval;
    @NonNull
    private final SecureRandom random;
    @NonNull
    private final Clock clock;
    @NonNull
    private final Supplier<UUID> ids;
    /** Publishes the events of the changes of the roles; none by default. */
    @NonNull
    @Builder.Default
    private final UserProfileEventPublisher events = UserProfileEventPublisher.NONE;

    @Override
    public List<ApiKey> list(final UUID profileId, final SecurityCaller caller) {
        requireManager(profileId, caller);
        return persistence.findByOwner(profileId);
    }

    @Override
    public ApiKey get(final UUID profileId, final UUID keyId, final SecurityCaller caller) {
        requireManager(profileId, caller);
        return keyOf(profileId, keyId);
    }

    @Override
    public ApiKeyLifetime lifetime() {
        return lifetime;
    }

    @Override
    public IssuedApiKey create(final UUID profileId, final ApiKeyDetails details, final SecurityCaller caller) {
        requireOwner(profileId, caller);
        UserProfile profile = activeProfile(profileId, caller);
        Instant now = clock.instant();
        List<Violation> violations = violations(details, profile, now);
        if (!violations.isEmpty()) {
            log.info("API key not created: the data is invalid. profile={}, errors={}", profileId, codes(violations));
            throw new InvalidApiKeyException(violations);
        }
        ApiKeySecret secret = format.generate(random);
        ApiKey key = ApiKey.issue(ids.get(), profileId, secret, digest, details.description(), details.roles(),
                details.expires(), clock);
        ApiKey stored = persistence.create(key, event(profileId, caller.profileId(),
                ProfileHistoryType.API_KEY_CREATED, "prefix: " + key.getPrefix() + "; roles: " + names(key.getRoles())
                        + "; expires: " + key.getExpires()));
        events.publish(new UserProfileChanged(profileId, ProfileHistoryType.API_KEY_CREATED, caller.profileId(),
                clock.instant()));
        log.info("API key created. profile={}, key={}, prefix={}, roles={}, expires={}", profileId, stored.getId(),
                stored.getPrefix(), stored.getRoles(), stored.getExpires());
        return new IssuedApiKey(stored, secret.value());
    }

    @Override
    public ApiKey update(final UUID profileId, final UUID keyId, final ApiKeyChange change,
                         final SecurityCaller requester) {
        if (change == null || change.isEmpty()) {
            throw new IllegalArgumentException("The change of an API key changes nothing.");
        }
        SecurityCaller caller = CurrentCaller.of(requester, profileId, profiles);
        if (change.details() != null) {
            requireOwner(profileId, caller);
        }
        if (change.rateLimit() != null && !access.isAdmin(caller)) {
            log.info("API key rate limit denied: the caller is no admin. profile={}, caller={}", profileId,
                    caller.logId());
            throw new ProfileAccessDeniedException(caller.logId(), profileId);
        }
        ApiKey key = keyOf(profileId, keyId);
        List<Violation> violations = new ArrayList<>();
        ApiKey changed = key;
        if (change.details() != null) {
            UserProfile profile = activeProfile(profileId, caller);
            violations.addAll(violations(change.details(), profile, clock.instant()));
            changed = changed.withDetails(change.details().description(), change.details().roles(),
                    change.details().expires(), clock);
        }
        if (change.rateLimit() != null) {
            int limit = change.rateLimit();
            if (limit != ApiKey.UNLIMITED && (limit < 1 || limit > ApiKey.MAX_RATE_LIMIT)) {
                violations.add(Violation.of(FIELD_RATE_LIMIT, Violation.RATE_LIMIT_RANGE, ApiKey.MAX_RATE_LIMIT));
            }
            changed = changed.withRateLimit(limit, clock);
        }
        if (!violations.isEmpty()) {
            log.info("API key not changed: the data is invalid. profile={}, key={}, errors={}", profileId, keyId,
                    codes(violations));
            throw new InvalidApiKeyException(violations);
        }
        ApiKey stored = persistence.update(changed, event(profileId, caller.profileId(),
                        ProfileHistoryType.API_KEY_CHANGED, "prefix: " + changed.getPrefix() + "; roles: "
                                + names(changed.getRoles()) + "; expires: " + changed.getExpires() + "; rate limit: "
                                + (changed.isRateLimited() ? changed.getRateLimit() + "/min" : "unlimited")))
                .orElseThrow(() -> new ApiKeyNotFoundException(keyId));
        events.publish(new UserProfileChanged(profileId, ProfileHistoryType.API_KEY_CHANGED, caller.profileId(),
                clock.instant()));
        log.info("API key changed. profile={}, key={}, roles={}, expires={}, rateLimit={}", profileId, keyId,
                stored.getRoles(), stored.getExpires(), stored.getRateLimit());
        return stored;
    }

    @Override
    public void revoke(final UUID profileId, final UUID keyId, final SecurityCaller requester) {
        SecurityCaller caller = CurrentCaller.of(requester, profileId, profiles);
        requireManager(profileId, caller);
        ApiKey key = keyOf(profileId, keyId);
        persistence.delete(key, event(profileId, caller.profileId(), ProfileHistoryType.API_KEY_REVOKED,
                "prefix: " + key.getPrefix()));
        events.publish(new UserProfileChanged(profileId, ProfileHistoryType.API_KEY_REVOKED, caller.profileId(),
                clock.instant()));
        log.info("API key revoked. profile={}, key={}, prefix={}", profileId, keyId, key.getPrefix());
    }

    @Override
    public Optional<ApiKeySignIn> authenticate(final String presented) {
        Optional<ApiKeySecret> parsed = format.parse(presented);
        if (parsed.isEmpty()) {
            log.info("API key refused: the value is no API key of this application.");
            return Optional.empty();
        }
        ApiKeySecret secret = parsed.get();
        Optional<ApiKey> found = persistence.findByPrefix(secret.prefix()).stream()
                .filter(candidate -> candidate.matches(secret, digest)).findFirst();
        if (found.isEmpty()) {
            log.info("API key refused: unknown or revoked. prefix={}", secret.prefix());
            return Optional.empty();
        }
        ApiKey key = found.get();
        Instant now = clock.instant();
        if (key.isExpired(now)) {
            log.info("API key refused: expired. key={}, expires={}", key.getId(), key.getExpires());
            return Optional.empty();
        }
        Optional<UserProfile> profile = profiles.findById(key.getOwnerProfileId()).filter(UserProfile::isActive);
        if (profile.isEmpty()) {
            log.info("API key refused: the user profile is missing or not active. key={}, profile={}", key.getId(),
                    key.getOwnerProfileId());
            return Optional.empty();
        }
        Optional<UserProfile> checked = checkedRoles(profile.get(), now);
        if (checked.isEmpty()) {
            return Optional.empty();
        }
        if (key.needsUsageUpdate(now)) {
            persistence.recordUse(key.getId(), now);
        }
        UserProfile owner = checked.get();
        Set<String> roles = key.effectiveRoles(owner.getRoles());
        log.debug("API key accepted. key={}, profile={}, roles={}", key.getId(), owner.getId(), roles);
        return Optional.of(new ApiKeySignIn(key.getId(), key.getPrefix(), owner.getId(), owner.getUserName(),
                owner.getIssuer(), owner.getSubject(), roles, key.getRateLimit()));
    }

    /**
     * Returns the profile with roles that are recent enough for an API key (ADR-061).
     *
     * @return the profile; empty if the account is disabled or missing at the identity provider, if the identity
     *         provider cannot answer, or if the profile stopped being active meanwhile.
     */
    private Optional<UserProfile> checkedRoles(final UserProfile profile, final Instant now) {
        Instant verified = profile.getRolesVerified();
        if (verified != null && verified.plus(roleCheckInterval).isAfter(now)) {
            return Optional.of(profile);
        }
        Optional<Set<String>> active;
        try {
            active = identityProvider.activeRoles(profile.getSubject());
        } catch (IdentityProviderUnavailableException failure) {
            log.warn("API key refused: the roles cannot be checked at the identity provider. profile={}, reason={}",
                    profile.getId(), failure.getMessage());
            return Optional.empty();
        }
        if (active.isEmpty()) {
            log.info("API key refused: the account is disabled or missing at the identity provider. profile={}",
                    profile.getId());
            return Optional.empty();
        }
        Set<String> roles = access.policy().catalogue().knownOf(active.get());
        if (roles.equals(profile.getRoles())) {
            profiles.recordRolesVerified(profile.getId(), now);
            return Optional.of(profile.withRolesVerified(now));
        }
        // Build the change on the current state of the profile, so a change in the meantime is not lost.
        Optional<UserProfile> current = profiles.findById(profile.getId()).filter(UserProfile::isActive);
        if (current.isEmpty()) {
            log.info("API key refused: the user profile stopped being active during the role check. profile={}",
                    profile.getId());
            return Optional.empty();
        }
        Set<String> granted = difference(roles, current.get().getRoles());
        Set<String> revoked = difference(current.get().getRoles(), roles);
        UserProfile saved = profiles.save(current.get().withRoles(roles, clock).withRolesVerified(now),
                event(profile.getId(), profile.getId(), ProfileHistoryType.ROLES_SYNCHRONIZED,
                        "API key check; granted: " + names(granted) + "; revoked: " + names(revoked)));
        events.publish(new UserProfileRolesChanged(profile.getId(), current.get().getRoles(), roles,
                RoleChangeCause.API_KEY_CHECK, null, now));
        log.info("Roles of user profile synchronised for an API key. profile={}, granted={}, revoked={}",
                profile.getId(), granted, revoked);
        return Optional.of(saved);
    }

    /** The rules of the details: a description, roles that the owner holds, and an expiry within the lifetime. */
    private List<Violation> violations(final ApiKeyDetails details, final UserProfile profile, final Instant now) {
        List<Violation> violations = new ArrayList<>();
        String text = details.description() == null ? "" : details.description().strip();
        if (text.isEmpty()) {
            violations.add(Violation.of(FIELD_DESCRIPTION, Violation.REQUIRED));
        } else if (text.length() > ApiKey.MAX_DESCRIPTION_LENGTH) {
            violations.add(Violation.of(FIELD_DESCRIPTION, Violation.LENGTH, 1, ApiKey.MAX_DESCRIPTION_LENGTH));
        }
        new TreeSet<>(details.roles()).stream().filter(role -> !profile.hasRole(role))
                .forEach(role -> violations.add(Violation.of(FIELD_ROLES, Violation.ROLE_NOT_HELD, role)));
        Instant expires = details.expires();
        if (expires == null) {
            violations.add(Violation.of(FIELD_EXPIRES, Violation.REQUIRED));
        } else if (!expires.isAfter(now)) {
            violations.add(Violation.of(FIELD_EXPIRES, Violation.EXPIRY_PAST));
        } else if (expires.isAfter(lifetime.latestExpiry(details.roles(), now))) {
            violations.add(Violation.of(FIELD_EXPIRES, Violation.EXPIRY_TOO_LATE, lifetime.maximum(details.roles())));
        }
        return violations;
    }

    /** The active profile; a locked or closed profile gets and changes no key. */
    private UserProfile activeProfile(final UUID profileId, final SecurityCaller caller) {
        UserProfile profile = profiles.findById(profileId).orElseThrow(() -> new ProfileNotFoundException(profileId));
        if (!profile.isActive()) {
            log.info("API key not changed: the user profile is not active. profile={}", profileId);
            throw new ProfileAccessDeniedException(caller.logId(), profileId);
        }
        return profile;
    }

    /** The key of the profile; a key of another profile counts as missing. */
    private ApiKey keyOf(final UUID profileId, final UUID keyId) {
        return persistence.findById(keyId).filter(found -> profileId.equals(found.getOwnerProfileId()))
                .orElseThrow(() -> new ApiKeyNotFoundException(keyId));
    }

    private static void requireOwner(final UUID profileId, final SecurityCaller caller) {
        if (!caller.owns(profileId)) {
            log.info("API key denied: the caller is not the owner of the user profile. profile={}, caller={}",
                    profileId, caller.logId());
            throw new ProfileAccessDeniedException(caller.logId(), profileId);
        }
    }

    private void requireManager(final UUID profileId, final SecurityCaller caller) {
        if (!access.managesKeys(caller, profileId)) {
            log.info("API keys denied: the caller is neither the owner nor an admin. profile={}, caller={}",
                    profileId, caller.logId());
            throw new ProfileAccessDeniedException(caller.logId(), profileId);
        }
    }

    private ProfileHistoryEvent event(final UUID profileId, final UUID creator, final ProfileHistoryType type,
                                      final String data) {
        return ProfileHistoryEvent.of(ids.get(), profileId, creator, type, data, clock);
    }

    private static Set<String> difference(final Set<String> minuend, final Set<String> subtrahend) {
        Set<String> result = new TreeSet<>(minuend);
        result.removeAll(subtrahend);
        return result;
    }

    private static String names(final Set<String> roles) {
        return roles.isEmpty() ? "none" : String.join(", ", roles);
    }

    private static List<String> codes(final List<Violation> violations) {
        return violations.stream().map(Violation::code).toList();
    }
}
