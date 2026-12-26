/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.core.content.systeminformation.SystemInformationBar;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * The system information in the Torg Codex (ADR-059), wiring only; the rules are tested in {@code torg-content}: the
 * chief editor creates, replaces, changes, and deletes the message on the admin pages, with the history of the old
 * messages; other editors and visitors without a login are refused; every visitor, anonymous ones included, sees the
 * bar above the content of the reader and of the admin pages inside the time window and nowhere else; the REST API
 * below {@code /api/admin} serves bearer tokens of the admin only; chief editors are refused (ADR-064).
 */
@Sql(scripts = {"/sql/editorial-suite-system-information.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-catalog-seed.sql"}, executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = {"/sql/editorial-suite-system-information.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-catalog-cleanup.sql"}, executionPhase = AFTER_TEST_CLASS)
@lombok.RequiredArgsConstructor(onConstructor_ = @Autowired)
class SystemInformationAdminIT extends EditorialTestSupport {
    private static final String SUITE = "sysinfo";
    private static final String PAGE = "/admin/system-information";
    private static final String API = "/api/admin/system-information";
    private static final String READER = "/articles/imprint";
    private static final String BAR = "id=\"torg-system-information\"";
    private static final Pattern VERSION = Pattern.compile("name=\"version\" value=\"(\\d+)\"");
    private static final Pattern DETAIL = Pattern.compile("href=\"/admin/system-information/([0-9a-f-]{36})\"");

    private final WebApplicationContext context;
    private final JdbcTemplate jdbc;
    private final SystemInformationBar bar;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        jdbc.update("DELETE FROM torg_system_information");
        bar.changed();
    }

    /** An admin who is also chief editor, so the admin pages show the catalog too (ADR-064). */
    private MockHttpSession chief(String subject) throws Exception {
        return browserLogin(mvc, "sysinfo-" + subject, "sysinfo-" + subject, List.of(ADMIN, CHIEF));
    }

    /** A chief editor without the role admin: no system information (ADR-064). */
    private MockHttpSession chiefOnly(String subject) throws Exception {
        return browserLogin(mvc, "sysinfo-" + subject, "sysinfo-" + subject, List.of(CHIEF));
    }

    private MockHttpSession editor(String subject) throws Exception {
        return browserLogin(mvc, "sysinfo-" + subject, "sysinfo-" + subject, List.of(editorRole(SUITE + "-a")));
    }

    private MvcResult publish(MockHttpSession session, String english, String german, String start, String end)
            throws Exception {
        MockHttpServletRequestBuilder request = post(PAGE).session(session).with(csrf()).param("texts[en]", english)
                .param("texts[de]", german);
        if (start != null) {
            request.param("startDate", start);
        }
        if (end != null) {
            request.param("endDate", end);
        }
        return mvc.perform(request).andReturn();
    }

    private String body(MockHttpServletResponse response) throws Exception {
        return response.getContentAsString();
    }

    private String reader(String query) throws Exception {
        var response = mvc.perform(get(READER + query)).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(200);
        return body(response);
    }

    private String today(int plusDays) {
        return LocalDate.now(ZoneOffset.UTC).plusDays(plusDays).toString();
    }

    @Test
    void theChiefEditorCreatesChangesAndDeletesTheMessageAndAnonymousVisitorsSeeTheBar() throws Exception {
        var session = chief("flow");
        assertThat(reader("")).doesNotContain(BAR);
        var empty = mvc.perform(get(PAGE).session(session)).andReturn().getResponse();
        assertThat(empty.getStatus()).isEqualTo(200);
        assertThat(body(empty)).contains("id=\"system-information-empty\"").contains("id=\"admin-system-information\"")
                .contains("href=\"/admin/system-information/new\"");
        assertThat(body(mvc.perform(get(PAGE + "/new").session(session)).andReturn().getResponse()))
                .contains("name=\"texts[en]\"").contains("name=\"texts[de]\"").contains("name=\"startDate\"")
                .contains("name=\"_csrf\"");

        var created = publish(session, "Maintenance on **Friday**", "Wartung am **Freitag**", null, null);
        assertThat(created.getResponse().getStatus()).as(body(created.getResponse())).isEqualTo(303);
        assertThat(created.getResponse().getRedirectedUrl()).isEqualTo(PAGE);
        var overview = mvc.perform(get(PAGE).session(session)).andReturn()
                .getResponse();
        assertThat(body(overview)).contains("<strong>Friday</strong>").contains("Shown now")
                .contains("The system information is saved.").contains("data-severity=\"success\"")
                .contains(BAR);

        // Every visitor sees the bar, in the language of the visitor and with the default language as fallback.
        assertThat(reader("")).contains(BAR).contains("<strong>Friday</strong>");
        assertThat(reader("?lang=de")).contains(BAR).contains("<strong>Freitag</strong>");
        assertThat(reader("?lang=fr")).contains("<strong>Friday</strong>");

        // A new message replaces the current one; the old one moves to the history.
        var replaced = publish(session, "Second message", "Zweite Nachricht", today(-1), today(5));
        assertThat(replaced.getResponse().getStatus()).as(body(replaced.getResponse())).isEqualTo(303);
        // The browser follows the redirect, which consumes the flash attribute of the confirmation.
        mvc.perform(get(PAGE).session(session));
        assertThat(reader("")).contains("Second message").doesNotContain("Friday");
        var history = body(mvc.perform(get(PAGE + "/history").session(session)).andReturn().getResponse());
        // The bar above the content shows the current message on every page, so the test looks at the rows only.
        assertThat(history).contains("Show: Maintenance on **Friday**").doesNotContain("Show: Second message");
        var detailId = DETAIL.matcher(history);
        assertThat(detailId.find()).isTrue();
        String oldId = detailId.group(1);

        // The detail and the form of the old message; a change keeps it an old message.
        var detail = body(mvc.perform(get(PAGE + "/" + oldId).session(session)).andReturn().getResponse());
        assertThat(detail).contains("<strong>Freitag</strong>").contains("Old");
        var form = body(mvc.perform(get(PAGE + "/" + oldId + "/edit").session(session)).andReturn().getResponse());
        assertThat(form).contains("Maintenance on **Friday**");
        var version = VERSION.matcher(form);
        assertThat(version.find()).isTrue();
        var edited = mvc.perform(post(PAGE + "/" + oldId).session(session).with(csrf())
                .param("texts[en]", "Maintenance moved").param("texts[de]", "Wartung verschoben")
                .param("version", version.group(1))).andReturn();
        assertThat(edited.getResponse().getStatus()).as(body(edited.getResponse())).isEqualTo(303);
        assertThat(edited.getResponse().getRedirectedUrl()).isEqualTo(PAGE + "/" + oldId);
        assertThat(body(mvc.perform(get(PAGE + "/" + oldId).session(session))
                .andReturn().getResponse())).contains("Maintenance moved").contains("The system information is saved.");
        assertThat(reader("")).contains("Second message");

        // The same stale version is a conflict: 409 with the error toast and the form again.
        var stale = mvc.perform(post(PAGE + "/" + oldId).session(session).with(csrf())
                .param("texts[en]", "Stale").param("version", version.group(1))).andReturn().getResponse();
        assertThat(stale.getStatus()).isEqualTo(409);
        assertThat(body(stale)).contains("Somebody changed the system information in the meantime")
                .contains("data-severity=\"error\"");

        // Delete the current message: the bar disappears, the message stays in the history.
        var deleted = mvc.perform(post(PAGE + "/current/delete").session(session).with(csrf())).andReturn();
        assertThat(deleted.getResponse().getStatus()).isEqualTo(303);
        assertThat(body(mvc.perform(get(PAGE).session(session)).andReturn()
                .getResponse())).contains("The system information is deleted.").contains("id=\"system-information-empty\"");
        assertThat(reader("")).doesNotContain(BAR);
        assertThat(body(mvc.perform(get(PAGE + "/history").session(session)).andReturn().getResponse()))
                .contains("Second message");
        assertThat(mvc.perform(post(PAGE + "/current/delete").session(session).with(csrf())).andReturn()
                .getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    void aMessageOutsideItsTimeWindowShowsNoBar() throws Exception {
        var session = chief("window");

        publish(session, "Later", "Spaeter", today(3), null);
        assertThat(reader("")).doesNotContain(BAR);
        assertThat(body(mvc.perform(get(PAGE).session(session)).andReturn().getResponse()))
                .contains("Not shown now").doesNotContain(BAR);

        publish(session, "Over", "Vorbei", today(-5), today(-2));
        assertThat(reader("")).doesNotContain(BAR);

        publish(session, "Now", "Jetzt", today(-1), today(1));
        assertThat(reader("")).contains(BAR).contains("Now");
    }

    @Test
    void invalidInputIsShownAtTheFieldsWithoutSaving() throws Exception {
        var session = chief("invalid");

        var missing = publish(session, " ", "Wartung", null, null).getResponse();
        assertThat(missing.getStatus()).isEqualTo(422);
        assertThat(body(missing)).contains("This value is required.");
        var period = publish(session, "Text", "Text", today(5), today(2)).getResponse();
        assertThat(period.getStatus()).isEqualTo(422);
        assertThat(body(period)).contains("The end must be after the start.");
        var badDate = mvc.perform(post(PAGE).session(session).with(csrf()).param("texts[en]", "Text")
                .param("startDate", "not-a-date")).andReturn().getResponse();
        assertThat(badDate.getStatus()).isEqualTo(422);
        assertThat(body(badDate)).contains("The date is not valid.");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_system_information", Integer.class)).isZero();
    }

    @Test
    void otherEditorsChiefEditorsAndVisitorsWithoutALoginAreRefused() throws Exception {
        var editor = editor("editor");
        var chiefEditor = chiefOnly("chief-only");
        for (var session : List.of(editor, chiefEditor)) {
            for (String path : List.of(PAGE, PAGE + "/new", PAGE + "/history")) {
                assertThat(mvc.perform(get(path).session(session)).andReturn().getResponse().getStatus()).as(path)
                        .isEqualTo(403);
            }
        }
        assertThat(mvc.perform(post(PAGE).session(chiefEditor).with(csrf()).param("texts[en]", "Hijacked"))
                .andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(mvc.perform(post(PAGE).session(editor).with(csrf()).param("texts[en]", "Hijacked")).andReturn()
                .getResponse().getStatus()).isEqualTo(403);
        assertThat(mvc.perform(post(PAGE + "/current/delete").session(editor).with(csrf())).andReturn().getResponse()
                .getStatus()).isEqualTo(403);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_system_information", Integer.class)).isZero();
        // The menu entry is offered to the admin only.
        var catalog = body(mvc.perform(get("/admin/catalog/spells").session(editor)).andReturn().getResponse());
        assertThat(catalog).doesNotContain("admin-system-information");
        assertThat(body(mvc.perform(get("/admin/catalog/spells").session(chiefEditor)).andReturn().getResponse()))
                .doesNotContain("admin-system-information");
        assertThat(body(mvc.perform(get("/admin/catalog/spells").session(chief("menu"))).andReturn().getResponse()))
                .contains("id=\"admin-system-information\"");

        assertThat(mvc.perform(get(PAGE)).andReturn().getResponse().getStatus()).isEqualTo(302);
        assertThat(mvc.perform(post(PAGE).with(csrf()).param("texts[en]", "Hijacked")).andReturn().getResponse()
                .getStatus()).isEqualTo(302);
    }

    @Test
    void browserWritesNeedTheCsrfToken() throws Exception {
        var session = chief("csrf");

        var forged = mvc.perform(post(PAGE).session(session).param("texts[en]", "Forged")).andReturn().getResponse();

        assertThat(forged.getStatus()).isEqualTo(403);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_system_information", Integer.class)).isZero();
        assertThat(mvc.perform(post(PAGE + "/current/delete").session(session)).andReturn().getResponse().getStatus())
                .isEqualTo(403);
    }

    @Test
    void theRestApiServesBearerTokensOfTheAdminOnly() throws Exception {
        String chief = accessToken("sysinfo-api-admin", "sysinfo-api-admin", List.of(ADMIN));
        String editor = accessToken("sysinfo-api-editor", "sysinfo-api-editor", List.of(editorRole(SUITE + "-a")));
        String chiefEditor = accessToken("sysinfo-api-chief", "sysinfo-api-chief", List.of(CHIEF));
        assertThat(api(HttpMethod.GET, API + "/current", chiefEditor, null).getStatus()).isEqualTo(403);
        String body = "{\"texts\":{\"en\":\"API **message**\"},\"start\":\"" + today(-1) + "T00:00:00Z\"}";

        assertThat(api(HttpMethod.GET, API + "/current", null, null).getStatus()).isEqualTo(401);
        assertThat(api(HttpMethod.POST, API, editor, body).getStatus()).isEqualTo(403);
        assertThat(api(HttpMethod.GET, API + "/current", chief, null).getStatus()).isEqualTo(404);

        var created = api(HttpMethod.POST, API, chief, body);
        assertThat(created.getStatus()).as(body(created)).isEqualTo(201);
        assertThat(created.getHeader("Location")).contains(API + "/");
        assertThat(created.getHeader("Set-Cookie")).isNull();
        assertThat(body(created)).contains("API **message**").contains("\"version\"");
        assertThat(api(HttpMethod.GET, API + "/current", editor, null).getStatus()).isEqualTo(403);
        assertThat(body(api(HttpMethod.GET, API + "/current", chief, null))).contains("API **message**");
        assertThat(reader("")).contains(BAR).contains("<strong>message</strong>");
        assertThat(api(HttpMethod.GET, API + "/history", chief, null).getStatus()).isEqualTo(200);

        assertThat(api(HttpMethod.DELETE, API + "/current", chief, null).getStatus()).isEqualTo(204);
        assertThat(reader("")).doesNotContain(BAR);
        assertThat(api(HttpMethod.DELETE, API + "/current", chief, null).getStatus()).isEqualTo(404);
        assertThat(body(api(HttpMethod.GET, API + "/history", chief, null))).contains("API **message**");
    }

    private MockHttpServletResponse api(HttpMethod method, String path, String token, String content)
            throws Exception {
        MockHttpServletRequestBuilder request = MockMvcRequestBuilders.request(method, path)
                .accept(MEDIA_TYPE).contentType(MEDIA_TYPE);
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (content != null) {
            request.content(content);
        }
        return mvc.perform(request).andReturn().getResponse();
    }
}
