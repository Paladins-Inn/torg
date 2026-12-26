/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.security.Fixtures;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

/**
 * The fail-fast check of the configuration (ADR-064): the start fails without encryption key and, with the profile
 * {@code sso}, without a complete SSO configuration; the message names the properties, never their values.
 */
class TorgSecurityStartupCheckTest {
    private static TorgEncryptionProperties encryption(final String current, final Map<String, String> keys) {
        TorgEncryptionProperties properties = new TorgEncryptionProperties();
        properties.setCurrentKey(current);
        properties.getKeys().putAll(keys);
        return properties;
    }

    private static MockEnvironment sso() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("sso");
        return environment;
    }

    @Test
    void theEncryptionNeedsTheCurrentKeyAndItsKey() {
        MockEnvironment environment = new MockEnvironment();

        assertThatIllegalStateException().isThrownBy(() -> TorgSecurityStartupCheck.check(environment,
                encryption(null, Map.of()))).withMessageContaining("torg.encryption.current-key");
        assertThatIllegalStateException().isThrownBy(() -> TorgSecurityStartupCheck.check(environment,
                encryption(" ", Map.of()))).withMessageContaining("torg.encryption.current-key");
        assertThatIllegalStateException().isThrownBy(() -> TorgSecurityStartupCheck.check(environment,
                encryption("syn-1", Map.of("syn-2", Fixtures.KEY)))).withMessageContaining("keys")
                .withMessageNotContaining(" of the profile sso");
        assertThatIllegalStateException().isThrownBy(() -> TorgSecurityStartupCheck.check(environment,
                encryption("syn-1", Map.of("syn-1", " ")))).withMessageContaining("keys");
        assertThat(TorgSecurityStartupCheck.check(environment, encryption("syn-1", Map.of("syn-1", Fixtures.KEY)))
                .sso()).isFalse();
    }

    @Test
    void theProfileSsoNeedsClientProviderAndResourceServer() {
        TorgEncryptionProperties keys = encryption("syn-1", Map.of("syn-1", Fixtures.KEY));
        MockEnvironment empty = sso();

        assertThatIllegalStateException().isThrownBy(() -> TorgSecurityStartupCheck.check(empty, keys))
                .withMessageContaining(" of the profile sso")
                .withMessageContaining(TorgSecurityStartupCheck.CLIENT_ID)
                .withMessageContaining(TorgSecurityStartupCheck.CLIENT_SECRET)
                .withMessageContaining(TorgSecurityStartupCheck.ISSUER)
                .withMessageContaining(TorgSecurityStartupCheck.RESOURCE_ISSUER);

        MockEnvironment complete = sso()
                .withProperty(TorgSecurityStartupCheck.CLIENT_ID, "syn-codex")
                .withProperty(TorgSecurityStartupCheck.CLIENT_SECRET, "syn-secret")
                .withProperty(TorgSecurityStartupCheck.ISSUER, "https://sso.example.invalid/realms/syn");
        assertThatIllegalStateException().isThrownBy(() -> TorgSecurityStartupCheck.check(complete, keys))
                .withMessageContaining(TorgSecurityStartupCheck.RESOURCE_JWKS).withMessageNotContaining("syn-secret");

        complete.setProperty(TorgSecurityStartupCheck.RESOURCE_JWKS, "https://sso.example.invalid/certs");
        assertThat(TorgSecurityStartupCheck.check(complete, keys).sso()).isTrue();
        MockEnvironment withIssuer = sso()
                .withProperty(TorgSecurityStartupCheck.CLIENT_ID, "syn-codex")
                .withProperty(TorgSecurityStartupCheck.CLIENT_SECRET, "syn-secret")
                .withProperty(TorgSecurityStartupCheck.ISSUER, "https://sso.example.invalid/realms/syn")
                .withProperty(TorgSecurityStartupCheck.RESOURCE_ISSUER, "https://sso.example.invalid/realms/syn");
        assertThat(TorgSecurityStartupCheck.check(withIssuer, keys).sso()).isTrue();
    }

    @Test
    void theSsoClientIsConfiguredWithIdSecretAndIssuer() {
        MockEnvironment environment = new MockEnvironment();
        assertThat(TorgSecurityStartupCheck.ssoClientConfigured(environment)).isFalse();
        environment.setProperty(TorgSecurityStartupCheck.CLIENT_ID, "syn-codex");
        assertThat(TorgSecurityStartupCheck.ssoClientConfigured(environment)).isFalse();
        environment.setProperty(TorgSecurityStartupCheck.CLIENT_SECRET, "syn-secret");
        assertThat(TorgSecurityStartupCheck.ssoClientConfigured(environment)).isFalse();
        environment.setProperty(TorgSecurityStartupCheck.ISSUER, " ");
        assertThat(TorgSecurityStartupCheck.ssoClientConfigured(environment)).isFalse();
        environment.setProperty(TorgSecurityStartupCheck.ISSUER, "https://sso.example.invalid/realms/syn");
        assertThat(TorgSecurityStartupCheck.ssoClientConfigured(environment)).isTrue();
    }
}
