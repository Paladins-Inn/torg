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
 * Bounded route categories of the request boundary logs (observability concept): reader pages are only the home
 * page, the deck downloads, the file-based articles and the registered catalog categories; everything unknown is
 * {@code unmatched}.
 */
class UserRequestClassificationTest {

    @ParameterizedTest
    @CsvSource({
            "/,                              USER_REQUEST,       reader-page",
            "/spells,                        USER_REQUEST,       reader-page",
            "/spells/fireball,               USER_REQUEST,       reader-page",
            "/groups,                        USER_REQUEST,       reader-page",
            "/perk-groups/x,                 USER_REQUEST,       reader-page",
            "/decks/destiny/cards-webp.zip,  USER_REQUEST,       reader-page",
            "/articles/changelog,            USER_REQUEST,       reader-page",
            "/articles,                      USER_REQUEST,       unmatched",
            "/SPELLS,                        USER_REQUEST,       unmatched",
            "/no-such-category,              USER_REQUEST,       unmatched",
            "/library/reload,                USER_REQUEST,       library",
            "/login,                         USER_REQUEST,       auth",
            "/api/spells,                    USER_REQUEST,       api",
            "/discord/interactions,          USER_REQUEST,       discord",
            "/admin/catalog,                 USER_REQUEST,       admin-page",
            "/gated,                         USER_REQUEST,       gated",
            "/gated/core/cover.webp,         USER_REQUEST,       gated",
            "/swagger-ui.html,               USER_REQUEST,       api-docs",
            "/swagger-ui/index.html,         USER_REQUEST,       api-docs",
            "/v3/api-docs,                   USER_REQUEST,       api-docs",
            "/v3/api-docs/swagger-config,    USER_REQUEST,       api-docs",
            "/v3/other,                      USER_REQUEST,       unmatched",
            "/notifications/stream,          BACKGROUND_CONTROL, notification",
            "/actuator/health,               EXCLUDED,           excluded",
            "/webjars/bootstrap.css,         EXCLUDED,           excluded",
            "/static/icons/move_fly.svg,     EXCLUDED,           excluded"
    })
    void classifiesEveryRouteCategory(final String path, final RequestTier tier, final String category) {
        UserRequestClassification.Classification classification =
                UserRequestClassification.classify(new MockHttpServletRequest("GET", path));

        assertThat(classification.tier()).as("tier of %s", path).isEqualTo(tier);
        assertThat(classification.startRoute()).as("category of %s", path).isEqualTo(category);
    }
}
