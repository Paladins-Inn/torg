/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileCommand;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.application.port.out.ProfileExtension;
import de.paladinsinn.torg.core.security.domain.ProfileAttributeDefinition;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.Violation;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.DetailView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Tab;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static de.paladinsinn.torg.core.security.web.WebFixtures.ISSUER;
import static de.paladinsinn.torg.core.security.web.WebFixtures.OWNER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Profile extensions that decide their tabs by the viewer and by the roles of the shown profile (ADR-064): a tab of a
 * commander shows only on a profile with the role commander, and there to the viewers who manage it and to the orga,
 * on the detail page and at the endpoint of the tab.
 */
@ExtendWith(MockitoExtension.class)
class UserProfilePagesFragmentViewerTest {
    private static final String BASE = "/user-profile";
    private static final UUID ORGA_ID = UUID.fromString("0a300000-0000-4000-8000-000000000001");
    private static final UUID HANDLER_ID = UUID.fromString("0a300000-0000-4000-8000-000000000002");
    private static final ProfileAccess ACCESS = new ProfileAccess(Fixtures.dcisPolicy(true));
    private static final UserProfileWebSettings SETTINGS = new UserProfileWebSettings("/user-profile",
            "app/userProfilePage", "/login", "X-API-Key", "/link", 20, false, false);

    @Mock
    private UserProfileQuery query;
    @Mock
    private UserProfileCommand command;
    @Mock
    private DiscordLink discord;
    @Mock
    private AccountLifecycle lifecycle;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        lenient().when(query.visibleAttributes(any(), any())).thenReturn(Map.of());
        UserProfileViews views = new UserProfileViews(ACCESS, WebFixtures.lifetime(), SETTINGS, WebFixtures.time(),
                List.of(extension()), WebFixtures.CLOCK, WebFixtures.messages());
        var controller = new UserProfilePagesController(query, command, discord, lifecycle, ACCESS,
                new SecurityCallerFactory(Fixtures.dcisCatalogue()), views, SETTINGS);
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new UserProfilePagesExceptionHandler(SETTINGS)).build();
    }

    private static ProfileExtension extension() {
        return new ProfileExtension() {
            private final ProfilePageFragment operatives =
                    new ProfilePageFragment("operatives", "app/operatives", "app.tab.operatives", true);
            private final ProfilePageFragment reports = new ProfilePageFragment("reports", "app/reports", "app.tab.r");

            @Override
            public List<Violation> violationsOf(final UserProfile profile, final ProfileAttributeDefinition definition,
                                                final String value) {
                return List.of();
            }

            @Override
            public List<ProfilePageFragment> fragments() {
                return List.of(operatives, reports);
            }

            @Override
            public List<ProfilePageFragment> fragments(final FragmentViewer viewer) {
                boolean commanderTabs = viewer.profileHas(Fixtures.COMMANDER)
                        && (viewer.manages() || viewer.viewerHas(Fixtures.ORGA));
                return commanderTabs ? List.of(operatives, reports) : List.of(operatives);
            }
        };
    }

    private static Authentication user(final UUID profileId, final String subject, final String... roles) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new UserProfileAuthority(profileId));
        for (String role : roles) {
            authorities.add(new SimpleGrantedAuthority(Fixtures.dcisCatalogue().authorityOf(role)));
        }
        Jwt jwt = Jwt.withTokenValue("synthetic").header("alg", "none").claim("iss", ISSUER).claim("sub", subject)
                .build();
        return new TestingAuthenticationToken(jwt, "n/a", authorities);
    }

    private static DetailView detail(final MvcResult result) {
        assertThat(result.getModelAndView()).isNotNull();
        return ((UserProfilePage) result.getModelAndView().getModel().get(UserProfilePage.MODEL)).detail();
    }

    private List<String> tabs(final Authentication viewer) throws Exception {
        var request = get(BASE + "/" + OWNER_ID);
        if (viewer != null) {
            request = request.principal(viewer);
        }
        return detail(mvc.perform(request).andReturn()).tabs().stream().map(Tab::id).toList();
    }

    private int tabStatus(final String tab, final Authentication viewer) throws Exception {
        return mvc.perform(get(BASE + "/" + OWNER_ID + "/tabs/" + tab).principal(viewer)).andReturn().getResponse()
                .getStatus();
    }

    @Test
    void theOrgaSeesTheTabOfACommanderThatAPlainUserDoesNotSee() throws Exception {
        when(query.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner(Fixtures.COMMANDER));
        Authentication orga = user(ORGA_ID, "orga", Fixtures.ORGA);
        Authentication handler = user(HANDLER_ID, "handler", Fixtures.HANDLER);

        assertThat(tabs(orga)).contains("operatives", "reports");
        assertThat(tabs(handler)).contains("operatives").doesNotContain("reports");
        assertThat(tabs(user(OWNER_ID, "owner", Fixtures.COMMANDER))).contains("operatives", "reports");

        var tab = mvc.perform(get(BASE + "/" + OWNER_ID + "/tabs/reports").principal(orga)).andReturn();
        assertThat(tab.getModelAndView().getViewName()).isEqualTo("app/reports");
        assertThat(tabStatus("reports", handler)).isEqualTo(404);
        assertThat(tabStatus("operatives", handler)).isEqualTo(200);
    }

    @Test
    void theTabOfACommanderIsMissingOnAProfileWithoutTheRoleCommander() throws Exception {
        when(query.get(eq(OWNER_ID), any())).thenReturn(WebFixtures.owner(Fixtures.HANDLER));
        Authentication orga = user(ORGA_ID, "orga", Fixtures.ORGA);

        assertThat(tabs(orga)).contains("operatives").doesNotContain("reports");
        assertThat(tabs(user(OWNER_ID, "owner", Fixtures.HANDLER))).doesNotContain("reports");
        assertThat(tabStatus("reports", orga)).isEqualTo(404);
        assertThat(tabStatus("unknown", orga)).isEqualTo(404);
    }
}
