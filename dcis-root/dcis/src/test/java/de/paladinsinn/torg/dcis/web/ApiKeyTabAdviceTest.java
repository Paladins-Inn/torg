/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.api.security.ApiKeyAuthenticationFilter;
import de.paladinsinn.torg.dcis.security.OperativeCallerFactory;
import de.paladinsinn.torg.dcis.security.UserProfileAuthority;
import de.paladinsinn.torg.dcis.web.model.ApiKeyCreatedView;
import de.paladinsinn.torg.dcis.web.model.ApiKeyFormView;
import de.paladinsinn.torg.dcis.web.model.ApiKeysView;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.TestingAuthenticationToken;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The API keys tab of the profile page (ADR-061): the owner, judges, and admins get the URL of the fragment, and the views of the
 * keys never show a secret in their text.
 */
class ApiKeyTabAdviceTest {
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-000000000631");

    private final ApiKeyTabAdvice advice = new ApiKeyTabAdvice(new OperativeCallerFactory());

    @Test
    void theOwnerJudgesAndAdminsGetTheTab() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setContextPath("/dcis");
        TestingAuthenticationToken owner = new TestingAuthenticationToken("syn-owner", null,
                List.of(new UserProfileAuthority(PROFILE)));
        TestingAuthenticationToken other = new TestingAuthenticationToken("syn-other", null,
                List.of(new UserProfileAuthority(UUID.randomUUID())));

        assertThat(advice.apiKeysUrl(PROFILE, owner, request))
                .isEqualTo("/dcis/user-profile/" + PROFILE + "/api-keys");
        assertThat(advice.apiKeysUrl(PROFILE, other, request)).isNull();
        TestingAuthenticationToken judge = new TestingAuthenticationToken("syn-judge", null,
                List.of(new UserProfileAuthority(UUID.randomUUID()),
                        new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_JUDGE")));
        assertThat(advice.apiKeysUrl(PROFILE, judge, request)).endsWith("/api-keys");
        assertThat(advice.apiKeysUrl(PROFILE, null, request)).isNull();
        assertThat(advice.apiKeysUrl(null, owner, request)).isNull();
    }

    @Test
    void theTabIsActiveOnRequest() {
        assertThat(advice.apiKeysActive("api-keys")).isTrue();
        assertThat(advice.apiKeysActive("details")).isFalse();
        assertThat(advice.apiKeysActive(null)).isFalse();
    }

    @Test
    void theViewsNormalizeTheirListsAndHideTheSecret() {
        assertThat(new ApiKeysView(null, null, "/new", null).rows()).isEmpty();
        ApiKeyFormView form = new ApiKeyFormView(null, "/a", "/c", null, true, "", null, "", "", "2026-12-24",
                "2028-12-23", "hint", false, "-1", 100_000, null, false, false, false, false);
        assertThat(form.errors()).isEmpty();
        assertThat(form.roles()).isEmpty();
        assertThat(form.isNew()).isTrue();
        assertThat(new ApiKeyFormView(null, "/a", "/c", "dcis_0000abcd", false, "", java.util.List.of(), "", "",
                "", "", "", true, "", 1, java.util.List.of(), false, false, false, false).isNew()).isFalse();
        ApiKeyCreatedView created = new ApiKeyCreatedView(null, "dcis_0000abcd_secret", "dcis_0000abcd", "SYN",
                "Handler", "", "X-API-Key", "/back");
        assertThat(created.toString()).contains("dcis_0000abcd").doesNotContain("secret=dcis");
    }

    @Test
    void theWebUiNamesTheHeaderOfTheRestApi() throws Exception {
        var header = ApiKeyPagesController.class.getDeclaredMethod("apiKeyHeader");
        header.setAccessible(true);

        assertThat(header.invoke(null)).isEqualTo(ApiKeyAuthenticationFilter.HEADER);
    }
}
