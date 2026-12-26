/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authorization.AuthenticatedAuthorizationManager;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * The rule of every request of the DCIS that no other rule covers (ADR-056, ADR-064): it needs a sign-in, and a locked
 * or closed user profile changes nothing. Reads stay open to a signed-in inactive profile, and so do the writes that a
 * closed owner needs: the restore of the own profile on the shared page and in the profile API of torg-security, and
 * the sign-out. The use cases still decide every write; this rule also covers the writes that need no profile, for
 * example the upload of an image, and the writes of the DCIS that decide the owner by the identity of the caller, for
 * example the blacklist of a profile.
 */
@Slf4j
public final class InactiveProfileWrites implements AuthorizationManager<RequestAuthorizationContext> {
    /** The methods that change nothing. */
    static final Set<String> READS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    /** The writes that a closed owner needs: the restore of the own profile (page and API), and the sign-out. */
    static final Pattern OWNER_WRITES = Pattern.compile(
            "/(api/)?user-profile/[0-9a-fA-F-]{36}/restore|/logout");

    private final AuthorizationManager<RequestAuthorizationContext> authenticated =
            AuthenticatedAuthorizationManager.authenticated();

    @Override
    public AuthorizationResult authorize(final Supplier<? extends Authentication> authentication,
                                         final RequestAuthorizationContext context) {
        AuthorizationResult signedIn = authenticated.authorize(authentication, context);
        if (!signedIn.isGranted()) {
            return new AuthorizationDecision(false);
        }
        HttpServletRequest request = context.getRequest();
        if (READS.contains(request.getMethod()) || ownerPath(request)) {
            return signedIn;
        }
        boolean inactive = authentication.get().getAuthorities().stream()
                .filter(UserProfileAuthority.class::isInstance).map(UserProfileAuthority.class::cast)
                .anyMatch(profile -> !profile.active());
        if (inactive) {
            log.info("Write of an inactive user profile refused. method={}", request.getMethod());
            return new AuthorizationDecision(false);
        }
        return signedIn;
    }

    private static boolean ownerPath(final HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return OWNER_WRITES.matcher(path).matches();
    }
}
