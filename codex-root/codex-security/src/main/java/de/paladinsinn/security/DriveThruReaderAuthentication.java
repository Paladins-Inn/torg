/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

import java.util.Optional;

/**
 * A browser sign-in that carries the DriveThruRPG library of a reader (ADR-019, ADR-023, ADR-064): the sign-in with the
 * DriveThruRPG key ({@link ApiKeyAuthenticationToken}) and an OpenID Connect sign-in whose user profile holds a
 * DriveThruRPG key. The library sync, the reload, the cancel, and the merge of a run work on this type, so both sign-ins
 * share them.
 *
 * <p>An implementation grants one {@code ROLE_<codex-id>} per owned publication of its {@link #readerDetails()}, so the
 * censoring keeps deciding only on these authorities (constitution V). It lives in the HTTP session and is therefore
 * serializable; its reader details hold only the key-free {@code DrivethruToken#sessionCopy()}.</p>
 */
public interface DriveThruReaderAuthentication extends Authentication {

    /**
     * @return the DriveThruRPG reader of this sign-in, or {@code null} if it has none (an unauthenticated key token).
     */
    DriveThruUserDetails readerDetails();

    /**
     * Creates the same sign-in with other reader details, for example with the publications of a newer batch of the
     * library sync. The sign-in is otherwise unchanged.
     *
     * @param details the new reader details
     * @return the new, authenticated sign-in
     */
    DriveThruReaderAuthentication withReaderDetails(DriveThruUserDetails details);

    /**
     * Reads the reader sign-in of the security context stored in a session.
     *
     * @param session the HTTP session
     * @return the sign-in, if it is a reader sign-in with reader details and a token
     */
    static Optional<DriveThruReaderAuthentication> stored(final HttpSession session) {
        if (session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)
                instanceof SecurityContext context
                && context.getAuthentication() instanceof DriveThruReaderAuthentication reader
                && reader.readerDetails() != null
                && reader.readerDetails().token() != null) {
            return Optional.of(reader);
        }
        return Optional.empty();
    }
}
