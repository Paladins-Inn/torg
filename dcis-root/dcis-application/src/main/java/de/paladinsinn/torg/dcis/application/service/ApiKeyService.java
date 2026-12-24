/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.ApiKeyChange;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeyCommand;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeyDetails;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeyLogin;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeyNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeyQuery;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeySignIn;
import de.paladinsinn.torg.dcis.application.port.in.ApiKeyVisibility;
import de.paladinsinn.torg.dcis.application.port.in.IdentityProviderUnavailableException;
import de.paladinsinn.torg.dcis.application.port.in.InvalidApiKeyException;
import de.paladinsinn.torg.dcis.application.port.in.IssuedApiKey;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileNotFoundException;
import de.paladinsinn.torg.dcis.application.port.out.ApiKeyPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.event.JudgeRoleLost;
import de.paladinsinn.torg.dcis.domain.model.ApiKey;
import de.paladinsinn.torg.dcis.domain.model.ApiKeyDigest;
import de.paladinsinn.torg.dcis.domain.model.ApiKeyLifetime;
import de.paladinsinn.torg.dcis.domain.model.ApiKeySecret;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserProfilePolicy;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Use cases of the API keys of the user profiles (ADR-061).
 *
 * <ul>
 *     <li>Only the owner of a profile creates its keys and changes their description, roles, and expiry. Only
 *     {@code ADMIN} changes the rate limit of a key. The owner, {@code JUDGE}, and {@code ADMIN} list and revoke
 *     them (data protection concept); nobody else does, and nobody but the owner ever sees a secret.</li>
 *     <li>A new key gets 256 random bits; the service returns its secret once and stores only the prefix and the
 *     digest ({@link ApiKeyDigest}, SHA-256 by default).</li>
 *     <li>The roles of a key are a subset of the current roles of the owner, maybe none. Its expiry is required, in
 *     the future, and at most the maximum lifetime of its roles after the creation or the change
 *     ({@link ApiKeyLifetime}): two years without {@code JUDGE}, {@code ADMIN}, and {@code ORGA}, three months with
 *     one of them, by default. A change that makes a key privileged and keeps a later expiry is rejected.</li>
 *     <li>Creating, changing, and revoking write a {@code private} entry into the history of the profile (ADR-053),
 *     which names the key by its prefix only.</li>
 *     <li>The authentication accepts a key only if it exists, is not expired, and belongs to an active profile; it
 *     compares the digests in constant time and records the last use at most once per minute. A key without a stored
 *     expiry (first version) expires at its creation plus the maximum lifetime of its roles. The request gets the
 *     roles of the key that the owner still holds, so a role that the owner lost is never used.</li>
 *     <li>The roles stored in the profile count only while their last check at the identity provider is more recent
 *     than the role check interval (default 15 minutes). Otherwise the service reads the roles and the state of the
 *     account at the identity provider first, stores changed roles with a history entry, and refuses the key if the
 *     account is disabled or missing, or if the identity provider cannot answer (fail closed). So a role that Keycloak
 *     revokes, or an account that Keycloak disables, stops working through API keys within the interval, and at most
 *     one call per profile and interval reaches Keycloak.</li>
 *     <li>If the check finds that the role {@code JUDGE} was revoked, the service publishes {@link JudgeRoleLost}
 *     after the save, like every other path that changes the roles (ADR-056, ADR-060), so the active arbitrations of
 *     the judge go to the automatic assignment.</li>
 * </ul>
 *
 * <p>The service never logs a secret or a hash; the logs name the key by its id or its prefix.</p>
 *
 * @author klenkes74
 * @since 2.1.1
 */
@Slf4j
@RequiredArgsConstructor
public class ApiKeyService implements ApiKeyQuery, ApiKeyCommand, ApiKeyLogin {
    /** The violation code of an expiry that is not in the future. */
    public static final String EXPIRY_PAST = "violation.expiry-past";
    /** The violation code of an expiry beyond the maximum lifetime of the roles; the argument is the maximum. */
    public static final String EXPIRY_TOO_LATE = ApiKeyCommand.EXPIRY_TOO_LATE;
    /** The violation code of a rate limit out of range; the argument is the highest rate limit. */
    public static final String RATE_LIMIT_RANGE = ApiKeyCommand.RATE_LIMIT_RANGE;
    /** The field of the roles. */
    static final String FIELD_ROLES = "roles";
    /** The field of the rate limit. */
    static final String FIELD_RATE_LIMIT = "rateLimit";
    /** The history text of a changed key; the arguments are the prefix, the roles, the expiry, and the rate limit. */
    static final String CHANGED = "Changed API key %s: roles %s; expires %s; rate limit %s";
    /** The field of the description. */
    static final String FIELD_DESCRIPTION = "description";
    /** The field of the expiry. */
    static final String FIELD_EXPIRES = "expires";
    /** The history text of a new key; the argument is the prefix. */
    static final String CREATED = "Created API key %s";
    /** The history text of a revoked key; the argument is the prefix. */
    static final String REVOKED = "Revoked API key %s";
    /** The history text of roles that the check of an API key changed; the arguments are the granted and revoked roles. */
    static final String ROLES_CHECKED = "Synchronised roles with the identity provider for an API key: granted %s;"
            + " revoked %s";
    /** The default role check interval. */
    public static final Duration DEFAULT_ROLE_CHECK_INTERVAL = Duration.ofMinutes(15);

    @NonNull
    private final ApiKeyPersistencePort persistence;
    @NonNull
    private final UserProfilePersistencePort profiles;
    @NonNull
    private final IdentityProviderRolePort identityProvider;
    @NonNull
    private final SecureRandom random;
    @NonNull
    private final Clock clock;
    /** The stored roles of a profile count for an API key only while their last check is more recent than this. */
    @NonNull
    private final Duration roleCheckInterval;
    /** The port of the domain events; a revoked {@code JUDGE} publishes {@link JudgeRoleLost}. */
    @NonNull
    private final DcisEventPort events;
    /** The maximum lifetimes of the keys. */
    @NonNull
    private final ApiKeyLifetime lifetime;
    /** The digest of the stored keys. */
    @NonNull
    private final ApiKeyDigest digest;

    /**
     * Creates the service without domain events, for callers that have no arbitrations.
     *
     * @param persistence       the API keys.
     * @param profiles          the user profiles.
     * @param identityProvider  the roles and the state of the accounts at the identity provider.
     * @param random            the generator of the secrets.
     * @param clock             the clock.
     * @param roleCheckInterval the time after which the roles are checked at the identity provider again.
     */
    public ApiKeyService(
            final ApiKeyPersistencePort persistence, final UserProfilePersistencePort profiles,
            final IdentityProviderRolePort identityProvider, final SecureRandom random, final Clock clock,
            final Duration roleCheckInterval) {
        this(persistence, profiles, identityProvider, random, clock, roleCheckInterval, DcisEventPort.NONE);
    }

    /**
     * Creates the service with the default maximum lifetimes and the SHA-256 digest.
     *
     * @param persistence       the API keys.
     * @param profiles          the user profiles.
     * @param identityProvider  the roles and the state of the accounts at the identity provider.
     * @param random            the generator of the secrets.
     * @param clock             the clock.
     * @param roleCheckInterval the time after which the roles are checked at the identity provider again.
     * @param events            the port of the domain events.
     */
    public ApiKeyService(
            final ApiKeyPersistencePort persistence, final UserProfilePersistencePort profiles,
            final IdentityProviderRolePort identityProvider, final SecureRandom random, final Clock clock,
            final Duration roleCheckInterval, final DcisEventPort events) {
        this(persistence, profiles, identityProvider, random, clock, roleCheckInterval, events, ApiKeyLifetime.DEFAULT,
                ApiKeyDigest.sha256());
    }

    @Override
    public List<ApiKey> list(final UUID profileId, final OperativeCaller caller) {
        requireManager(profileId, caller);
        List<ApiKey> result = persistence.findByOwner(profileId);
        log.debug("Loaded API keys of user profile. profile={}, keys={}", profileId, result.size());
        return result;
    }

    @Override
    public ApiKey get(final UUID profileId, final UUID keyId, final OperativeCaller caller) {
        requireManager(profileId, caller);
        return keyOf(profileId, keyId);
    }

    @Override
    public ApiKeyLifetime lifetime() {
        return lifetime;
    }

    @Override
    public IssuedApiKey create(final UUID profileId, final ApiKeyDetails details, final OperativeCaller caller) {
        requireOwner(profileId, caller);
        UserProfile profile = activeProfile(profileId, caller, "created");
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<Violation> violations = violations(details, profile, now);
        if (!violations.isEmpty()) {
            log.info("API key not created: the data is invalid. profile={}, errors={}", profileId, violations);
            throw new InvalidApiKeyException(violations);
        }

        ApiKeySecret secret = ApiKeySecret.generate(random);
        ApiKey key = ApiKey.issue(profileId, secret, digest, details.description(), details.roles(),
                details.expires(), clock);
        ApiKey stored = persistence.create(key, entry(profileId, CREATED.formatted(key.getPrefix()), caller));
        log.info("API key created. profile={}, key={}, prefix={}, roles={}, expires={}",
                profileId, stored.getId(), stored.getPrefix(), stored.getRoles(), stored.getExpires());
        return new IssuedApiKey(stored, secret.value());
    }

    @Override
    public ApiKey update(
            final UUID profileId, final UUID keyId, final ApiKeyChange change, final OperativeCaller caller) {
        if (change == null || change.isEmpty()) {
            throw new IllegalArgumentException("The change of an API key changes nothing.");
        }
        if (change.details() != null) {
            requireEditor(profileId, caller);
        }
        if (change.rateLimit() != null) {
            requireAdmin(profileId, caller);
        }
        ApiKey key = keyOf(profileId, keyId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<Violation> violations = new ArrayList<>();
        ApiKey changed = key;
        if (change.details() != null) {
            UserProfile profile = activeProfile(profileId, caller, "changed");
            violations.addAll(violations(change.details(), profile, now));
            changed = changed.withDetails(change.details().description(), change.details().roles(),
                    change.details().expires(), clock);
        }
        if (change.rateLimit() != null) {
            int limit = change.rateLimit();
            if (limit != ApiKey.UNLIMITED && (limit < 1 || limit > ApiKey.MAX_RATE_LIMIT)) {
                violations.add(Violation.of(FIELD_RATE_LIMIT, RATE_LIMIT_RANGE, ApiKey.MAX_RATE_LIMIT));
            }
            changed = changed.withRateLimit(limit, clock);
        }
        if (!violations.isEmpty()) {
            log.info("API key not changed: the data is invalid. profile={}, key={}, errors={}", profileId, keyId,
                    violations);
            throw new InvalidApiKeyException(violations);
        }

        ApiKey result = changed;
        ApiKey stored = persistence.update(changed, entry(profileId, CHANGED.formatted(changed.getPrefix(),
                        names(changed.getRoles()), changed.getExpires(), rateLimitText(changed)), caller))
                .orElseThrow(() -> new ApiKeyNotFoundException(result.getId()));
        log.info("API key changed. profile={}, key={}, prefix={}, roles={}, expires={}, rateLimit={}",
                profileId, keyId, stored.getPrefix(), stored.getRoles(), stored.getExpires(), stored.getRateLimit());
        return stored;
    }

    @Override
    public void revoke(final UUID profileId, final UUID keyId, final OperativeCaller caller) {
        requireManager(profileId, caller);
        ApiKey key = keyOf(profileId, keyId);
        persistence.delete(key, entry(profileId, REVOKED.formatted(key.getPrefix()), caller));
        log.info("API key revoked. profile={}, key={}, prefix={}", profileId, keyId, key.getPrefix());
    }

    @Override
    public Optional<ApiKeySignIn> authenticate(final String presented) {
        Optional<ApiKeySecret> parsed = ApiKeySecret.parse(presented);
        if (parsed.isEmpty()) {
            log.info("API key refused: the value is no API key of the DCIS.");
            return Optional.empty();
        }
        ApiKeySecret secret = parsed.get();
        Optional<ApiKey> found = persistence.findByPrefix(secret.prefix()).stream()
                .filter(candidate -> candidate.matches(secret, digest))
                .findFirst();
        if (found.isEmpty()) {
            log.info("API key refused: unknown or revoked. prefix={}", secret.prefix());
            return Optional.empty();
        }
        ApiKey key = found.get();
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (key.isExpired(now, lifetime)) {
            log.info("API key refused: expired. key={}, expires={}", key.getId(), key.expiresAt(lifetime));
            return Optional.empty();
        }
        Optional<UserProfile> profile = profiles.findById(key.getOwnerProfileId())
                .filter(candidate -> !candidate.isDeleted());
        if (profile.isEmpty()) {
            log.info("API key refused: the user profile is missing or deactivated. key={}, profile={}",
                    key.getId(), key.getOwnerProfileId());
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
        // A role of the key that the owner lost is never used (ADR-061).
        Set<UserRole> roles = key.effectiveRoles(owner.getRoles());
        log.debug("API key accepted. key={}, profile={}, roles={}", key.getId(), owner.getId(), roles);
        return Optional.of(new ApiKeySignIn(key.getId(), key.getPrefix(), owner.getId(), owner.getUserName(),
                owner.getIssuer(), owner.getSubject(), roles, key.getRateLimit()));
    }

    /**
     * Returns the profile with roles that are recent enough for an API key (ADR-061): unchanged while the last check is
     * recent, otherwise with the roles of the identity provider.
     *
     * @return the profile; empty if the account is disabled or missing at the identity provider, or if the identity
     *         provider cannot answer.
     */
    private Optional<UserProfile> checkedRoles(final UserProfile profile, final OffsetDateTime now) {
        OffsetDateTime verified = profile.getRolesVerified();
        if (verified != null && verified.plus(roleCheckInterval).isAfter(now)) {
            return Optional.of(profile);
        }
        Optional<Set<UserRole>> active;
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
        Set<UserRole> roles = EnumSet.noneOf(UserRole.class);
        roles.addAll(active.get());
        if (difference(roles, profile.getRoles()).isEmpty() && difference(profile.getRoles(), roles).isEmpty()) {
            profiles.recordRolesVerified(profile.getId(), now);
            log.debug("Roles of user profile checked for an API key; unchanged. profile={}", profile.getId());
            return Optional.of(profile.toBuilder().rolesVerified(now).build());
        }
        // The call to the identity provider takes time: build the change on the current state of the profile, so a
        // deactivation or another change in the meantime is neither lost nor undone (lost update).
        Optional<UserProfile> current = profiles.findById(profile.getId()).filter(candidate -> !candidate.isDeleted());
        if (current.isEmpty()) {
            log.info("API key refused: the user profile was deactivated during the role check. profile={}",
                    profile.getId());
            return Optional.empty();
        }
        // The difference to the current roles decides the history entry and the event, not the snapshot of the start.
        Set<UserRole> granted = difference(roles, current.get().getRoles());
        Set<UserRole> revoked = difference(current.get().getRoles(), roles);
        UserProfile toSave = current.get().withRoles(roles, clock).toBuilder().rolesVerified(now).build();
        UserProfile saved = profiles.save(toSave, HistoryEntry.of(HistoryOwnerType.USER_PROFILE, profile.getId(),
                profile.getId(), HistoryType.PUBLIC, ROLES_CHECKED.formatted(names(granted), names(revoked)), clock));
        log.info("Roles of user profile synchronised for an API key. profile={}, granted={}, revoked={}",
                profile.getId(), granted, revoked);
        if (revoked.contains(UserRole.JUDGE)) {
            events.publish(new JudgeRoleLost(saved.getId()));
        }
        return Optional.of(saved);
    }

    private static Set<UserRole> difference(final Set<UserRole> minuend, final Set<UserRole> subtrahend) {
        Set<UserRole> result = EnumSet.noneOf(UserRole.class);
        result.addAll(minuend);
        result.removeAll(subtrahend);
        return result;
    }

    private static String names(final Set<UserRole> roles) {
        return roles.isEmpty() ? "none" : roles.stream().map(UserRole::name).collect(Collectors.joining(", "));
    }

    /**
     * The rules of the details of a key (ADR-061): a description, roles that the owner holds, and an expiry in the
     * future within the maximum lifetime of the roles from now.
     */
    private List<Violation> violations(
            final ApiKeyDetails details, final UserProfile profile, final OffsetDateTime now) {
        List<Violation> violations = new ArrayList<>();
        String text = details.description() == null ? "" : details.description().strip();
        if (text.isEmpty()) {
            violations.add(Violation.of(FIELD_DESCRIPTION, Violation.REQUIRED));
        } else if (text.length() > ApiKey.MAX_DESCRIPTION_LENGTH) {
            violations.add(Violation.of(FIELD_DESCRIPTION, Violation.LENGTH, 1, ApiKey.MAX_DESCRIPTION_LENGTH));
        }
        details.roles().stream().filter(role -> !profile.hasRole(role)).sorted()
                .forEach(role -> violations.add(Violation.of(FIELD_ROLES, UserProfilePolicy.ROLE_NOT_HELD,
                        role.name())));
        OffsetDateTime expires = details.expires();
        if (expires == null) {
            violations.add(Violation.of(FIELD_EXPIRES, Violation.REQUIRED));
        } else if (!expires.isAfter(now)) {
            violations.add(Violation.of(FIELD_EXPIRES, EXPIRY_PAST));
        } else if (expires.isAfter(lifetime.latestExpiry(details.roles(), now))) {
            violations.add(Violation.of(FIELD_EXPIRES, EXPIRY_TOO_LATE, lifetime.maximum(details.roles())));
        }
        return violations;
    }

    /** The active profile of the owner; a deactivated profile gets and changes no key. */
    private UserProfile activeProfile(final UUID profileId, final OperativeCaller caller, final String action) {
        UserProfile profile = profiles.findById(profileId)
                .orElseThrow(() -> new UserProfileNotFoundException(profileId));
        if (profile.isDeleted()) {
            log.info("API key not {}: the user profile is deactivated. profile={}", action, profileId);
            throw new OperativeAccessDeniedException(caller.logId(), profileId);
        }
        return profile;
    }

    /** The key of the profile; a key of another profile counts as missing. */
    private ApiKey keyOf(final UUID profileId, final UUID keyId) {
        return persistence.findById(keyId)
                .filter(found -> profileId.equals(found.getOwnerProfileId()))
                .orElseThrow(() -> new ApiKeyNotFoundException(keyId));
    }

    private static String rateLimitText(final ApiKey key) {
        return key.isRateLimited() ? key.getRateLimit() + "/min" : "unlimited";
    }

    /** Only the owner changes the description, the roles, and the expiry of a key (ADR-061). */
    private static void requireEditor(final UUID profileId, final OperativeCaller caller) {
        if (!ApiKeyVisibility.editsKeys(profileId, caller)) {
            log.info("API key change denied: the caller is not the owner of the user profile. profile={}, caller={}",
                    profileId, caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), profileId);
        }
    }

    /** Only an admin changes the rate limit of a key (ADR-061). */
    private static void requireAdmin(final UUID profileId, final OperativeCaller caller) {
        if (!ApiKeyVisibility.limitsKeys(caller)) {
            log.info("API key rate limit denied: the caller is no admin. profile={}, caller={}",
                    profileId, caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), profileId);
        }
    }

    /** Only the owner creates the keys of a profile (ADR-061). */
    private static void requireOwner(final UUID profileId, final OperativeCaller caller) {
        if (!ApiKeyVisibility.createsKeys(profileId, caller)) {
            log.info("API key denied: the caller is not the owner of the user profile. profile={}, caller={}",
                    profileId, caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), profileId);
        }
    }

    /** The owner, judges, and admins list and revoke the keys of a profile (ADR-061). */
    private static void requireManager(final UUID profileId, final OperativeCaller caller) {
        if (!ApiKeyVisibility.managesKeys(profileId, caller)) {
            log.info("API keys denied: the caller is neither the owner of the user profile nor judge or admin. "
                    + "profile={}, caller={}", profileId, caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), profileId);
        }
    }

    /** The {@code private} history entry of the profile: only the owner, judges, orgas, and admins read it. */
    private HistoryEntry entry(final UUID profileId, final String text, final OperativeCaller caller) {
        return HistoryEntry.of(HistoryOwnerType.USER_PROFILE, profileId, caller.profileId(), HistoryType.PRIVATE,
                text, clock);
    }
}
