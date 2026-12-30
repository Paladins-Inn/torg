/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.application.port.in.DiscordIdTakenException;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.application.port.in.IssuedLinkCode;
import de.paladinsinn.torg.core.security.application.port.in.LinkCodeInvalidException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccessDeniedException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.out.LinkCodePersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfileEventPublisher;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.LinkCode;
import de.paladinsinn.torg.core.security.domain.LinkCodeSecret;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.SecretDigest;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
import de.paladinsinn.torg.core.security.domain.event.UserProfileChanged;
import lombok.Builder;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Use cases of the link of a Discord account (ADR-064). The code lives {@code linkCodeLifetime} (ten minutes by
 * default), is stored as keyed digest only, and is used up by its confirmation. The Discord id is stored encrypted in
 * the profile; its keyed digest makes it unique and findable. Logs never contain a code, a digest, or a Discord id.
 */
@Slf4j
@Builder
public class DiscordLinkService implements DiscordLink {
    @NonNull
    private final UserProfilePersistencePort profiles;
    @NonNull
    private final LinkCodePersistencePort codes;
    @NonNull
    private final ProfileAccess access;
    /** The digest of the link codes. */
    @NonNull
    private final SecretDigest codeDigest;
    /** The digest of the Discord ids. */
    @NonNull
    private final SecretDigest discordIdDigest;
    @NonNull
    private final Duration linkCodeLifetime;
    @NonNull
    private final SecureRandom random;
    @NonNull
    private final Clock clock;
    @NonNull
    @Builder.Default
    private final UserProfileEventPublisher events = UserProfileEventPublisher.NONE;

    @Override
    public IssuedLinkCode issueCode(final UUID profileId, final SecurityCaller caller) {
        UserProfile profile = profiles.findById(profileId)
                .filter(found -> access.manages(caller, found))
                .orElseThrow(() -> new ProfileNotFoundException(profileId));
        if (!access.owns(caller, profile) || !profile.isActive()) {
            log.info("Link code denied: the caller does not own the active profile. profile={}, caller={}",
                    profileId, caller.logId());
            throw new ProfileAccessDeniedException(caller.logId(), profileId);
        }
        LinkCodeSecret secret = LinkCodeSecret.generate(random);
        Instant expires = clock.instant().plus(linkCodeLifetime);
        codes.replace(new LinkCode(codeDigest.digest(secret.value()).value(), profileId, LinkCode.DISCORD, expires));
        log.info("Discord link code issued. profile={}, expires={}", profileId, expires);
        return new IssuedLinkCode(secret.value(), expires);
    }

    @Override
    public UUID confirm(final String code, final String discordUserId) {
        Optional<LinkCodeSecret> secret = LinkCodeSecret.parse(code);
        if (secret.isEmpty() || !UserProfilePolicy.isDiscordId(discordUserId)) {
            log.info("Discord link refused: malformed code or Discord id.");
            throw new LinkCodeInvalidException();
        }
        LinkCode stored = codes.find(codeDigest.candidates(secret.get().value()), LinkCode.DISCORD)
                .orElseThrow(() -> {
                    log.info("Discord link refused: unknown or used code.");
                    return new LinkCodeInvalidException();
                });
        codes.delete(stored);
        if (stored.isExpired(clock.instant())) {
            log.info("Discord link refused: expired code. profile={}", stored.profileId());
            throw new LinkCodeInvalidException();
        }
        UserProfile profile = profiles.findById(stored.profileId()).filter(UserProfile::isActive)
                .orElseThrow(() -> {
                    log.info("Discord link refused: the profile is missing or not active. profile={}",
                            stored.profileId());
                    return new LinkCodeInvalidException();
                });
        List<String> candidates = discordIdDigest.candidates(discordUserId);
        Optional<UserProfile> holder = profiles.findByDiscordIdDigest(candidates);
        if (holder.isPresent() && !holder.get().getId().equals(profile.getId())) {
            log.info("Discord link refused: the account is linked to another profile. profile={}", profile.getId());
            throw new DiscordIdTakenException();
        }
        profiles.save(profile.withDiscordId(discordUserId, discordIdDigest.digest(discordUserId).value(), clock));
        events.publish(new UserProfileChanged(profile.getId(), ProfileHistoryType.DISCORD_LINKED, profile.getId(),
                clock.instant()));
        log.info("Discord account linked. profile={}", profile.getId());
        return profile.getId();
    }

    @Override
    public UserProfile unlink(final UUID profileId, final SecurityCaller requester) {
        SecurityCaller caller = CurrentCaller.of(requester, profileId, profiles);
        // The Discord id is contact data: the owner and an admin remove the link, a manager does not (ADR-056).
        UserProfile profile = profiles.findById(profileId)
                .filter(found -> access.seesContactData(caller, found))
                .orElseThrow(() -> new ProfileNotFoundException(profileId));
        if (profile.getDiscordId() == null) {
            return profile;
        }
        UserProfile result = profiles.save(profile.withDiscordId(null, null, clock));
        events.publish(new UserProfileChanged(profileId, ProfileHistoryType.DISCORD_UNLINKED, caller.profileId(),
                clock.instant()));
        log.info("Discord account unlinked. profile={}, caller={}", profileId, caller.logId());
        return result;
    }

    @Override
    public Optional<UserProfile> findProfile(final String discordUserId) {
        if (!UserProfilePolicy.isDiscordId(discordUserId)) {
            return Optional.empty();
        }
        return profiles.findByDiscordIdDigest(discordIdDigest.candidates(discordUserId)).filter(UserProfile::isActive);
    }

    @Override
    public boolean isSuspended(final String discordUserId) {
        if (!UserProfilePolicy.isDiscordId(discordUserId)) {
            return false;
        }
        // A locked or closed profile keeps its Discord link, so the link still finds it (ADR-064).
        return profiles.findByDiscordIdDigest(discordIdDigest.candidates(discordUserId))
                .filter(profile -> !profile.isActive()).isPresent();
    }

    @Override
    public Optional<String> discordIdOf(final UUID profileId) {
        if (profileId == null) {
            return Optional.empty();
        }
        return profiles.findById(profileId).filter(UserProfile::isActive).map(UserProfile::getDiscordId);
    }
}
