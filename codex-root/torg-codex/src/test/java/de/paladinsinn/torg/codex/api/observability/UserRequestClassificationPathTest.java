/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability;

import de.paladinsinn.torg.codex.api.observability.UserRequestClassification.Classification;
import de.paladinsinn.torg.codex.api.observability.UserRequestClassification.RequestTier;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.servlet.HandlerMapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Path normalization and exact-prefix routes of {@link UserRequestClassification}: bare prefixes, missing request
 * URIs, servlet context paths, and blank Spring MVC route patterns (ADR-022).
 */
class UserRequestClassificationPathTest {

    @ParameterizedTest
    @CsvSource({
            "/api,       USER_REQUEST, api",
            "/admin,     USER_REQUEST, admin-page",
            "/discord,   USER_REQUEST, discord",
            "/actuator,  EXCLUDED,     excluded"
    })
    void classifiesBarePrefixesLikeTheirSubPaths(final String path, final RequestTier tier, final String category) {
        Classification classification = UserRequestClassification.classify(new MockHttpServletRequest("GET", path));

        assertThat(classification.tier()).isEqualTo(tier);
        assertThat(classification.startRoute()).isEqualTo(category);
    }

    @Test
    void missingOrEmptyRequestUriIsTheHomePage() {
        HttpServletRequest withoutUri = mock(HttpServletRequest.class);
        when(withoutUri.getRequestURI()).thenReturn(null);
        HttpServletRequest emptyUri = mock(HttpServletRequest.class);
        when(emptyUri.getRequestURI()).thenReturn("");

        assertThat(UserRequestClassification.classify(withoutUri).startRoute()).isEqualTo("reader-page");
        assertThat(UserRequestClassification.classify(emptyUri).startRoute()).isEqualTo("reader-page");
    }

    @Test
    void stripsTheServletContextPathBeforeClassifying() {
        assertThat(classify("/codex", "/codex/api/spells").startRoute()).isEqualTo("api");
        assertThat(classify("/codex", "/codex").startRoute())
                .as("the context root is the home page")
                .isEqualTo("reader-page");
        assertThat(classify("/codex", "/api/spells").startRoute())
                .as("a URI outside the context path stays unchanged")
                .isEqualTo("api");
        assertThat(classify(null, "/admin/catalog").startRoute()).isEqualTo("admin-page");
    }

    @Test
    void blankRoutePatternFallsBackToTheBoundedClassificationRoute() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/library/reload");
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "  ");
        Classification classification = UserRequestClassification.classify(request);

        assertThat(UserRequestClassification.resolveCompletionRoute(request, classification))
                .isEqualTo("/library/reload");
    }

    private static Classification classify(final String contextPath, final String uri) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn(uri);
        when(request.getContextPath()).thenReturn(contextPath);
        return UserRequestClassification.classify(request);
    }
}
