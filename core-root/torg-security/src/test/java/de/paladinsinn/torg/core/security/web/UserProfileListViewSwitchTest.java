/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileFilter;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ListView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Option;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Paging;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Row;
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

import static de.paladinsinn.torg.core.security.web.WebFixtures.EN;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The optional switch between table and tiles of the profile list (ADR-064): off by default, on with
 * {@code torg.security.web.view-switch.enabled}; the filter, the pager, and the switch keep the chosen view.
 */
class UserProfileListViewSwitchTest {
    private static final Paging MIDDLE = new Paging(2, 3, 50, "/up?view=tiles&page=1", "/up?view=tiles&page=3");
    private static final List<Row> ROWS = List.of(new Row("1", "Jane <b>", "jane", List.of("Administrator"), "Active",
            "/up/1"));
    private static final SecurityCaller ADMIN = new SecurityCaller(WebFixtures.ADMIN_ID, WebFixtures.ISSUER, "admin",
            Set.of("admin"));
    private static TemplateEngine engine;

    @BeforeAll
    static void createEngine() {
        engine = TemplateEngine.create(new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-user-profile-view-switch-test-classes"), ContentType.Html,
                UserProfileListViewSwitchTest.class.getClassLoader());
    }

    private static String render(final String template, final Map<String, Object> parameters) {
        var output = new StringOutput();
        engine.render(template, parameters, output);
        return output.toString();
    }

    private static UserProfileViews views(final boolean viewSwitch) {
        var settings = new UserProfileWebSettings("/user-profile", "app/userProfilePage", "/login", "X-API-Key",
                "/link", 20, true, true, viewSwitch);
        return new UserProfileViews(WebFixtures.access(false), WebFixtures.lifetime(), settings, WebFixtures.time(),
                List.of(), WebFixtures.CLOCK, WebFixtures.messages());
    }

    private static ListView list(final boolean viewSwitch, final String view) {
        var request = new MockHttpServletRequest("GET", "/user-profile");
        if (view != null) {
            request.setParameter(UserProfileViews.VIEW_PARAMETER, view);
        }
        return views(viewSwitch).list(request, new UserProfileFilter("admin", "Ja ne", true, false),
                new Page<>(List.of(WebFixtures.owner("admin")), 1, 1, 3), ADMIN, EN);
    }

    @Test
    void withoutTheSwitchTheListIsATableAndIgnoresTheParameter() {
        ListView view = list(false, "tiles");

        assertThat(view.tiles()).isFalse();
        assertThat(view.viewSwitch()).isFalse();
        assertThat(view.listUrl()).isNull();
        assertThat(view.tilesUrl()).isNull();
        assertThat(view.paging().nextUrl()).doesNotContain("view=");
        assertThat(new ListView("/up", "", List.of(), false, false, false, ROWS, MIDDLE, false, false, "/up", null)
                .viewSwitch()).as("both URLs are needed").isFalse();
    }

    @Test
    void theSwitchKeepsTheFilterAndThePagerKeepsTheView() {
        ListView table = list(true, null);
        ListView tiles = list(true, "tiles");

        assertThat(table.tiles()).isFalse();
        assertThat(table.viewSwitch()).isTrue();
        assertThat(table.listUrl()).isEqualTo("/user-profile?text=Ja%20ne&role=admin&includeLocked=true");
        assertThat(table.tilesUrl()).isEqualTo("/user-profile?text=Ja%20ne&role=admin&includeLocked=true&view=tiles");
        assertThat(table.paging().nextUrl()).doesNotContain("view=");
        assertThat(tiles.tiles()).isTrue();
        assertThat(tiles.paging().nextUrl()).contains("view=tiles", "page=3");
        assertThat(tiles.paging().previousUrl()).contains("view=tiles", "page=1");
        assertThat(list(true, "table").tiles()).isFalse();
    }

    @Test
    void theTitleBarOffersTheSwitchAndTheFormKeepsTheTiles() {
        var tiles = new ListView("/up", "", List.of(new Option("", "All roles", true)), true, false, false, ROWS,
                MIDDLE, false, true, "/up", "/up?view=tiles");
        var table = new ListView("/up", "", List.of(new Option("", "All roles", true)), true, false, false, ROWS,
                MIDDLE, false, false, "/up", "/up?view=tiles");

        String html = render("torg/user-profile/list.jte", Map.of("view", tiles, "t", EN));
        assertThat(html).contains("torg-up-page-header", "torg-up-page-actions", "btn-group", "aria-label=\"View\"",
                "href=\"/up?view=tiles\"", ">List<", ">Tiles<", "name=\"view\" value=\"tiles\"", "torg-up-tiles",
                "card-footer", "Jane &lt;b&gt;").doesNotContain("<table", "Jane <b>");
        assertThat(html.indexOf("btn btn-outline-secondary active")).isGreaterThan(html.indexOf(">List<"));

        String tableHtml = render("torg/user-profile/list.jte", Map.of("view", table, "t", EN));
        assertThat(tableHtml).contains("btn-group", "<table").doesNotContain("name=\"view\"", "torg-up-tiles");
        assertThat(tableHtml.indexOf("btn btn-outline-secondary active")).isLessThan(tableHtml.indexOf(">List<"));
    }

    @Test
    void withoutTheSwitchTheTitleHasNoActionsAndLeanTilesHaveNoStatus() {
        var plain = new ListView("/up", "", List.of(), false, false, false, ROWS, MIDDLE, false);
        var leanTiles = new ListView("/up", "", List.of(), false, false, false, ROWS, MIDDLE, true, true, "/up",
                "/up?view=tiles");

        assertThat(render("torg/user-profile/list.jte", Map.of("view", plain, "t", EN)))
                .contains("<h1 class=\"h4 mb-4\">").doesNotContain("torg-up-page-header", "btn-group");
        assertThat(render("torg/user-profile/results.jte", Map.of("view", leanTiles, "t", EN)))
                .contains("torg-up-tiles", "<code>jane</code>").doesNotContain("card-footer", "Active");
    }
}
