/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.RolePolicy;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.DetailView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.FamilyChoice;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.RoleChoice;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Tab;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static de.paladinsinn.torg.core.security.web.WebFixtures.EN;
import static de.paladinsinn.torg.core.security.web.WebFixtures.ISSUER;
import static de.paladinsinn.torg.core.security.web.WebFixtures.OWNER_ID;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The detail page of an application with a closed list of scopes and without API keys, like Core Earth News (ADR-064):
 * the role form offers every scope of the list as a check box and no text field, an open family keeps its text field,
 * and the tab of the API keys is missing.
 */
class UserProfileClosedFamilyTest {
    private static final String EDITOR = "editor";
    private static final String HELD = "editor/delphi-council";

    private static DetailView detail(final Map<String, List<String>> scopes, final boolean apiKeys) {
        RolePolicy policy = new RolePolicy(new RoleCatalogue(List.of(Fixtures.ADMIN, EDITOR),
                Map.of(EDITOR, "ROLE_EDITOR_"), scopes), Map.of(Fixtures.ADMIN, List.of("editor/*")),
                List.of(Fixtures.ADMIN), Fixtures.ADMIN, List.of());
        UserProfileViews views = new UserProfileViews(new ProfileAccess(policy), WebFixtures.lifetime(),
                new UserProfileWebSettings("/user-profile", "v", "/login", "X-API-Key", "/link", 20, false, false,
                        false, apiKeys), WebFixtures.time(), List.of(), WebFixtures.CLOCK, null);
        return views.detail(new MockHttpServletRequest(), WebFixtures.other(HELD),
                new SecurityCaller(OWNER_ID, ISSUER, "owner", Set.of(Fixtures.ADMIN)), EN, null, List.of(), null,
                Map.of());
    }

    private static String render(final DetailView view) {
        TemplateEngine engine = TemplateEngine.create(
                new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-user-profile-closed-family-test-classes"), ContentType.Html,
                UserProfileClosedFamilyTest.class.getClassLoader());
        var output = new StringOutput();
        engine.render("torg/user-profile/detail.jte", Map.of("view", view, "t", EN), output);
        return output.toString();
    }

    @Test
    void aClosedFamilyOffersEveryScopeOfItsListAndNoTextField() {
        DetailView view = detail(Map.of(EDITOR, List.of("syn-faction", "delphi-council")), true);

        assertThat(view.roleForm().families()).containsExactly(new FamilyChoice(EDITOR, "Editors of single factions",
                List.of(new RoleChoice(HELD, "Editor of the faction delphi-council", true),
                        new RoleChoice("editor/syn-faction", "Editor of the faction syn-faction", false)), null));
        assertThat(render(view)).contains("name=\"roles\"", "value=\"editor/syn-faction\"",
                "value=\"" + HELD + "\" checked", "Editors of single factions")
                .doesNotContain("scope-editor", "Enter the scope of the new role", "torg-up-null");
    }

    @Test
    void anOpenFamilyKeepsTheHeldRolesAndTheTextField() {
        DetailView view = detail(Map.of(), true);

        assertThat(view.roleForm().families()).extracting(FamilyChoice::fieldName).containsExactly("scope-editor");
        assertThat(view.roleForm().families().getFirst().roles()).extracting(RoleChoice::value).containsExactly(HELD);
        assertThat(render(view)).contains("name=\"scope-editor\"", "aria-describedby=\"torg-up-scope-editor-hint\"");
    }

    @Test
    void anApplicationWithoutApiKeysShowsNoTabForThem() {
        assertThat(detail(Map.of(), true).tabs()).extracting(Tab::id).contains(UserProfileViews.TAB_API_KEYS);
        assertThat(detail(Map.of(), false).tabs()).extracting(Tab::id)
                .containsExactly(UserProfileViews.TAB_DETAILS, UserProfileViews.TAB_HISTORY);
    }
}
