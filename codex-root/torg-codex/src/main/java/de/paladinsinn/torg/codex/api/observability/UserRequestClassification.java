/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Set;

/**
 * Classifies incoming HTTP requests into excluded infrastructure/asset traffic, TRACE-only
 * background notification controls, or DEBUG/INFO user requests using strictly bounded route
 * labels free of caller slugs, UUIDs, or query strings (US4, T054, FR-015, FR-016, ADR-022).
 */
public final class UserRequestClassification {

    public enum RequestTier {
        EXCLUDED,
        BACKGROUND_CONTROL,
        USER_REQUEST
    }

    public record Classification(RequestTier tier, String startRoute, String fallbackCompletionRoute) {
    }

    private static final Set<String> LIBRARY_ROUTES = Set.of("/library/reload", "/library/sync/cancel");

    /** The bounded completion routes of the MCP server (ADR-070). */
    private static final Set<String> MCP_ROUTES = Set.of("/mcp", "/mcp/sso",
            "/.well-known/oauth-protected-resource/mcp", "/.well-known/oauth-protected-resource/mcp/sso");

    private static final Set<String> BACKGROUND_CONTROL_PATHS = Set.of(
            "/notifications/stream",
            "/notifications/ack",
            "/admin/notifications/stream",
            "/admin/notifications/ack");

    private UserRequestClassification() {
    }

    /**
     * Classifies the normalized context-relative request path without reading query strings,
     * headers, or parameters.
     *
     * @param request current HTTP request
     * @return bounded classification
     */
    public static Classification classify(final HttpServletRequest request) {
        String path = normalizePath(request);
        if (isExcluded(path)) {
            return new Classification(RequestTier.EXCLUDED, "excluded", "excluded");
        }
        if (BACKGROUND_CONTROL_PATHS.contains(path)) {
            return new Classification(RequestTier.BACKGROUND_CONTROL, "notification", path);
        }
        if ("/login".equals(path) || "/logout".equals(path)) {
            return new Classification(RequestTier.USER_REQUEST, "auth", path);
        }
        if ("/library/sync/resume".equals(path)) {
            // Sent by the browser itself when the sync indicator reports an interrupted sync (ADR-023).
            return new Classification(RequestTier.BACKGROUND_CONTROL, "library", path);
        }
        if ("/library/reload".equals(path) || path.startsWith("/library/")) {
            return new Classification(
                    RequestTier.USER_REQUEST,
                    "library",
                    LIBRARY_ROUTES.contains(path) ? path : "unmatched");
        }
        if ("/api".equals(path) || path.startsWith("/api/")) {
            return new Classification(RequestTier.USER_REQUEST, "api", "unmatched");
        }
        if (isMcp(path)) {
            // The MCP server for AI assistants (ADR-070): both URLs and the protected resource metadata.
            return new Classification(RequestTier.USER_REQUEST, "mcp", MCP_ROUTES.contains(path) ? path : "unmatched");
        }
        if ("/discord".equals(path) || path.startsWith("/discord/")) {
            return new Classification(RequestTier.USER_REQUEST, "discord", "unmatched");
        }
        if ("/admin".equals(path) || path.startsWith("/admin/")) {
            return new Classification(RequestTier.USER_REQUEST, "admin-page", "unmatched");
        }
        if ("/gated".equals(path) || path.startsWith("/gated/")) {
            return new Classification(RequestTier.USER_REQUEST, "gated", "unmatched");
        }
        if (isApiDocs(path)) {
            return new Classification(RequestTier.USER_REQUEST, "api-docs", "unmatched");
        }
        if (isReaderPage(path)) {
            return new Classification(RequestTier.USER_REQUEST, "reader-page", "unmatched");
        }
        return new Classification(RequestTier.USER_REQUEST, "unmatched", "unmatched");
    }

    private static boolean isMcp(final String path) {
        return "/mcp".equals(path) || path.startsWith("/mcp/")
                || path.startsWith("/.well-known/oauth-protected-resource/mcp");
    }

    private static boolean isApiDocs(final String path) {
        return "/swagger-ui.html".equals(path)
                || path.startsWith("/swagger-ui/")
                || "/v3/api-docs".equals(path)
                || path.startsWith("/v3/api-docs/");
    }

    /**
     * Reader pages are the home page, the deck downloads, the file-based articles (ADR-045) and the catalog
     * categories registered from {@link CatalogArea} (exact slug or alias as first segment, as routed by the web
     * adapter).
     */
    private static boolean isReaderPage(final String path) {
        if ("/".equals(path) || path.startsWith("/decks/") || path.startsWith("/articles/")) {
            return true;
        }
        String segment = path.substring(1);
        int end = segment.indexOf('/');
        String first = end < 0 ? segment : segment.substring(0, end);
        return CatalogArea.fromPathSegment(first)
                .filter(area -> area.slug().equals(first) || area.aliases().contains(first))
                .isPresent();
    }

    /**
     * Resolves the bounded route pattern recorded on request completion.
     *
     * @param request        completed HTTP request
     * @param classification initial request classification
     * @return matched Spring MVC route pattern or bounded fallback
     */
    public static String resolveCompletionRoute(
            final HttpServletRequest request,
            final Classification classification) {
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (pattern != null) {
            String patternText = String.valueOf(pattern);
            if (!patternText.isBlank()) {
                return patternText;
            }
        }
        return classification.fallbackCompletionRoute();
    }

    private static boolean isExcluded(final String path) {
        return "/favicon.ico".equals(path)
                || "/actuator".equals(path)
                || path.startsWith("/actuator/")
                || path.startsWith("/webjars/")
                || path.startsWith("/themes/")
                || path.startsWith("/torg/flags/")
                || path.startsWith("/torg/js/")
                || path.startsWith("/torg/css/")
                || path.startsWith("/js/")
                || path.startsWith("/css/")
                || path.startsWith("/images/")
                || path.startsWith("/static/");
    }

    private static String normalizePath(final HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (uri == null || uri.isEmpty()) {
            return "/";
        }
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            String stripped = uri.substring(contextPath.length());
            return stripped.isEmpty() ? "/" : stripped;
        }
        return uri;
    }
}
