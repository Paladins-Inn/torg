/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import de.paladinsinn.torg.core.security.MovingClock;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.Period;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The user profile (ADR-064): creation at the first login, immutable changes, roles, lock, the account lifecycle of the
 * Torg Codex, credentials, and the Discord link. Adapted from the DCIS tests {@code UserProfileTest} and
 * {@code UserProfileRolesVerifiedTest}. All data is synthetic.
 */
class UserProfileTest {
    private static final UUID ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UserProfile.Identity IDENTITY = new UserProfile.Identity("https://idp.invalid", "sub-1");

    private final MovingClock clock = new MovingClock();

    private UserProfile created() {
        return UserProfile.newFor(ID, IDENTITY, "syn-user", " Syn Name ", " syn@example.invalid ",
                Arrays.asList("admin", null), "Europe/Berlin", clock);
    }

    @Test
    void theFirstLoginCreatesAPrivateProfile() {
        UserProfile profile = created();

        assertThat(profile.getId()).isEqualTo(ID);
        assertThat(profile.identity()).isEqualTo(IDENTITY);
        assertThat(profile.getUserName()).isEqualTo("syn-user");
        assertThat(profile.getName()).isEqualTo("Syn Name");
        assertThat(profile.getEmail()).isEqualTo("syn@example.invalid");
        assertThat(profile.getRoles()).containsExactly("admin");
        assertThat(profile.getTimeZone()).isEqualTo("Europe/Berlin");
        assertThat(profile.isPubliclyVisible()).isFalse();
        assertThat(profile.getAttributes()).isEmpty();
        assertThat(profile.getCreated()).isEqualTo(MovingClock.START).isEqualTo(profile.getModified());
        assertThat(profile.isActive()).isTrue();
        assertThat(profile.hasRole("admin")).isTrue();
        assertThat(profile.hasDriveThruRpgApiKey()).isFalse();
        assertThat(profile.toString()).doesNotContain("syn@example.invalid", "Syn Name", "sub-1");
    }

    @Test
    void missingDataFallsBackToDefaults() {
        UserProfile profile = UserProfile.newFor(ID, IDENTITY, "syn-user", " ", " ", null, "Mars/Base", clock);
        assertThat(profile.getName()).isEqualTo("syn-user");
        assertThat(profile.getEmail()).isNull();
        assertThat(profile.getRoles()).isEmpty();
        assertThat(profile.getTimeZone()).isEqualTo("UTC");
        assertThat(UserProfile.newFor(ID, IDENTITY, "u", null, null, null, null, clock).getName()).isEqualTo("u");
        UserProfile bare = UserProfile.builder().id(ID).build();
        assertThat(bare.getRoles()).isEmpty();
        assertThat(bare.getAttributes()).isEmpty();
        assertThat(bare.getTimeZone()).isEqualTo("UTC");
        assertThatNullPointerException().isThrownBy(() -> new UserProfile.Identity(null, "s"));
        assertThatNullPointerException().isThrownBy(() -> new UserProfile.Identity("i", null));
    }

    @Test
    void detailsChangeWithoutTouchingIdentityAndRoles() {
        UserProfile profile = created();
        clock.advance(Duration.ofMinutes(1));

        UserProfile changed = profile.withDetails(" New ", true, " Europe/Paris ", Map.of("level", "high"), clock);

        assertThat(changed.getName()).isEqualTo("New");
        assertThat(changed.isPubliclyVisible()).isTrue();
        assertThat(changed.getTimeZone()).isEqualTo("Europe/Paris");
        assertThat(changed.getAttributes()).containsEntry("level", "high");
        assertThat(changed.getRoles()).isEqualTo(profile.getRoles());
        assertThat(changed.getModified()).isAfter(profile.getModified());
        UserProfile kept = changed.withDetails(null, false, null, null, clock);
        assertThat(kept.getName()).isNull();
        assertThat(kept.getTimeZone()).isEqualTo("Europe/Paris");
        assertThat(kept.getAttributes()).containsEntry("level", "high");
        assertThat(kept).isEqualTo(profile).hasSameHashCodeAs(profile);
    }

    @Test
    void newRolesAreNotVerifiedForApiKeys() {
        Instant verified = MovingClock.START;
        UserProfile profile = created().withRolesVerified(verified);
        assertThat(profile.getRolesVerified()).isEqualTo(verified);

        UserProfile changed = profile.withRoles(Set.of("chief-editor"), clock);
        assertThat(changed.getRoles()).containsExactly("chief-editor");
        assertThat(changed.getRolesVerified()).isNull();
        assertThat(changed.withRoles(null, clock).getRoles()).isEmpty();
        assertThat(changed.withUserName("renamed", clock).getUserName()).isEqualTo("renamed");
    }

    @Test
    void anAdminLocksAndUnlocks() {
        UserProfile locked = created().lock(clock);
        assertThat(locked.isLocked()).isTrue();
        assertThat(locked.isActive()).isFalse();
        clock.advance(Duration.ofMinutes(1));
        assertThat(locked.lock(clock).getLocked()).as("first lock time stays").isEqualTo(MovingClock.START);
        assertThat(locked.unlock(clock).isActive()).isTrue();
    }

    @Test
    void aClosedAccountIsPurgedAfterTheRetentionUnlessOnHold() {
        UserProfile closed = created().close(Period.ofYears(3), clock);
        Instant purgeAfter = Instant.parse("2029-12-24T10:00:00Z");

        assertThat(closed.isClosed()).isTrue();
        assertThat(closed.isActive()).isFalse();
        assertThat(closed.getClosedAt()).isEqualTo(MovingClock.START);
        assertThat(closed.getPurgeAfter()).isEqualTo(purgeAfter);
        assertThat(closed.isPurgeDue(purgeAfter.minusSeconds(1))).isFalse();
        assertThat(closed.isPurgeDue(purgeAfter)).isTrue();
        assertThat(closed.withRetentionHold(true, clock).isPurgeDue(purgeAfter)).isFalse();
        assertThat(created().isPurgeDue(purgeAfter)).isFalse();
        assertThat(created().toBuilder().closedAt(MovingClock.START).build().isPurgeDue(purgeAfter)).isFalse();

        clock.advance(Duration.ofDays(1));
        UserProfile again = closed.close(Period.ofYears(3), clock);
        assertThat(again.getClosedAt()).isEqualTo(MovingClock.START);
        assertThat(again.getPurgeAfter()).isEqualTo(purgeAfter);
        UserProfile reopened = closed.withRetentionHold(true, clock).reopen(clock);
        assertThat(reopened.isClosed()).isFalse();
        assertThat(reopened.getPurgeAfter()).isNull();
        assertThat(reopened.isRetentionHold()).isTrue();
    }

    @Test
    void credentialsAndTheDiscordLinkChange() {
        UserProfile withKey = created().withDriveThruRpgApiKey(" syn-key ", clock);
        assertThat(withKey.getDriveThruRpgApiKey()).isEqualTo("syn-key");
        assertThat(withKey.hasDriveThruRpgApiKey()).isTrue();
        assertThat(withKey.toString()).doesNotContain("syn-key");
        assertThat(withKey.withDriveThruRpgApiKey(null, clock).hasDriveThruRpgApiKey()).isFalse();

        UserProfile linked = created().withDiscordId("123456789012345678", "digest", clock);
        assertThat(linked.getDiscordId()).isEqualTo("123456789012345678");
        assertThat(linked.getDiscordIdDigest()).isEqualTo("digest");
        UserProfile unlinked = linked.withDiscordId(null, "ignored", clock);
        assertThat(unlinked.getDiscordId()).isNull();
        assertThat(unlinked.getDiscordIdDigest()).isNull();
    }

    @Test
    void theCollectionsAreReadOnly() {
        UserProfile profile = created();
        assertThatThrownBy(() -> profile.getRoles().add("x")).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> profile.getAttributes().put("x", "y"))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
