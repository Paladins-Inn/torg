/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability;

import de.paladinsinn.torg.codex.api.observability.UserRequestClassification.RequestTier;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The requests of the MCP server are user requests of the route category {@code mcp} with a bounded completion route
 * (ADR-070, observability concept).
 */
class UserRequestClassificationMcpTest {

    @ParameterizedTest
    @CsvSource({
            "/mcp,                                              /mcp",
            "/mcp/sso,                                          /mcp/sso",
            "/mcp/other,                                        unmatched",
            "/.well-known/oauth-protected-resource/mcp,         /.well-known/oauth-protected-resource/mcp",
            "/.well-known/oauth-protected-resource/mcp/sso,     /.well-known/oauth-protected-resource/mcp/sso",
            "/.well-known/oauth-protected-resource/mcp/x,       unmatched"
    })
    void mcpRequestsAreUserRequestsWithABoundedRoute(final String path, final String completionRoute) {
        UserRequestClassification.Classification classification =
                UserRequestClassification.classify(new MockHttpServletRequest("POST", path));

        assertThat(classification.tier()).isEqualTo(RequestTier.USER_REQUEST);
        assertThat(classification.startRoute()).isEqualTo("mcp");
        assertThat(classification.fallbackCompletionRoute()).isEqualTo(completionRoute);
    }

    @ParameterizedTest
    @CsvSource({"/mcpx, unmatched", "/.well-known/security.txt, unmatched"})
    void similarPathsAreNoMcpRequests(final String path, final String category) {
        assertThat(UserRequestClassification.classify(new MockHttpServletRequest("GET", path)).startRoute())
                .isEqualTo(category);
    }
}
