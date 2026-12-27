/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import de.paladinsinn.security.ApiKeySessionAuthentication;
import de.paladinsinn.security.GenerationAwareSecurityContextRepository;
import de.paladinsinn.torg.codex.api.security.CodexOidcAuthoritiesMapper;
import de.paladinsinn.torg.codex.api.security.CodexReaderOidcAuthentication;
import de.paladinsinn.torg.codex.web.notification.WebNotificationSupport;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Stores an OpenID Connect (OIDC) sign-in in the one session of the Torg Codex (ADR-064). The OIDC sign-in replaces a
 * DriveThruRPG sign-in of the session. If the active user profile holds a DriveThruRPG API key, the key takes the way of
 * the sign-in with the key ({@link ApiKeySessionAuthentication#authenticateStoredKey}, ADR-023): the sign-in completes
 * at once with the cached or the initial ownership, the library streams in the background with progress toasts on the
 * notification channel of the session, and the session keeps the fingerprint of the key and a
 * {@link CodexReaderOidcAuthentication}. A rejected key or an unreachable DriveThruRPG never fails the sign-in.
 *
 * <p>The notification channel is created and registered before the redirect of the sign-in, so the page after the
 * redirect shows the pending toasts and subscribes to the following ones.</p>
 */
final class CodexOidcSignIn {
    private final GenerationAwareSecurityContextRepository contextRepository;
    private final CodexOidcAuthoritiesMapper mapper;
    private final ApiKeySessionAuthentication sessionAuthentication;
    private final WebNotificationSupport notifications;

    /**
     * @param contextRepository     the security context repository of the session
     * @param mapper                the authorities mapper of the OIDC sign-in, which reads the stored key
     * @param sessionAuthentication the session handling of the DriveThruRPG sign-in
     * @param notifications         the notification channels of the sessions; {@code null} without notifications
     */
    CodexOidcSignIn(final GenerationAwareSecurityContextRepository contextRepository,
                    final CodexOidcAuthoritiesMapper mapper, final ApiKeySessionAuthentication sessionAuthentication,
                    final WebNotificationSupport notifications) {
        this.contextRepository = Objects.requireNonNull(contextRepository, "contextRepository");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.sessionAuthentication = Objects.requireNonNull(sessionAuthentication, "sessionAuthentication");
        this.notifications = notifications;
    }

    /**
     * Stores the sign-in in the session.
     *
     * @param signIn   the authentication of the OIDC sign-in
     * @param request  the callback request
     * @param response the callback response
     * @return the authentication stored in the session
     */
    Authentication store(final Authentication signIn, final HttpServletRequest request,
                         final HttpServletResponse response) {
        Optional<String> key = signIn instanceof OAuth2AuthenticationToken ? mapper.storedKey(signIn) : Optional.empty();
        if (key.isEmpty()) {
            contextRepository.saveSignIn(signIn, request, response);
            return signIn;
        }
        OAuth2AuthenticationToken oidc = (OAuth2AuthenticationToken) signIn;
        String channelId = notifications == null ? null : notifications.getOrCreateChannelId(request, true);
        Optional<UUID> profileId = signIn.getAuthorities().stream().filter(UserProfileAuthority.class::isInstance)
                .map(UserProfileAuthority.class::cast).map(UserProfileAuthority::profileId).findFirst();
        if (profileId.isEmpty()) {
            return sessionAuthentication.authenticateStoredKey(key.get(), channelId, signIn,
                    details -> CodexReaderOidcAuthentication.of(oidc, details), request, response);
        }
        // The run of the profile tells the user about a failure by the preferred notification channel (ADR-055).
        return sessionAuthentication.authenticateStoredKey(key.get(), channelId, signIn,
                details -> CodexReaderOidcAuthentication.of(oidc, details), request, response, profileId.get());
    }
}
