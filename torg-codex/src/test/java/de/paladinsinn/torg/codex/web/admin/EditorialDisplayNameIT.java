package de.paladinsinn.torg.codex.web.admin;

import com.atlassian.oai.validator.OpenApiInteractionValidator;
import com.atlassian.oai.validator.model.Request;
import com.atlassian.oai.validator.model.SimpleRequest;
import com.atlassian.oai.validator.model.SimpleResponse;
import de.paladinsinn.torg.codex.application.port.out.EditorialIdentityPort;
import io.micrometer.core.instrument.MeterRegistry;
import io.swagger.v3.parser.OpenAPIV3Parser;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.boot.json.JsonWriter;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Editor display names on both admin surfaces (T055, SC-010, FR-017, FR-018): initial names for unique, clashing
 * and missing {@code preferred_username} values; own renames by every editor and renames of anyone by the chief in
 * the CSRF-protected browser and through the stateless bearer API; {@code 403} for every foreign rename by a non-chief
 * editor; a {@code displayName} field diagnostic for duplicates and blank names; later logins never overwrite a chosen
 * name. API exchanges are validated against {@code admin-catalog.openapi.yaml}; logs and telemetry carry no names or
 * subjects.
 */
@Sql(scripts = {"/sql/editorial-suite-display-names.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-catalog-seed.sql", "/sql/editorial-resource-seed.sql"}, executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = {"/sql/editorial-suite-display-names.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-resource-cleanup.sql", "/sql/editorial-catalog-cleanup.sql"}, executionPhase = AFTER_TEST_CLASS)
@ExtendWith(OutputCaptureExtension.class)
@lombok.RequiredArgsConstructor(onConstructor_ = @Autowired)
class EditorialDisplayNameIT extends EditorialTestSupport {
    private static final Path SPECIFICATION = Path.of("..", "specs", "010-admin-catalog-editor", "contracts",
            "admin-catalog.openapi.yaml").toAbsolutePath().normalize();
    private static final String SUITE = "names";
    private static final String A = SUITE + "-a";
    private static final String PAGE = "/admin/editors";
    private static final String API = "/api/admin/editors";
    private static final String TELEMETRY = "torg.codex.editorial.editors";
    private static final String TAKEN = "already used by another editor";
    private static final String REQUIRED = "Enter a display name.";
    private static OpenApiInteractionValidator validator;

    private final WebApplicationContext context;
    private final TransactionTemplate transactions;
    private final EntityManager entities;
    private final EditorialIdentityPort identities;
    private final MeterRegistry meters;
    private MockMvc mvc;

    @BeforeAll
    static void contract() throws Exception {
        assertThat(new OpenAPIV3Parser().readLocation(SPECIFICATION.toUri().toString(), null, null).getMessages())
                .isEmpty();
        validator = OpenApiInteractionValidator.createForInlineApiSpecification(Files.readString(SPECIFICATION)).build();
    }

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        grantBrowserPermissions(resourceId(SUITE, 1));
    }

    @Test
    void initialNamesFollowPreferredUsernameWithTheIssuerOnAClashAndTheSubjectWithoutTheClaim() throws Exception {
        var first = browserLogin(mvc, "names-initial-browser", "names-initial", List.of(editorRole(A)));
        assertThat(page(first)).contains("value=\"names-initial\"");
        String clash = accessToken("names-initial-api", "names-initial", List.of(editorRole(A)), null);
        assertThat(editors(clash)).containsExactly(Map.of("id", id("names-initial-api"),
                "displayName", "names-initial (" + issuer() + ")", "self", true));
        String anonymous = accessToken("names-initial-anonymous", null, List.of(editorRole(A)), null);
        assertThat(editors(anonymous)).extracting(editor -> editor.get("displayName"))
                .containsExactly("names-initial-anonymous (" + issuer() + ")");
        // The page never shows the raw subject or issuer when a display name exists.
        assertThat(page(first)).doesNotContain("names-initial-browser").doesNotContain(issuer());
    }

    @Test
    void editorsRenameThemselvesOnBothSurfacesAndLaterLoginsKeepTheName(CapturedOutput output) throws Exception {
        var browser = browserLogin(mvc, "names-own-browser", "names-own-browser", List.of(editorRole(A)));
        assertThat(page(browser)).contains("value=\"names-own-browser\"");
        UUID self = UUID.fromString(id("names-own-browser"));
        var saved = post(browser, self, "  names Own Browser Renamed ");
        assertThat(saved.getStatus()).as(saved.getContentAsString()).isEqualTo(303);
        assertThat(saved.getRedirectedUrl()).isEqualTo(PAGE + "?saved=1");
        assertThat(page(browser)).contains("value=\"names Own Browser Renamed\"");
        var catalog = mvc.perform(get("/admin/catalog/spells").session(browser)).andReturn().getResponse();
        assertThat(catalog.getStatus()).isEqualTo(200);
        assertThat(catalog.getContentAsString()).contains("id=\"admin-editor\"").contains("names Own Browser Renamed")
                .doesNotContain("names-own-browser");
        var again = browserLogin(mvc, "names-own-browser", "names-own-browser", List.of(editorRole(A)));
        assertThat(page(again)).contains("value=\"names Own Browser Renamed\"");
        assertThat(identities.displayName(self)).contains("names Own Browser Renamed");

        // A plain access token suffices: display names need no publication scope and no UMA challenge.
        String token = accessToken("names-own-api", "names-own-api", List.of(editorRole(A)), null);
        assertThat(editors(token)).extracting(editor -> editor.get("displayName")).containsExactly("names-own-api");
        UUID apiSelf = UUID.fromString(id("names-own-api"));
        var renamed = exchange("PUT", API + "/" + apiSelf + "/display-name", token, change("names Own Api Renamed"));
        assertThat(renamed.response().getStatus()).as(renamed.response().getContentAsString()).isEqualTo(200);
        assertThat(json(renamed.response())).isEqualTo(Map.of("id", apiSelf.toString(),
                "displayName", "names Own Api Renamed", "self", true));
        assertThat(renamed.session()).as("stateless bearer API").isNull();
        assertThat(renamed.response().getHeader("Set-Cookie")).isNull();
        assertThat(renamed.response().getHeader("Cache-Control")).contains("no-store");
        assertThat(editors(accessToken("names-own-api", "names-own-api", List.of(editorRole(A)), null)))
                .extracting(editor -> editor.get("displayName")).containsExactly("names Own Api Renamed");
        assertThat(audits(self)).containsExactly(self + " rename");
        assertThat(audits(apiSelf)).containsExactly(apiSelf + " rename");

        String logs = output.getAll();
        assertThat(logs).doesNotContain("names Own Browser Renamed").doesNotContain("names Own Api Renamed")
                .doesNotContain("names-own-browser").doesNotContain("names-own-api").doesNotContain(token);
        assertThat(logs).contains("\"editorialOperation\":\"rename-display-name\"");
    }

    @Test
    void onlyTheChiefRenamesOtherEditorsOnBothSurfaces() throws Exception {
        String bobToken = accessToken("names-bob", "names-bob", List.of(editorRole(A)), null);
        assertThat(editors(bobToken)).extracting(entry -> entry.get("displayName")).containsExactly("names-bob");
        UUID bob = UUID.fromString(id("names-bob"));
        var editor = browserLogin(mvc, "names-carol", "names-carol", List.of(editorRole(A)));
        String carolToken = accessToken("names-carol", "names-carol", List.of(editorRole(A)),
                List.of(permission(resourceId(SUITE, 1), READ, WRITE)));

        assertThat(page(editor)).doesNotContain("names-bob");
        assertThat(editors(carolToken)).extracting(entry -> entry.get("displayName")).containsExactly("names-carol");
        var browserDenied = post(editor, bob, "names Hijacked");
        assertThat(browserDenied.getStatus()).isEqualTo(403);
        assertThat(browserDenied.getContentAsString()).doesNotContain("names-bob");
        for (String proposal : List.of("names Hijacked", "", "names-carol")) {
            var denied = exchange("PUT", API + "/" + bob + "/display-name", carolToken, change(proposal)).response();
            assertThat(denied.getStatus()).as(proposal).isEqualTo(403);
            assertThat(json(denied)).containsEntry("code", "denied");
        }
        assertThat(exchange("PUT", API + "/" + UUID.randomUUID() + "/display-name", carolToken, change("names Ghost"))
                .response().getStatus()).isEqualTo(403);
        assertThat(identities.displayName(bob)).contains("names-bob");

        var chief = browserLogin(mvc, "names-chief-browser", "names-chief-browser", List.of(CHIEF));
        assertThat(page(chief)).contains("value=\"names-bob\"").contains("value=\"names-carol\"")
                .contains("value=\"names-chief-browser\"");
        var saved = post(chief, bob, "names Bob By Chief");
        assertThat(saved.getStatus()).as(saved.getContentAsString()).isEqualTo(303);
        assertThat(page(chief)).contains("value=\"names Bob By Chief\"");
        String chiefToken = accessToken("names-chief-api", "names-chief-api", List.of(CHIEF), null);
        var renamed = exchange("PUT", API + "/" + bob + "/display-name", chiefToken, change("names Bob By Api"))
                .response();
        assertThat(renamed.getStatus()).as(renamed.getContentAsString()).isEqualTo(200);
        assertThat(json(renamed)).containsEntry("self", false).containsEntry("displayName", "names Bob By Api");
        assertThat(editors(chiefToken)).extracting(entry -> entry.get("displayName"))
                .contains("names Bob By Api", "names-carol", "names-chief-api");
        assertThat(exchange("PUT", API + "/" + UUID.randomUUID() + "/display-name", chiefToken, change("names Ghost"))
                .response().getStatus()).isEqualTo(404);
        assertThat(editors(bobToken)).extracting(entry -> entry.get("displayName")).containsExactly("names Bob By Api");
        assertThat(audits(bob)).containsExactly(id("names-chief-browser") + " rename", id("names-chief-api") + " rename");

        assertThat(meters.find(TELEMETRY).tags("operation", "rename-display-name", "outcome", "denied").timer())
                .isNotNull();
        assertThat(meters.find(TELEMETRY).tags("operation", "rename-display-name", "outcome", "success").timer())
                .isNotNull();
        for (var timer : meters.find(TELEMETRY).timers()) {
            assertThat(timer.getId().getTags()).extracting(io.micrometer.core.instrument.Tag::getKey)
                    .containsExactlyInAnyOrder("operation", "outcome");
        }
    }

    @Test
    void duplicateAndBlankNamesAreRejectedWithAFieldDiagnosticOnBothSurfaces() throws Exception {
        String other = accessToken("names-taken", "names-taken", List.of(editorRole(A)), null);
        assertThat(editors(other)).hasSize(1);
        var browser = browserLogin(mvc, "names-dup-browser", "names-dup-browser", List.of(editorRole(A)));
        assertThat(page(browser)).contains("value=\"names-dup-browser\"");
        UUID self = UUID.fromString(id("names-dup-browser"));
        var duplicate = post(browser, self, "names-taken");
        assertThat(duplicate.getStatus()).isEqualTo(422);
        assertThat(duplicate.getContentAsString()).contains(TAKEN)
                .contains("id=\"editor-" + self + "-displayName-problem\"").contains("value=\"names-taken\"");
        var blank = post(browser, self, "   ");
        assertThat(blank.getStatus()).isEqualTo(422);
        assertThat(blank.getContentAsString()).contains(REQUIRED);
        assertThat(identities.displayName(self)).contains("names-dup-browser");

        String token = accessToken("names-dup-api", "names-dup-api", List.of(editorRole(A)), null);
        assertThat(editors(token)).extracting(entry -> entry.get("displayName")).containsExactly("names-dup-api");
        UUID apiSelf = UUID.fromString(id("names-dup-api"));
        for (var proposal : Map.of("names-taken", "taken", " ", "required", "x".repeat(101), "length").entrySet()) {
            var rejected = exchange("PUT", API + "/" + apiSelf + "/display-name", token, change(proposal.getKey()))
                    .response();
            assertThat(rejected.getStatus()).as(proposal.getValue()).isEqualTo(422);
            assertThat(json(rejected)).containsEntry("code", "invalid");
            assertThat(json(rejected).get("issues")).as(proposal.getValue())
                    .isEqualTo(List.of(Map.of("field", "displayName", "code", proposal.getValue(),
                            "message", issueMessage(proposal.getValue()))));
        }
        assertThat(identities.displayName(apiSelf)).contains("names-dup-api");

        String chief = accessToken("names-dup-chief", "names-dup-chief", List.of(CHIEF), null);
        assertThat(exchange("PUT", API + "/" + apiSelf + "/display-name", chief, change("names-taken")).response()
                .getStatus()).isEqualTo(422);
        assertThat(identities.displayName(apiSelf)).contains("names-dup-api");
        assertThat(audits(self)).isEmpty();
        assertThat(audits(apiSelf)).isEmpty();
    }

    @Test
    void browserWritesNeedCsrfAndTheApiAcceptsOnlyBearerCredentials() throws Exception {
        var browser = browserLogin(mvc, "names-csrf", "names-csrf", List.of(editorRole(A)));
        assertThat(page(browser)).contains("value=\"names-csrf\"");
        UUID self = UUID.fromString(id("names-csrf"));
        var forged = mvc.perform(MockMvcRequestBuilders.post(PAGE + "/" + self).session(browser)
                .param("displayName", "names Forged")).andReturn().getResponse();
        assertThat(forged.getStatus()).isEqualTo(403);
        var sessionOnly = mvc.perform(request(HttpMethod.PUT, API + "/" + self + "/display-name").session(browser)
                .with(csrf()).contentType(MEDIA_TYPE).accept(MEDIA_TYPE).content(change("names Forged")))
                .andReturn().getResponse();
        assertThat(sessionOnly.getStatus()).isEqualTo(401);
        var anonymous = mvc.perform(get(PAGE)).andReturn().getResponse();
        assertThat(anonymous.getStatus()).isEqualTo(302);
        assertThat(identities.displayName(self)).contains("names-csrf");
    }

    private String page(MockHttpSession session) throws Exception {
        var response = mvc.perform(get(PAGE).session(session)).andReturn().getResponse();
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
        assertThat(response.getHeader("Cache-Control")).contains("no-store");
        return response.getContentAsString();
    }

    private MockHttpServletResponse post(MockHttpSession session, UUID editor, String displayName) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post(PAGE + "/" + editor).session(session).with(csrf())
                .param("displayName", displayName)).andReturn().getResponse();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> editors(String token) throws Exception {
        var response = exchange("GET", API, token, null).response();
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
        return (List<Map<String, Object>>) json(response).get("items");
    }

    /** The local UUID of an editor of this suite that has signed in at least once. */
    private String id(String subject) {
        return identities.resolveActive(issuer(), subject, null).orElseThrow().toString();
    }

    private static String change(String displayName) {
        return JsonWriter.standard().writeToString(Map.of("displayName", displayName));
    }

    private static String issueMessage(String code) {
        return switch (code) {
            case "taken" -> "This display name is " + TAKEN + ".";
            case "required" -> REQUIRED;
            default -> "Use at most 100 characters.";
        };
    }

    private record Exchange(MockHttpServletResponse response, jakarta.servlet.http.HttpSession session) {
    }

    private Exchange exchange(String method, String path, String token, String body) throws Exception {
        MockHttpServletRequestBuilder builder = request(HttpMethod.valueOf(method), path)
                .header("Authorization", "Bearer " + token).accept(MEDIA_TYPE);
        var contractRequest = new SimpleRequest.Builder(Request.Method.valueOf(method), path)
                .withHeader("Authorization", "Bearer " + token).withHeader("Accept", MEDIA_TYPE);
        if (body != null) {
            builder.contentType(MEDIA_TYPE).content(body);
            contractRequest.withContentType(MEDIA_TYPE).withBody(body);
        }
        var result = mvc.perform(builder).andReturn();
        var response = result.getResponse();
        var contractResponse = SimpleResponse.Builder.status(response.getStatus());
        if (response.getContentType() != null) {
            contractResponse.withContentType(response.getContentType());
        }
        if (!response.getContentAsString().isEmpty()) {
            contractResponse.withBody(response.getContentAsString());
        }
        response.getHeaderNames().forEach(name -> contractResponse.withHeader(name,
                response.getHeaders(name).toArray(String[]::new)));
        var report = validator.validateResponse(path, Request.Method.valueOf(method), contractResponse.build());
        assertThat(report.getMessages()).as("response of %s %s: %s", method, path, response.getContentAsString())
                .isEmpty();
        assertThat(validator.validateRequest(contractRequest.build()).getMessages())
                .as("request %s %s", method, path).isEmpty();
        return new Exchange(response, result.getRequest().getSession(false));
    }

    private static Map<String, Object> json(MockHttpServletResponse response) throws Exception {
        return JsonParserFactory.getJsonParser().parseMap(response.getContentAsString());
    }

    @SuppressWarnings("unchecked")
    private List<String> audits(UUID editor) {
        return transactions.execute(tx -> entities.createNativeQuery("SELECT CAST(actor_id AS varchar) || ' ' || action"
                        + " FROM torg_editorial_audit WHERE target_category = 'editor' AND target_id = :id ORDER BY id",
                String.class).setParameter("id", editor).getResultList());
    }
}
