/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.persistence.history.web.HistoryView;
import de.paladinsinn.torg.core.security.application.port.in.Page;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.AdminActions;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ApiKeyCreatedView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ApiKeyFormView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ApiKeyRole;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ApiKeyRow;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ApiKeysView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.AttributeField;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Csrf;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.DetailView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.DiscordView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.DriveThruView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ErrorView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Fact;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.FamilyChoice;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.FormView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.ListView;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Option;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Paging;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.RoleChoice;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.RoleForm;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Row;
import de.paladinsinn.torg.core.security.web.UserProfileViewModels.Tab;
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
import java.util.UUID;

import static de.paladinsinn.torg.core.security.web.WebFixtures.EN;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Renders the shared JTE fragments of the profile pages from their template source (ADR-064), through the default
 * layout and the dispatching page as the applications do. The applications compile the same sources; this test
 * compiles them at runtime. Every value is escaped.
 */
class UserProfileFragmentsTest {
    private static final Csrf CSRF = new Csrf("_csrf", "token-1");
    private static final Paging ONE_PAGE = new Paging(1, 1, 1, null, null);
    private static final Paging MIDDLE = new Paging(2, 3, 50, "/up?page=1", "/up?page=3");
    private static TemplateEngine engine;

    @BeforeAll
    static void createEngine() {
        engine = TemplateEngine.create(new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte")),
                Path.of("target", "jte-user-profile-test-classes"), ContentType.Html,
                UserProfileFragmentsTest.class.getClassLoader());
    }

    private static String render(final String template, final Map<String, Object> parameters) {
        var output = new StringOutput();
        engine.render(template, parameters, output);
        return output.toString();
    }

    private static String page(final UserProfilePage.Kind kind, final Object view) {
        return render("torg/user-profile/standalone.jte",
                Map.of("page", new UserProfilePage("Title <x>", kind, view, EN)));
    }

    @Test
    void theListShowsTheFilterTheRowsAndThePager() {
        var view = new ListView("/up", "Na<me", List.of(new Option("", "All roles", true),
                new Option("admin", "Administrator", false)), true, true, false,
                List.of(new Row("1", "Jane <b>", "jane", List.of("Administrator"), "Active", "/up/1", List.of())), MIDDLE, false);

        var html = page(UserProfilePage.Kind.LIST, view);

        assertThat(html).contains("<title>Title &lt;x&gt;</title>", "lang=\"en\"", "value=\"Na&lt;me\"",
                "name=\"includeLocked\"", "name=\"includeClosed\"", "Jane &lt;b&gt;", "href=\"/up/1\"",
                "Administrator", "Active", "rel=\"prev\"", "rel=\"next\"", "hx-target=\"#torg-up-results\"",
                "Page 2 of 3 (50 entries)").doesNotContain("Jane <b>");
    }

    @Test
    void theLeanListHasNoStateAndAnEmptyListSaysSo() {
        var lean = new ListView("/up", "", List.of(), false, false, false,
                List.of(new Row("1", "Jane", "jane", List.of(), "Active", "/up/1", List.of())), ONE_PAGE, true);
        var empty = new ListView("/up", "", List.of(), false, false, false, List.of(), ONE_PAGE, true);

        var html = render("torg/user-profile/results.jte", Map.of("view", lean, "t", EN));

        assertThat(html).doesNotContain(">Status<", "Active", "rel=\"next\"");
        assertThat(render("torg/user-profile/results.jte", Map.of("view", empty, "t", EN)))
                .contains("No user profile matches the filter.");
    }

    @Test
    void theFirstAndTheLastPageDisableTheirArrows() {
        var first = render("torg/user-profile/pager.jte",
                Map.of("paging", new Paging(1, 2, 30, null, "/up?page=2"), "t", EN));
        var last = render("torg/user-profile/pager.jte",
                Map.of("paging", new Paging(2, 2, 30, "/up?page=1", null), "t", EN));

        assertThat(first).contains("aria-disabled=\"true\">Previous", "href=\"/up?page=2\"")
                .doesNotContain("hx-get");
        assertThat(last).contains("aria-disabled=\"true\">Next", "href=\"/up?page=1\"");
    }

    private static DetailView detail(final RoleForm roleForm, final DiscordView discord, final DriveThruView drive,
                                     final AdminActions admin, final String closeOwn, final Csrf csrf) {
        return new DetailView("id-1", "Jane <b>", 4L,
                List.of(new Fact("User name", "jane", true), new Fact("Email address", null, false),
                        new Fact("Status", "Active", false)),
                List.of("Administrator"),
                List.of(new Tab("details", "Details", null, true), new Tab("connections", "Connections", null, false),
                        new Tab("api-keys", "API keys", "/up/1/api-keys", false),
                        new Tab("history", "History", "/up/1/history", false)),
                "/up/1/edit", roleForm, discord, drive, admin, closeOwn, List.of("Name is required."), "/up", csrf);
    }

    @Test
    void theDetailShowsEverySectionOfAnAdmin() {
        var roles = new RoleForm("/up/1/roles", List.of(new RoleChoice("admin", "Administrator", true)),
                List.of(new FamilyChoice("editors", "Editors", List.of(new RoleChoice("editors/A", "Editor of A",
                        true)), "scope-editors")), "/up/1/roles/reload");
        var discord = new DiscordView(true, "123456789012345678", "CODE1234", "2026-12-24 13:10", "Send /link CODE1234",
                "/up/1/discord/code", "/up/1/discord/delete");
        var drive = new DriveThruView(true, "/up/1/drivethrurpg-key", "/up/1/drivethrurpg-key/delete", 255);
        var admin = new AdminActions("/up/1/lock", null, "/up/1/close", null, "/up/1/retention-hold?hold=true", null);

        var html = page(UserProfilePage.Kind.DETAIL, detail(roles, discord, drive, admin, null, CSRF));

        assertThat(html).contains("Jane &lt;b&gt;", "<code>jane</code>", "None", "Name is required.",
                "hx-get=\"/up/1/api-keys\"", "hx-trigger=\"shown.bs.tab once\"", "id=\"torg-up-slot-history\"",
                "name=\"_csrf\" value=\"token-1\"", "name=\"version\" value=\"4\"", "value=\"editors/A\"",
                "name=\"scope-editors\"", "Grant a new role of Editors", "/up/1/roles/reload",
                "Linked to the Discord account 123456789012345678.", "<code class=\"fs-5\">CODE1234</code>",
                "The code is valid until 2026-12-24 13:10", "A DriveThruRPG API key is stored.", "type=\"password\"",
                "maxlength=\"255\"", "/up/1/drivethrurpg-key/delete", "data-bs-target=\"#torg-up-lock-modal\"",
                "id=\"torg-up-close-modal\"", "action=\"/up/1/lock\"", "action=\"/up/1/retention-hold?hold=true\"", "Set retention hold", "href=\"/up/1/edit\"", "href=\"/up\"")
                .doesNotContain("/up/1/unlock", "/up/1/restore");
    }

    @Test
    void theDetailOfALockedAndClosedProfileOffersUnlockAndRestore() {
        var roles = new RoleForm("/up/1/roles", List.of(), List.of(), "/up/1/roles/reload");
        var admin = new AdminActions(null, "/up/1/unlock", null, "/up/1/restore", null,
                "/up/1/retention-hold?hold=false");
        var discord = new DiscordView(false, null, null, null, null, null, null);
        var drive = new DriveThruView(false, null, null, 255);

        var html = page(UserProfilePage.Kind.DETAIL, detail(roles, discord, drive, admin, null, null));

        assertThat(html).contains("/up/1/unlock", "/up/1/restore", "No Discord account is linked.",
                "No DriveThruRPG API key is stored.", "/up/1/roles/reload", "Release retention hold")
                .doesNotContain("name=\"_csrf\"", "torg-up-lock-modal", "torg-up-close-modal", "name=\"roles\"",
                        "type=\"password\"");
    }

    @Test
    void theOwnerSeesTheCloseButtonAndItsConfirmation() {
        var discord = new DiscordView(false, null, null, null, null, null, null);
        var drive = new DriveThruView(false, null, null, 255);

        var html = page(UserProfilePage.Kind.DETAIL, detail(null, discord, drive, null, "/up/1/close", CSRF));

        assertThat(html).contains("data-bs-target=\"#torg-up-close-own-modal\"", "Close my account",
                "id=\"torg-up-close-own-modal\"", "action=\"/up/1/close\"", "Close your account?",
                "deleted afterwards", "name=\"_csrf\" value=\"token-1\"").doesNotContain("torg-up-close-modal");
    }

    @Test
    void theLeanDetailHasNoActions() {
        var view = new DetailView("id-1", "Jane", 1L, List.of(), List.of(),
                List.of(new Tab("details", "Details", null, false), new Tab("history", "History", "/h", true)),
                null, null, null, null, null, null, List.of(), null, null);

        var html = page(UserProfilePage.Kind.DETAIL, view);

        assertThat(html).contains("hx-trigger=\"load\"", "None").doesNotContain("All profiles", "Edit", "Roles</h2>");
    }

    @Test
    void theTabsLoadWhenBootstrapShowsThemWhateverTheKeyOrThePointerDid() {
        var html = page(UserProfilePage.Kind.DETAIL, detail(null, null, null, null, null, CSRF));

        // Bootstrap shows a tab on a click and on the keys (arrows, Home, End) and then dispatches shown.bs.tab; a
        // click trigger would leave the panel empty after a key (WCAG 2.1.1, A11Y-13).
        assertThat(html).contains("hx-get=\"/up/1/api-keys\" hx-trigger=\"shown.bs.tab once\"",
                "hx-get=\"/up/1/history\" hx-trigger=\"shown.bs.tab once\"").doesNotContain("click once");
    }

    @Test
    void aTabThatIsSelectedAtTheLoadOfThePageLoadsAtOnce() {
        var view = new DetailView("id-1", "Jane", 1L, List.of(), List.of(),
                List.of(new Tab("details", "Details", null, false), new Tab("history", "History", "/h", true),
                        new Tab("api-keys", "API keys", "/k", false)),
                null, null, null, null, null, null, List.of(), null, null);

        var html = page(UserProfilePage.Kind.DETAIL, view);

        assertThat(html).contains("hx-get=\"/h\" hx-trigger=\"load\"", "hx-get=\"/k\" hx-trigger=\"shown.bs.tab once\"")
                .doesNotContain("click once");
    }

    @Test
    void theFormShowsTheFieldsAndTheErrors() {
        var view = new FormView("id-1", "/up/1/edit", "/up/1", 3L, "Jane <b>", 255, true, true,
                List.of(new Option("UTC", "UTC (+00:00)", false), new Option("Europe/Berlin", "Europe/Berlin", true)),
                true, List.of(new AttributeField("pronouns", "Pronouns", "they", List.of(), false, 40, true),
                        new AttributeField("tier", "Tier", "gold", List.of(new Option("", "None", false),
                                new Option("gold", "Gold", true)), true, 20, false)),
                List.of("Name is required."), CSRF);

        var html = page(UserProfilePage.Kind.FORM, view);

        assertThat(html).contains("action=\"/up/1/edit\"", "value=\"Jane &lt;b>\"", "maxlength=\"255\"",
                "is-invalid", "aria-invalid=\"true\"", "name=\"version\" value=\"3\"", "checked",
                "value=\"Europe/Berlin\" selected", "name=\"attribute.pronouns\"", "name=\"attribute.tier\"",
                "(required)", "value=\"gold\" selected", "Name is required.", "href=\"/up/1\"",
                "name=\"_csrf\"");
    }

    @Test
    void theHistoryListsTheEventsAndAnEmptyHistorySaysSo() {
        var locked = new ProfileHistoryEvent(UUID.randomUUID(), WebFixtures.OWNER_ID, WebFixtures.ADMIN_ID,
                ProfileHistoryType.LOCKED, null, WebFixtures.NOW);
        var changed = new ProfileHistoryEvent(UUID.randomUUID(), WebFixtures.OWNER_ID, WebFixtures.OWNER_ID,
                ProfileHistoryType.MODIFIED, "changed: name", WebFixtures.NOW, null, 7L);

        var html = HistoryFragment.render(history(new Page<>(List.of(locked, changed), 1, 2, 6)));

        assertThat(html).contains("Profile locked", "by another user", "changed: name",
                "hx-target=\"#torg-up-history\"", "/history/" + changed.id() + "/changes")
                .doesNotContain(locked.id().toString());
        assertThat(HistoryFragment.render(history(new Page<>(List.of(), 0, 20, 0)))).contains("No history entries.");
    }

    private static HistoryView history(final Page<ProfileHistoryEvent> page) {
        return WebFixtures.views(true).history(new MockHttpServletRequest(), WebFixtures.OWNER_ID, page, EN);
    }

    @Test
    void theApiKeysTabListsTheKeysWithTheirDialogs() {
        var view = new ApiKeysView("/up/1/api-keys/new", List.of(
                new ApiKeyRow("k1", "torg_abc", "Script <x>", "No role", "2026-12-24", "2027-06-30", "", true,
                        "No limit", "/up/1/api-keys/k1/edit", "/up/1/api-keys/k1/delete", "torg-api-key-revoke-k1"),
                new ApiKeyRow("k2", "torg_def", "Other", "Administrator", "2026-12-24", "2027-06-30", "2026-12-24",
                        false, "60 per minute", null, "/up/1/api-keys/k2/delete", "torg-api-key-revoke-k2")), CSRF);

        var html = render("torg/user-profile/apiKeys.jte", Map.of("view", view, "t", EN));

        assertThat(html).contains("href=\"/up/1/api-keys/new\"", "Script &lt;x&gt;", "expired", "Never",
                "href=\"/up/1/api-keys/k1/edit\"", "id=\"torg-api-key-revoke-k2\"", "Revoke API key torg_def?",
                "action=\"/up/1/api-keys/k2/delete\"", "name=\"_csrf\"")
                .doesNotContain("/up/1/api-keys/k2/edit");
        assertThat(render("torg/user-profile/apiKeys.jte", Map.of("view", new ApiKeysView(null, List.of(), null),
                "t", EN))).contains("There are no API keys.").doesNotContain("New API key");
    }

    @Test
    void theFormOfANewKeyAndTheFormOfAnAdmin() {
        var owner = new ApiKeyFormView("/up/1/api-keys", "/up/1?tab=api-keys", null, true, "Script",
                List.of(new ApiKeyRole("admin", "Administrator", false, true),
                        new ApiKeyRole("chief-editor", "Chief editor", true, false)),
                "No role", "2027-06-30", "2026-12-24", "2028-12-23", "Until the end of the day", false, "", 100_000,
                List.of("Expires is required."), true, true, true, false, CSRF);
        var admin = new ApiKeyFormView("/up/1/api-keys/k1", "/up/1?tab=api-keys", "torg_abc", false, "Script",
                List.of(), "Administrator", "2027-06-30", "2026-12-24", "2028-12-23", "hint", true, "60", 100_000,
                List.of(), false, false, false, true, null);
        var none = new ApiKeyFormView("/up/1/api-keys", "/back", null, true, "", List.of(), "No role", "", "a", "b",
                "hint", false, "", 1, List.of(), false, false, false, false, null);

        assertThat(page(UserProfilePage.Kind.API_KEY_FORM, owner)).contains("New API key", "privileged",
                "value=\"chief-editor\" checked", "min=\"2026-12-24\"", "max=\"2028-12-23\"", "Until the end of the day",
                "Expires is required.", "Create API key").doesNotContain("name=\"rateLimit\"");
        assertThat(page(UserProfilePage.Kind.API_KEY_FORM, admin)).contains("Edit API key torg_abc",
                "name=\"rateLimit\"", "value=\"60\"", "max=\"100000\"", "<dd class=\"col-sm-9\">Administrator</dd>",
                "Save").doesNotContain("name=\"description\"");
        assertThat(page(UserProfilePage.Kind.API_KEY_FORM, none)).contains("No role");
    }

    @Test
    void theNewKeyIsShownOnce() {
        var view = new ApiKeyCreatedView("torg_abc.secret", "torg_abc", "Script", "No role", "2027-06-30",
                "X-API-Key", "/up/1?tab=api-keys");

        var html = page(UserProfilePage.Kind.API_KEY_CREATED, view);

        assertThat(html).contains("value=\"torg_abc.secret\"", "readonly", "It is shown only once",
                "Send the key in the HTTP header X-API-Key.", "href=\"/up/1?tab=api-keys\"");
    }

    @Test
    void theErrorPageAndTheErrorFragment() {
        assertThat(page(UserProfilePage.Kind.ERROR, new ErrorView("Not found", "Gone.", "/up/me")))
                .contains("Not found", "Gone.", "href=\"/up/me\"", "Back");
        assertThat(render("torg/user-profile/error.jte", Map.of("view", new ErrorView("Oops", "Text", null),
                "t", EN))).contains("Oops").doesNotContain("Back");
    }
}
