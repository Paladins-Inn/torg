/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.torg.codex.api.security.CodexMcpLibraries.Resolution;
import de.paladinsinn.torg.codex.api.security.CodexMcpLibraries.State;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationToken;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Objects;
import java.util.Optional;

/**
 * The reader ownership of the MCP callers with a user profile (ADR-019, ADR-064, ADR-070). The filter runs in the MCP
 * chain after the authentication. For a profile API key or a bearer token of an active user profile that stores a
 * DriveThruRPG key, it resolves the library ({@link CodexMcpLibraries}) and adds one {@code ROLE_<codex-id>} per owned
 * publication to the authentication of the request. The censoring keeps reading only these authorities through
 * {@link ProductOwnershipResolver} (constitution V); this class derives no ownership of its own.
 *
 * <p>A locked or closed profile, a profile without a key, and a profile that cannot be read get no ownership. The
 * DriveThruRPG key in {@code Authorization: ApiKey} already carries its library. The state of the library is a request
 * attribute that the tools show ({@link #current()}).</p>
 */
@Slf4j
public class CodexMcpReaderOwnership extends OncePerRequestFilter {
    /** The request attribute with the {@link State} of the library of the caller. */
    public static final String ATTRIBUTE = CodexMcpReaderOwnership.class.getName() + ".state";

    private final UserProfileQuery profiles;
    private final SecurityCallerFactory callers;
    private final CodexMcpLibraries libraries;

    /**
     * @param profiles  the query of the user profiles.
     * @param callers   the callers of the use cases of the profiles.
     * @param libraries the libraries of the stored keys.
     */
    public CodexMcpReaderOwnership(final UserProfileQuery profiles, final SecurityCallerFactory callers,
                                   final CodexMcpLibraries libraries) {
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.callers = Objects.requireNonNull(callers, "callers");
        this.libraries = Objects.requireNonNull(libraries, "libraries");
    }

    /**
     * @return the state of the library of the caller of the current request; {@link State#OWNED} for the DriveThruRPG
     *         key, {@link State#FREE} for every other caller without a resolved library.
     */
    public static State current() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes != null
                && attributes.getAttribute(ATTRIBUTE, RequestAttributes.SCOPE_REQUEST) instanceof State state) {
            return state;
        }
        return CodexSignIns.readerLibrary(SecurityContextHolder.getContext().getAuthentication())
                ? State.OWNED : State.FREE;
    }

    @Override
    protected void doFilterInternal(@NonNull final HttpServletRequest request,
                                    @NonNull final HttpServletResponse response,
                                    @NonNull final FilterChain chain) throws ServletException, IOException {
        request.setAttribute(ATTRIBUTE, expand(SecurityContextHolder.getContext().getAuthentication()));
        chain.doFilter(request, response);
    }

    /**
     * Adds the ownership of the stored key to the authentication of the request.
     *
     * @param authentication the authentication of the request; may be {@code null}.
     * @return the state of the library of the caller.
     */
    State expand(final Authentication authentication) {
        if (CodexSignIns.readerLibrary(authentication)) {
            return State.OWNED;
        }
        boolean profileCredential = authentication instanceof JwtAuthenticationToken
                || authentication instanceof ApiKeyAuthenticationToken;
        if (!profileCredential || UserProfileAuthority.activeProfileId(authentication.getAuthorities()).isEmpty()) {
            return State.FREE;
        }
        Optional<String> key = storedKey(authentication);
        if (key.isEmpty()) {
            return State.FREE;
        }
        Resolution library = libraries.resolve(key.get());
        if (library.state() == State.OWNED) {
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(withOwnership(authentication, library));
            SecurityContextHolder.setContext(context);
        }
        return library.state();
    }

    private static Authentication withOwnership(final Authentication authentication, final Resolution library) {
        if (authentication instanceof JwtAuthenticationToken bearer) {
            JwtAuthenticationToken owner = new JwtAuthenticationToken(bearer.getToken(),
                    CodexMcpReaderAuthentication.ownership(bearer.getAuthorities(), library.codexIds()),
                    bearer.getName());
            owner.setDetails(bearer.getDetails());
            return owner;
        }
        return CodexMcpReaderAuthentication.of((ApiKeyAuthenticationToken) authentication, library.codexIds());
    }

    private Optional<String> storedKey(final Authentication authentication) {
        try {
            return profiles.findOwn(callers.from(authentication)).filter(UserProfile::isActive)
                    .filter(UserProfile::hasDriveThruRpgApiKey).map(UserProfile::getDriveThruRpgApiKey)
                    .filter(stored -> !stored.isBlank());
        } catch (RuntimeException failure) {
            // Never the key, never the message of the failure: it may contain the credential.
            log.atWarn().addKeyValue("event.action", "mcp-reader-ownership")
                    .addKeyValue("exceptionClass", failure.getClass().getName())
                    .log("DriveThruRPG key of the user profile not readable; the MCP caller owns nothing.");
            return Optional.empty();
        }
    }
}
