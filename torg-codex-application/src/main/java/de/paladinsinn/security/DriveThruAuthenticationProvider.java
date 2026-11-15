/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.drivethru.DriveThruRPGService;
import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.drivethru.token.NoValidTokenException;
import de.paladinsinn.torg.codex.application.port.in.CatalogPublicationReference;
import de.paladinsinn.torg.codex.application.port.in.CatalogReferenceQuery;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Authenticates an {@link ApiKeyAuthenticationToken} by calling the DriveThruRPG
 * {@code /auth_key} endpoint. On success, the returned access token
 * are wrapped in a {@link DriveThruUserDetails} and stored in the security context.
 *
 * <p>Additionally, all DriveThruRPG product IDs owned by the customer are resolved
 * to their {@code codexId} strings via {@link CatalogReferenceQuery} and stored in
 * {@link DriveThruUserDetails#ownedCodexIds()}.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DriveThruAuthenticationProvider implements AuthenticationProvider {
    private final DriveThruRPGService driveThruRPGService;
    private final CatalogReferenceQuery catalogReferenceQuery;
    @Override
    public Authentication authenticate(final Authentication authentication) throws AuthenticationException {
        final String apiKey = (String) authentication.getPrincipal();
        log.debug("Authenticating DriveThruRPG API key.");
        String stage = "token-exchange";
        try {
            final DrivethruToken token = driveThruRPGService.getToken(apiKey);
            stage = "library-load";
            log.debug("DriveThruRPG token exchange succeeded; resolving publication ownership.");
            final List<String> ownedCodexIds = resolveOwnedCodexIds(token);
            final DriveThruUserDetails userDetails = new DriveThruUserDetails(token, ownedCodexIds);
            log.info("DriveThruRPG authentication successful. ownedCodexIds={}", ownedCodexIds.size());
            return ApiKeyAuthenticationToken.authenticated(userDetails);
        } catch (final NoValidTokenException e) {
            log.atDebug()
                    .addKeyValue("stage", stage)
                    .addKeyValue("exceptionClass", e.getClass().getName())
                    .log("DriveThruRPG authentication rejected.");
            log.atInfo()
                    .addKeyValue("event.action", "drivethru-auth-rejected")
                    .addKeyValue("reason", "invalid-api-key")
                    .log("DriveThruRPG authentication failed: invalid API key.");
            throw new BadCredentialsException("Invalid DriveThruRPG API key.", e);
        }
    }
    @Override
    public boolean supports(final @NonNull Class<?> authClass) {
        return ApiKeyAuthenticationToken.class.isAssignableFrom(authClass);
    }

    /**
     * Fetches all product IDs owned by the authenticated user and maps each one
     * to the corresponding {@code codexId} stored in {@code torg_publication}.
     * Product IDs that are not found in the publication table are silently skipped.
     *
     * @param token the validated DriveThruRPG token
     * @return unordered list of owned codex ids; never {@code null}
     */
    private List<String> resolveOwnedCodexIds(final DrivethruToken token) throws NoValidTokenException {
        List<Integer> productIds = driveThruRPGService.getIdsOfOwnedProducts(token);
        final List<String> codexIds = productIds.stream()
                .flatMap(pid -> catalogReferenceQuery.findPublicationsByProductId(pid).stream())
                .map(CatalogPublicationReference::codexId)
                .distinct()
                .toList();
        log.debug("Resolved {} owned codex ids from {} product ids.", codexIds.size(), productIds.size());
        return codexIds;
    }
}
