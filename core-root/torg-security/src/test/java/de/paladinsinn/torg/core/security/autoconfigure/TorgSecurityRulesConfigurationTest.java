/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.api.UserProfileApiController;
import de.paladinsinn.torg.core.security.application.port.out.UserProfileEventPublisher;
import de.paladinsinn.torg.core.security.application.service.HmacSecretDigest;
import de.paladinsinn.torg.core.security.domain.HistoryVisibility;
import de.paladinsinn.torg.core.security.domain.RolePolicy;
import de.paladinsinn.torg.core.security.domain.SecretDigest;
import de.paladinsinn.torg.core.security.domain.event.UserProfileClosed;
import de.paladinsinn.torg.core.security.web.UserProfileWebSettings;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * The configuration of the extensions of torg-security for the DCIS (ADR-053, ADR-056, ADR-061, ADR-064): the rules of
 * the role policy, the publisher of the events, the context of the digest of the API keys, and the switches of the
 * Discord link and the DriveThruRPG key. With the defaults, the Torg Codex keeps its behaviour.
 */
class TorgSecurityRulesConfigurationTest {
    private static final String KEY = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=";
    private final TorgSecurityAutoConfiguration configuration = new TorgSecurityAutoConfiguration();

    private static TorgSecurityProperties dcis() {
        TorgSecurityProperties properties = new TorgSecurityProperties();
        properties.getRoles().setFixed(List.of(Fixtures.HANDLER, Fixtures.COMMANDER, Fixtures.ORGA, Fixtures.JUDGE,
                Fixtures.ADMIN));
        properties.getRoles().setBaseRole(Fixtures.HANDLER);
        TorgSecurityProperties.RolePolicy policy = properties.getRolePolicy();
        policy.setGrants(Map.of(Fixtures.ORGA, List.of(Fixtures.JUDGE)));
        policy.setSelfService(List.of(Fixtures.HANDLER, Fixtures.COMMANDER));
        policy.setResignable(List.of(Fixtures.JUDGE, Fixtures.ORGA));
        policy.setNotOnOwn(List.of(Fixtures.ORGA));
        policy.setManagerRoles(List.of(Fixtures.JUDGE));
        policy.setKeyViewerRoles(List.of(Fixtures.JUDGE));
        policy.setRestoreRoles(List.of(Fixtures.JUDGE));
        policy.setIdSearchRoles(List.of(Fixtures.ORGA, Fixtures.JUDGE));
        policy.setOwnerRestores(true);
        properties.getVisibility().setPublicProfiles(true);
        properties.getProfile().getHistory().setReadAllRoles(List.of(Fixtures.JUDGE, Fixtures.ORGA));
        properties.getProfile().getHistory().setManualEntries(Map.of(Fixtures.HANDLER, List.of("public", "Private"),
                Fixtures.ORGA, List.of()));
        return properties;
    }

    @Test
    void thePropertiesBecomeTheRulesOfTheRolePolicy() {
        TorgSecurityProperties properties = dcis();
        RolePolicy policy = configuration.torgRolePolicy(configuration.torgRoleCatalogue(properties), properties);
        RolePolicy.Rules rules = policy.rules();
        assertThat(rules.selfService()).containsExactlyInAnyOrder(Fixtures.HANDLER, Fixtures.COMMANDER);
        assertThat(rules.resignable()).containsExactlyInAnyOrder(Fixtures.JUDGE, Fixtures.ORGA);
        assertThat(rules.notOnOwn()).containsExactly(Fixtures.ORGA);
        assertThat(rules.managerRoles()).containsExactly(Fixtures.JUDGE);
        assertThat(rules.keyViewerRoles()).containsExactly(Fixtures.JUDGE);
        assertThat(rules.restoreRoles()).containsExactly(Fixtures.JUDGE);
        assertThat(rules.idSearchRoles()).containsExactlyInAnyOrder(Fixtures.ORGA, Fixtures.JUDGE);
        assertThat(rules.ownerRestores()).isTrue();
        assertThat(rules.baseRole()).isEqualTo(Fixtures.HANDLER);
        assertThat(rules.publicProfiles()).isTrue();
        assertThat(rules.historyReadAllRoles()).containsExactlyInAnyOrder(Fixtures.JUDGE, Fixtures.ORGA);
        assertThat(rules.manualHistory()).containsEntry(Fixtures.HANDLER,
                Set.of(HistoryVisibility.PUBLIC, HistoryVisibility.PRIVATE)).containsEntry(Fixtures.ORGA, Set.of());
    }

    @Test
    void theDefaultsKeepThePlainPolicyAndAnUnknownVisibilityStopsTheStart() {
        assertThat(TorgSecurityAutoConfiguration.rules(new TorgSecurityProperties()))
                .isEqualTo(RolePolicy.Rules.NONE);
        TorgSecurityProperties unknown = new TorgSecurityProperties();
        unknown.getProfile().getHistory().setManualEntries(Map.of(Fixtures.ADMIN, List.of("loud")));
        assertThatIllegalArgumentException().isThrownBy(() -> TorgSecurityAutoConfiguration.rules(unknown))
                .withMessageContaining("loud");
        TorgSecurityProperties missing = new TorgSecurityProperties();
        java.util.Map<String, List<String>> entries = new java.util.HashMap<>();
        entries.put(Fixtures.ADMIN, null);
        missing.getProfile().getHistory().setManualEntries(entries);
        assertThat(TorgSecurityAutoConfiguration.rules(missing).manualHistory()).containsEntry(Fixtures.ADMIN,
                Set.of());
    }

    @Test
    void theEventsBecomeSpringApplicationEvents() {
        ApplicationEventPublisher spring = mock(ApplicationEventPublisher.class);
        UserProfileEventPublisher publisher = configuration.torgUserProfileEventPublisher(spring);
        UserProfileClosed event = new UserProfileClosed(UUID.randomUUID(), Set.of(), null, Instant.now());
        publisher.publish(event);
        verify(spring).publishEvent(event);
    }

    @Test
    void theDigestOfTheApiKeysUsesTheContextOfTheApplication() {
        TorgEncryptionProperties encryption = new TorgEncryptionProperties();
        encryption.setCurrentKey("test");
        encryption.getKeys().put("test", KEY);
        TorgSecurityProperties properties = new TorgSecurityProperties();
        assertThat(properties.getApiKeys().getDigestContext()).isEqualTo(HmacSecretDigest.API_KEY_CONTEXT);
        properties.getApiKeys().setDigestContext("dcis-api-key-digest-v1");

        SecretDigest digest = configuration.torgApiKeyDigest(encryption, properties);

        assertThat(digest.digest("secret").value()).isEqualTo(new HmacSecretDigest(Map.of("test", KEY), "test",
                "dcis-api-key-digest-v1").digest("secret").value()).isNotEqualTo(new HmacSecretDigest(
                Map.of("test", KEY), "test", HmacSecretDigest.API_KEY_CONTEXT).digest("secret").value());
        properties.getApiKeys().setDigestContext(" ");
        assertThatIllegalStateException().isThrownBy(() -> configuration.torgApiKeyDigest(encryption, properties))
                .withMessageContaining("digest-context");
        properties.getApiKeys().setDigestContext(null);
        assertThatIllegalStateException().isThrownBy(() -> configuration.torgApiKeyDigest(encryption, properties));
    }

    @Test
    void theSwitchesHideTheDiscordLinkAndTheDriveThruKey() {
        new WebApplicationContextRunner()
                .withUserConfiguration(TorgSecurityWebAndApiConfigurationTest.Ports.class, SecurityProperties.class,
                        TorgSecurityWebConfiguration.class, TorgSecurityApiConfiguration.class)
                .withPropertyValues("torg.security.web.enabled=true", "torg.security.api.enabled=true",
                        "torg.security.web.discord-link.enabled=false",
                        "torg.security.profile.drivethru-key.enabled=false")
                .run(context -> {
                    UserProfileWebSettings settings = context.getBean(UserProfileWebSettings.class);
                    assertThat(settings.discordLink()).isFalse();
                    assertThat(settings.driveThruKey()).isFalse();
                    assertThat(ReflectionTestUtils.getField(context.getBean(UserProfileApiController.class),
                            "driveThruKey")).isEqualTo(false);
                });
    }

    /** The properties of the main auto-configuration. */
    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(TorgSecurityProperties.class)
    static class SecurityProperties {
    }
}
