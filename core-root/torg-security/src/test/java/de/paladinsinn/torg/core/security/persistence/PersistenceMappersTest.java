/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.persistence;

import de.paladinsinn.torg.core.security.domain.ApiKey;
import de.paladinsinn.torg.core.security.domain.LinkCode;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The MapStruct mappers of the persistence (ADR-014): every field reaches the other model, and the update of a stored
 * entity keeps what never changes. All data is synthetic.
 */
class PersistenceMappersTest {
    private static final Instant T1 = Instant.parse("2026-12-25T10:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-25T11:00:00Z");
    private static final Instant T3 = Instant.parse("2026-12-25T12:00:00Z");

    private final UserProfileEntityMapper profiles = new UserProfileEntityMapperImpl();
    private final ApiKeyEntityMapper keys = new ApiKeyEntityMapperImpl();
    private final ProfileHistoryEntityMapper events = new ProfileHistoryEntityMapperImpl();
    private final LinkCodeEntityMapper codes = new LinkCodeEntityMapperImpl();

    private static UserProfile profile() {
        return UserProfile.builder().id(UUID.randomUUID()).version(3L).created(T1).modified(T2)
                .issuer("https://sso.example.invalid/realms/syn").subject("sub-syn").userName("syn-user")
                .name("SYN User").email("syn@example.invalid").discordId("100000000000000001")
                .discordIdDigest("d".repeat(64)).driveThruRpgApiKey("syn-key").timeZone("Europe/Berlin")
                .publiclyVisible(true).roles(Set.of("admin", "chief-editor")).rolesVerified(T3).locked(T2)
                .closedAt(T2).purgeAfter(T3).retentionHold(true).attributes(Map.of("faction", "SYN")).build();
    }

    @Test
    void aProfileReachesTheEntityAndBackWithoutItsAttributes() {
        UserProfile profile = profile();

        TorgUserProfileEntity entity = profiles.toEntity(profile);
        assertThat(entity.getVersion()).as("set by JPA").isNull();
        assertThat(entity.getAttributes()).as("left to the adapter").isEmpty();
        entity.setVersion(3L);
        UserProfile back = profiles.toDomain(entity);

        assertThat(back).usingRecursiveComparison().ignoringFields("attributes").isEqualTo(profile);
        assertThat(back.getAttributes()).isEmpty();
    }

    @Test
    void theUpdateOfAProfileKeepsIdentityVersionCreationAndAttributes() {
        TorgUserProfileEntity entity = profiles.toEntity(profile());
        entity.setVersion(3L);
        entity.getAttributes().put("faction", "v1:test:stored");
        UUID id = entity.getId();

        profiles.update(UserProfile.builder().id(UUID.randomUUID()).version(9L).created(T3).modified(T3)
                .issuer("other").subject("other").userName("syn-renamed").roles(Set.of("admin"))
                .attributes(Map.of()).build(), entity);

        assertThat(entity.getId()).isEqualTo(id);
        assertThat(entity.getVersion()).isEqualTo(3L);
        assertThat(entity.getCreated()).isEqualTo(T1);
        assertThat(entity.getIssuer()).isEqualTo("https://sso.example.invalid/realms/syn");
        assertThat(entity.getSubject()).isEqualTo("sub-syn");
        assertThat(entity.getAttributes()).containsEntry("faction", "v1:test:stored");
        assertThat(entity.getModified()).isEqualTo(T3);
        assertThat(entity.getUserName()).isEqualTo("syn-renamed");
        assertThat(entity.getRoles()).containsExactly("admin");
        assertThat(entity.getEmail()).isNull();
        assertThat(entity.getLocked()).isNull();
        assertThat(entity.isRetentionHold()).isFalse();
    }

    @Test
    void anApiKeyReachesTheEntityAndBackAndAChangeKeepsTheDigest() {
        ApiKey key = ApiKey.builder().id(UUID.randomUUID()).version(2L).created(T1).modified(T2)
                .ownerProfileId(UUID.randomUUID()).prefix("torg_syn").secretHash("1".repeat(64)).digestKeyId("test")
                .description("SYN").roles(Set.of("admin")).expires(T3).lastUsed(T2).rateLimit(5).build();

        TorgApiKeyEntity entity = keys.toEntity(key);
        assertThat(entity.getVersion()).isNull();
        entity.setVersion(2L);
        assertThat(keys.toDomain(entity)).usingRecursiveComparison().isEqualTo(key);

        keys.update(ApiKey.builder().id(UUID.randomUUID()).version(7L).created(T3).modified(T3)
                .ownerProfileId(UUID.randomUUID()).prefix("torg_other").secretHash("2".repeat(64))
                .digestKeyId("other").description("SYN changed").roles(Set.of("chief-editor")).expires(T2)
                .lastUsed(T3).rateLimit(9).build(), entity);

        assertThat(keys.toDomain(entity)).usingRecursiveComparison().isEqualTo(key.toBuilder()
                .description("SYN changed").roles(Set.of("chief-editor")).expires(T2).rateLimit(9).modified(T3)
                .build());
    }

    @Test
    void historyEventsAndLinkCodesReachTheEntityAndBack() {
        ProfileHistoryEvent event = new ProfileHistoryEvent(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                ProfileHistoryType.LOCKED, "SYN", T1);
        LinkCode code = new LinkCode("3".repeat(64), UUID.randomUUID(), LinkCode.DISCORD, T2);

        assertThat(events.toDomain(events.toEntity(event))).isEqualTo(event);
        assertThat(codes.toDomain(codes.toEntity(code))).isEqualTo(code);
    }
}
