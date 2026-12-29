/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.TestListKey;
import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ListView;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.torg.core.security.web.WebFixtures.EN;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The profile list after a search by a complete id (ADR-064): an orga of the DCIS sees name, user name, roles, and
 * state of a profile that it may not open, without a link; the field names the UUID only for the roles of the search.
 */
class UserProfileIdSearchPagesTest {
    private static final UUID PROFILE_ID = UUID.fromString("0a300000-0000-4000-8000-000000000001");
    private static TemplateEngine engine;

    @BeforeAll
    static void createEngine() {
        engine = TemplateEngine.create(new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-user-profile-id-search-test-classes"), ContentType.Html,
                UserProfileIdSearchPagesTest.class.getClassLoader());
    }

    private static UserProfile locked() {
        return UserProfile.builder().id(PROFILE_ID).version(1L).created(WebFixtures.NOW).modified(WebFixtures.NOW)
                .issuer(WebFixtures.ISSUER).subject("sub-hidden").userName("syn-hidden").name("Syn Hidden")
                .email("hidden@example.test").discordId("123456789012345678").locked(WebFixtures.NOW)
                .roles(Set.of(Fixtures.HANDLER)).build();
    }

    private static ListView list(final String role, final String text) {
        var settings = new UserProfileWebSettings("/user-profile", "app/userProfilePage", "/login", "X-API-Key",
                "/link", 20, false, false, true);
        var views = new UserProfileViews(new ProfileAccess(Fixtures.dcisPolicy(true)), WebFixtures.lifetime(),
                settings, WebFixtures.time(), List.of(), WebFixtures.CLOCK, WebFixtures.messages());
        return views.list(new MockHttpServletRequest("GET", "/user-profile"),
                new UserProfileFilter(null, text, false, false), new Page<>(List.of(locked()), 0, 20, 1),
                new SecurityCaller(UUID.randomUUID(), WebFixtures.ISSUER, "sub-" + role, Set.of(role)), EN);
    }

    private static String render(final ListView view) {
        var output = new StringOutput();
        engine.render("torg/user-profile/list.jte", Map.of("view", view, "t", EN), output);
        return output.toString();
    }

    @Test
    void anOrgaSeesTheLeanDataWithTheStateButNoLinkAndNoContactData() {
        ListView view = list(Fixtures.ORGA, PROFILE_ID.toString());

        assertThat(view.lean()).isFalse();
        assertThat(view.mayFilterState()).isFalse();
        assertThat(view.rows()).singleElement().satisfies(row -> assertThat(row.url()).isNull());
        ListView tiles = new ListView(view.action(), view.text(), view.roles(), false, false, false, view.rows(),
                view.paging(), false, true, view.listUrl(), view.tilesUrl(), true, null);
        for (String html : List.of(render(view), render(tiles))) {
            assertThat(html).contains("Syn Hidden", "syn-hidden", "Locked", "Name, user name, or complete UUID")
                    .doesNotContain("href=\"/user-profile/" + PROFILE_ID, "hidden@example.test",
                            "123456789012345678", "sub-hidden", "includeClosed\" value");
        }
    }

    @Test
    void aJudgeOpensTheProfileFromTheList() {
        assertThat(render(list(Fixtures.JUDGE, PROFILE_ID.toString())))
                .contains("href=\"/user-profile/" + PROFILE_ID + "\"");
    }

    @Test
    void aNormalSearchKeepsTheLeanListAndHandlersReadNothingAboutTheUuid() {
        assertThat(list(Fixtures.ORGA, "Syn").lean()).isTrue();
        ListView handler = list(Fixtures.HANDLER, PROFILE_ID.toString());
        assertThat(handler.lean()).isTrue();
        assertThat(handler.idSearch()).isFalse();
        assertThat(render(handler)).contains(">Name or user name<").doesNotContain("UUID");
    }

    /** Who only finds a profile by its id does not see its values of the additional key either (ADR-064). */
    @Test
    void theSearchByIdShowsNoValueOfTheKeyOfTheApplication() {
        TestListKey key = new TestListKey();
        UserProfile player = locked().toBuilder().roles(Set.of("player")).build();
        key.labels.put(PROFILE_ID, List.of("Alpha team"));
        var settings = new UserProfileWebSettings("/user-profile", "app/userProfilePage", "/login", "X-API-Key",
                "/link", 20, false, false, true);
        var views = new UserProfileViews(new ProfileAccess(Fixtures.dcisPolicy(true)), WebFixtures.lifetime(),
                settings, WebFixtures.time(), List.of(key), WebFixtures.CLOCK, WebFixtures.messages());

        ListView view = views.list(new MockHttpServletRequest("GET", "/user-profile"),
                new UserProfileFilter(null, PROFILE_ID.toString(), false, false), new Page<>(List.of(player), 0, 20, 1),
                new SecurityCaller(UUID.randomUUID(), WebFixtures.ISSUER, "sub-orga", Set.of(Fixtures.ORGA)), EN);

        assertThat(view.rows()).singleElement().satisfies(row -> assertThat(row.values()).isEmpty());
    }
}
