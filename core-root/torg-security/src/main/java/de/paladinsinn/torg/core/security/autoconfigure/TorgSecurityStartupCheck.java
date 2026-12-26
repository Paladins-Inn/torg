/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;

import java.util.ArrayList;
import java.util.List;

/**
 * The check of the configuration at the start of an application with the shared security function (ADR-064, fail
 * closed). The start fails with a message that names the missing properties, never their values:
 * <ul>
 *     <li>always, if no current key of the field encryption is configured, or its key is missing;</li>
 *     <li>with the profile {@value #SSO_PROFILE}, if the client registration {@code sso} (client id and secret), its
 *     provider (issuer), or the resource server (issuer or JWK set) is incomplete.</li>
 * </ul>
 */
@Slf4j
public final class TorgSecurityStartupCheck {
    /** The profile of the single sign-on, set by the microservice chart (ADR-027). */
    public static final String SSO_PROFILE = "sso";
    /** The client registration and the provider of the single sign-on. */
    public static final String REGISTRATION = "sso";
    static final String CLIENT_ID = "spring.security.oauth2.client.registration." + REGISTRATION + ".client-id";
    static final String CLIENT_SECRET = "spring.security.oauth2.client.registration." + REGISTRATION
            + ".client-secret";
    static final String ISSUER = "spring.security.oauth2.client.provider." + REGISTRATION + ".issuer-uri";
    static final String RESOURCE_ISSUER = "spring.security.oauth2.resourceserver.jwt.issuer-uri";
    static final String RESOURCE_JWKS = "spring.security.oauth2.resourceserver.jwt.jwk-set-uri";
    static final String CURRENT_KEY = TorgEncryptionProperties.PREFIX + ".current-key";

    private final boolean sso;

    private TorgSecurityStartupCheck(final boolean sso) {
        this.sso = sso;
    }

    /**
     * @param environment the environment of the application.
     * @param encryption  the keys of the field encryption.
     * @return the passed check.
     * @throws IllegalStateException if the configuration is incomplete.
     */
    public static TorgSecurityStartupCheck check(final Environment environment,
                                                 final TorgEncryptionProperties encryption) {
        List<String> missing = new ArrayList<>();
        String current = encryption.getCurrentKey();
        if (blank(current)) {
            missing.add(CURRENT_KEY);
        } else if (blank(encryption.getKeys().get(current))) {
            missing.add(TorgEncryptionProperties.PREFIX + ".keys.[<current-key>]");
        }
        boolean sso = environment.matchesProfiles(SSO_PROFILE);
        if (sso) {
            for (String property : List.of(CLIENT_ID, CLIENT_SECRET, ISSUER)) {
                if (blank(environment.getProperty(property))) {
                    missing.add(property);
                }
            }
            if (blank(environment.getProperty(RESOURCE_ISSUER)) && blank(environment.getProperty(RESOURCE_JWKS))) {
                missing.add(RESOURCE_ISSUER + " or " + RESOURCE_JWKS);
            }
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException("torg.security.enabled needs a complete configuration"
                    + (sso ? " of the profile sso" : "") + "; missing: " + String.join(", ", missing));
        }
        log.info("Configuration of the shared security function checked. sso={}", sso);
        return new TorgSecurityStartupCheck(sso);
    }

    /**
     * @param environment the environment of the application.
     * @return {@code true} if the SSO client is configured: client id, secret, and issuer.
     */
    public static boolean ssoClientConfigured(final Environment environment) {
        return !blank(environment.getProperty(CLIENT_ID)) && !blank(environment.getProperty(CLIENT_SECRET))
                && !blank(environment.getProperty(ISSUER));
    }

    /**
     * @return {@code true} if the profile {@value #SSO_PROFILE} was active at the check.
     */
    public boolean sso() {
        return sso;
    }

    private static boolean blank(final String value) {
        return value == null || value.isBlank();
    }
}
