/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.web.model.Notice;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;

import java.util.Set;

/**
 * The end of a failed OIDC login of the UI, for example a login cancelled at the identity provider or an expired
 * callback: the browser goes to the home page with the notification {@link Notice#LOGIN_FAILED}, which offers the login
 * again (ADR-043). The page never shows a text of the exception.
 *
 * <p>The log names the OAuth 2.0 error code only if it is one of a fixed list, because the identity provider and the
 * callback request choose it; it never contains the description of the error, a token, or a user name. A failure of
 * the identity provider is logged at {@code WARN}, every other failure, such as a cancelled login, is a domain outcome
 * at {@code INFO} (logging policy).
 */
@Slf4j
public class LoginFailureHandler implements AuthenticationFailureHandler {
    /** The reason of a failure that is no OAuth 2.0 error or has an error code outside the fixed list. */
    static final String OTHER = "other";

    /** The error codes of failures of the identity provider: its token or user info endpoint did not answer well. */
    private static final Set<String> TECHNICAL = Set.of("invalid_token_response", "invalid_user_info_response",
            OAuth2ErrorCodes.SERVER_ERROR, OAuth2ErrorCodes.TEMPORARILY_UNAVAILABLE);

    /** The error codes that the log names: OAuth 2.0, OpenID Connect, and the OAuth 2.0 client of Spring Security. */
    private static final Set<String> KNOWN = Set.of(OAuth2ErrorCodes.ACCESS_DENIED, OAuth2ErrorCodes.INVALID_REQUEST,
            OAuth2ErrorCodes.UNAUTHORIZED_CLIENT, OAuth2ErrorCodes.UNSUPPORTED_RESPONSE_TYPE,
            OAuth2ErrorCodes.INVALID_SCOPE, OAuth2ErrorCodes.INVALID_TOKEN, OAuth2ErrorCodes.INVALID_CLIENT,
            OAuth2ErrorCodes.INVALID_GRANT, OAuth2ErrorCodes.INVALID_REDIRECT_URI, OAuth2ErrorCodes.SERVER_ERROR,
            OAuth2ErrorCodes.TEMPORARILY_UNAVAILABLE, "login_required", "interaction_required", "consent_required",
            "authorization_request_not_found", "client_registration_not_found", "invalid_state_parameter",
            "invalid_token_response", "invalid_user_info_response", "invalid_id_token", "invalid_nonce",
            "missing_user_info_uri", "missing_user_name_attribute", "missing_signature_verifier");

    @Override
    public void onAuthenticationFailure(final HttpServletRequest request, final HttpServletResponse response,
                                        final AuthenticationException exception) {
        String reason = reason(exception);
        if (TECHNICAL.contains(reason)) {
            log.warn("OIDC login failed at the identity provider. reason={}", reason);
        } else {
            log.info("OIDC login failed. reason={}", reason);
        }
        NoticeRedirects.send(request, response, Notice.LOGIN_FAILED, HttpStatus.UNAUTHORIZED);
    }

    /**
     * @param exception the failure of the login.
     * @return the OAuth 2.0 error code if it is one of the fixed list, {@link #OTHER} otherwise.
     */
    static String reason(final AuthenticationException exception) {
        if (exception instanceof OAuth2AuthenticationException oauth2
                && KNOWN.contains(oauth2.getError().getErrorCode())) {
            return oauth2.getError().getErrorCode();
        }
        return OTHER;
    }
}
