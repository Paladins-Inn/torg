/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.torg.core.security.security.LoginReturnTo;

import java.util.List;

/**
 * The pages of the Torg Codex that an OpenID Connect (OIDC) sign-in returns to (ADR-064): every path except the REST
 * APIs, the actuator, the OpenAPI documents, the sign-in, callback, and sign-out endpoints, the error page, the
 * notification stream, the Discord interactions, the library actions, the gated assets and deck downloads, the static
 * resources, and every path whose last segment looks like a file name.
 */
public final class CodexLoginReturnTo {
    /** The rules of the pages of the Torg Codex. */
    public static final LoginReturnTo PAGES = LoginReturnTo.excluding(List.of("/api", "/actuator", "/swagger-ui",
            "/v3/api-docs", "/oauth2", "/login", "/logout", "/admin/oauth2", "/admin/login", "/admin/images", "/error",
            "/notifications", "/discord", "/library", "/gated", "/decks", "/images", "/covers", "/favicon", "/icons",
            "/js", "/css", "/themes", "/torg", "/webjars"));

    private CodexLoginReturnTo() {
    }
}
