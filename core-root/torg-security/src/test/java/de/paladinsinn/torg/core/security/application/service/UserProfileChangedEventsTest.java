/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyChange;
import de.paladinsinn.torg.core.security.application.port.in.ApiKeyDetails;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileChanges;
import de.paladinsinn.torg.core.security.application.port.out.ApiKeyPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.IdentityProviderRolePort;
import de.paladinsinn.torg.core.security.application.port.out.LinkCodePersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.ApiKeyFormat;
import de.paladinsinn.torg.core.security.domain.ApiKeyLifetime;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.ProfileExtensions;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.UserProfilePolicy;
import de.paladinsinn.torg.core.security.domain.event.UserProfileChanged;
import de.paladinsinn.torg.core.security.domain.event.UserProfileEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Every change of a profile publishes its kind and the user who made it; an unchanged profile publishes nothing. */
class UserProfileChangedEventsTest {
    private static final String ISSUER = "https://idp.invalid";
    private static final UUID OWN_ID = UUID.fromString("0d000000-0000-4000-8000-000000000001");
    private static final UUID ADMIN_ID = UUID.fromString("0d000000-0000-4000-8000-000000000002");
    private static final SecurityCaller OWNER = new SecurityCaller(OWN_ID, ISSUER, "sub-own", Set.of());
    private static final SecurityCaller ADMIN = new SecurityCaller(ADMIN_ID, ISSUER, "sub-admin",
            Set.of(Fixtures.ADMIN));

    private final MovingClock clock = new MovingClock();
    private final UserProfilePersistencePort profiles = mock(UserProfilePersistencePort.class);
    private final ProfileHistoryPersistencePort history = mock(ProfileHistoryPersistencePort.class);
    private final ProfileAccess access = new ProfileAccess(Fixtures.dcisPolicy(true));
    private final List<UserProfileEvent> published = new ArrayList<>();
    private UserProfileService service;
    private UserProfile stored;

    @BeforeEach
    void setUp() {
        service = new UserProfileService(profiles, history, mock(IdentityProviderRolePort.class),
                new UserProfilePolicy(new ProfileExtensions(List.of())), access, List.of(), clock, UUID::randomUUID,
                published::add);
        stored = UserProfile.newFor(OWN_ID, new UserProfile.Identity(ISSUER, "sub-own"), "syn-own", "Syn Own", null,
                Set.of(), null, clock).toBuilder().version(1L).build();
        when(profiles.findById(OWN_ID)).thenAnswer(call -> Optional.of(stored));
        when(profiles.lockAndReadRoles(any(), any())).thenReturn(Fixtures.EVERY_ROLE);
        when(profiles.save(any())).thenAnswer(call -> {
            stored = call.getArgument(0);
            return stored;
        });
        when(history.append(any())).thenAnswer(call -> call.getArgument(0));
    }

    private void assertPublished(final UUID actor, final ProfileHistoryType... changes) {
        assertThat(published).allSatisfy(event -> {
            assertThat(event.profileId()).isEqualTo(OWN_ID);
            assertThat(event.actorProfileId()).isEqualTo(actor);
            assertThat(event.occurredAt()).isEqualTo(clock.instant());
        }).filteredOn(UserProfileChanged.class::isInstance).extracting(event -> ((UserProfileChanged) event).change())
                .containsExactly(changes);
        published.clear();
    }

    @Test
    void theOwnerChangesTheDataTheKeyAndTheHistory() {
        var changes = new UserProfileChanges(null, "Syn Own", true, stored.getTimeZone(), null);
        service.update(OWN_ID, changes, OWNER);
        service.update(OWN_ID, changes, OWNER);
        service.removeDriveThruRpgApiKey(OWN_ID, OWNER);
        service.setDriveThruRpgApiKey(OWN_ID, "synthetic", OWNER);
        service.removeDriveThruRpgApiKey(OWN_ID, OWNER);

        assertPublished(OWN_ID, ProfileHistoryType.MODIFIED, ProfileHistoryType.DRIVETHRU_KEY_SET,
                ProfileHistoryType.DRIVETHRU_KEY_REMOVED);
    }

    @Test
    void theAdminRunsTheLifecycle() {
        var lifecycle = new AccountLifecycleService(profiles, mock(LinkCodePersistencePort.class), access,
                Period.ofYears(3), clock, published::add);
        service.lock(OWN_ID, ADMIN);
        service.unlock(OWN_ID, ADMIN);
        lifecycle.setRetentionHold(OWN_ID, true, ADMIN);
        lifecycle.setRetentionHold(OWN_ID, false, ADMIN);
        service.addHistoryEntry(OWN_ID, HistoryVisibility.PRIVATE, "Synthetic note", ADMIN);
        stored = stored.close(Period.ofYears(3), clock);
        service.restore(OWN_ID, ADMIN);

        assertPublished(ADMIN_ID, ProfileHistoryType.LOCKED, ProfileHistoryType.UNLOCKED,
                ProfileHistoryType.RETENTION_HOLD_SET, ProfileHistoryType.RETENTION_HOLD_RELEASED,
                ProfileHistoryType.NOTE, ProfileHistoryType.RESTORED);
    }

    @Test
    void theDiscordLinkAndTheApiKeysPublishTheirChanges() {
        var digest = new HmacSecretDigest(Map.of("k1", Fixtures.KEY), "k1", HmacSecretDigest.API_KEY_CONTEXT);
        var discord = DiscordLinkService.builder().profiles(profiles).codes(mock(LinkCodePersistencePort.class))
                .access(access).codeDigest(digest).discordIdDigest(digest).linkCodeLifetime(Duration.ofMinutes(10))
                .random(new SecureRandom()).clock(clock).events(published::add).build();
        stored = stored.withDiscordId("123456789012345678", "digest", clock);
        discord.unlink(OWN_ID, OWNER);

        ApiKeyPersistencePort keys = mock(ApiKeyPersistencePort.class);
        when(keys.create(any())).thenAnswer(call -> call.getArgument(0));
        when(keys.update(any())).thenAnswer(call -> Optional.of(call.getArgument(0)));
        var apiKeys = ApiKeyService.builder().persistence(keys).profiles(profiles)
                .identityProvider(mock(IdentityProviderRolePort.class)).access(access).format(new ApiKeyFormat("syn_"))
                .digest(digest).lifetime(new ApiKeyLifetime(Period.ofYears(2), Period.ofMonths(3), Set.of()))
                .roleCheckInterval(Duration.ofMinutes(15)).random(new SecureRandom()).clock(clock)
                .ids(UUID::randomUUID).events(published::add).build();
        var details = new ApiKeyDetails("syn", Set.of(), clock.instant().plus(Duration.ofDays(30)));
        var key = apiKeys.create(OWN_ID, details, OWNER).key();
        when(keys.findById(key.getId())).thenReturn(Optional.of(key));
        apiKeys.update(OWN_ID, key.getId(), new ApiKeyChange(details, null), OWNER);
        apiKeys.revoke(OWN_ID, key.getId(), OWNER);
        assertThat(published).allSatisfy(event -> assertThat(event).asString().doesNotContain("123456789012345678"));

        assertPublished(OWN_ID, ProfileHistoryType.DISCORD_UNLINKED, ProfileHistoryType.API_KEY_CREATED,
                ProfileHistoryType.API_KEY_CHANGED, ProfileHistoryType.API_KEY_REVOKED);
    }

    @Test
    void theEventNeedsTheProfileTheChangeAndTheTime() {
        var now = clock.instant();
        assertThatNullPointerException().isThrownBy(() -> new UserProfileChanged(null, ProfileHistoryType.NOTE, null, now));
        assertThatNullPointerException().isThrownBy(() -> new UserProfileChanged(OWN_ID, null, null, now));
        assertThatNullPointerException().isThrownBy(() -> new UserProfileChanged(OWN_ID, ProfileHistoryType.NOTE, null, null));
    }
}
