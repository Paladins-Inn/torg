/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.admin;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import de.paladinsinn.torg.core.test.contract.OpenApiContract;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractRequest;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractResponse;
import de.paladinsinn.torg.codex.web.admin.EditorialTestSupport;
import io.micrometer.core.instrument.MeterRegistry;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.boot.json.JsonWriter;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.util.HtmlUtils;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Validates the admin API operations against the editorial OpenAPI contract. T016: authorized search before
 * paging, full source with strong revision ETags, field descriptors, {@code If-Match} semantics and
 * non-rendering, non-persisting draft validation. T026: creation with {@code Location} and ETag,
 * operation-specific descriptors, paged assignment choices and browser/API agreement on uniqueness, invalid
 * assignments and authority outcomes. T032: typed relationship descriptors and lookups that offer only eligible
 * targets, UUID membership deltas with the same checks on direct updates, and multi-record moves that change
 * nothing unless every touched record is current and in scope. T038: per-operation browser/API parity of field
 * and choice exposure, scope before paging, validation without writes, revision and audit outcomes, target-independent
 * UMA challenges, machine-readable non-interactive errors, and no editor source, credentials or subjects in reader
 * responses or operational logs, with low-cardinality operation telemetry. T058 (FR-019): member-side list and
 * perk-group deltas with the descriptors, values, choices, edit-right checks and revisions of the browser.
 */
@Sql(scripts = {"/sql/editorial-suite-api.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-catalog-seed.sql", "/sql/editorial-resource-seed.sql"}, executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = {"/sql/editorial-suite-api.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-created-cleanup.sql", "/sql/editorial-resource-cleanup.sql",
        "/sql/editorial-catalog-cleanup.sql"}, executionPhase = AFTER_TEST_CLASS)
@ExtendWith(OutputCaptureExtension.class)
@lombok.RequiredArgsConstructor(onConstructor_ = @Autowired)
class EditorialApiContractIT extends EditorialTestSupport {
    static final Path SPECIFICATION = Path.of("src", "test", "resources", "contracts", "admin-catalog.openapi.yaml").toAbsolutePath().normalize();
    private static final String SUITE = "api";
    private static final String A = SUITE + "-a";
    private static final String B = SUITE + "-b";
    private static final String SPELLS = "/api/admin/catalog/spells";
    private static OpenApiContract validator;

    private static final String TELEMETRY = "torg.codex.editorial.operations";
    private static final Pattern HIT = Pattern.compile("data-record=\"[^\"]+\">([^<]+)<");

    private final WebApplicationContext context;
    private final MeterRegistry meters;
    private final DataSource dataSource;
    private MockMvc mvc;

    /** Loads the contract and provisions the audit reviewer once; JUnit runs several {@code @BeforeAll} in no order. */
    @BeforeAll
    static void contractAndReviewer(@Autowired DataSource dataSource) throws Exception {
        validator = OpenApiContract.load(SPECIFICATION);
        assertThat(validator.problems()).isEmpty();
        try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
            statement.execute(new ClassPathResource("operations/postgresql/provision-audit-reviewer.sql")
                    .getContentAsString(StandardCharsets.UTF_8));
        }
    }

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private static UUID spell(int slot) {
        return fixtureId(SUITE, slot);
    }

    private static String chief() {
        return accessToken("api-chief", List.of(CHIEF), null);
    }

    private static String scoped(String subject, List<String> codexIds) {
        var roles = codexIds.stream().map(EditorialTestSupport::editorRole).toList();
        var permissions = codexIds.stream()
                .map(id -> permission(resourceId(SUITE, id.equals(A) ? 1 : 2), READ, WRITE)).toList();
        return accessToken(subject, roles, permissions);
    }

    private static String aOnly() {
        return scoped("api-a-only", List.of(A));
    }

    private static String aAndB() {
        return scoped("api-a-b", List.of(A, B));
    }

    /** Edit rights for A and read-only rights for B. */
    private static String readOnlyB() {
        return accessToken("api-read-only-b", List.of(editorRole(A), editorRole(B)), List.of(
                permission(resourceId(SUITE, 1), READ, WRITE), permission(resourceId(SUITE, 2), READ)));
    }

    @Test
    void searchAuthorizesBeforePagingAndReturnsNoSource() throws Exception {
        var page = exchange("GET", SPELLS, Map.of("q", "Editorial spell", "limit", "2"), chief(), null, null);
        assertThat(page.getStatus()).isEqualTo(200);
        assertThat(page.getContentType()).isEqualTo(MEDIA_TYPE);
        assertThat(names(page)).containsExactly("Editorial spell 3", "Editorial spell 4");
        assertThat(((Number) json(page).get("nextOffset")).intValue()).isEqualTo(2);
        assertThat(page.getContentAsString()).doesNotContain("Plain draft").doesNotContain("<IF:");

        var scoped = exchange("GET", SPELLS, Map.of("q", "editorial spell", "limit", "1"), aOnly(), null, null);
        assertThat(scoped.getStatus()).isEqualTo(200);
        assertThat(names(scoped)).containsExactly("Editorial spell 4");
        assertThat(json(scoped)).doesNotContainKey("nextOffset");

        var both = exchange("GET", SPELLS, Map.of("q", "editorial spell"), aAndB(), null, null);
        assertThat(names(both)).containsExactly("Editorial spell 4", "Editorial spell 5", "Editorial spell 6",
                "Editorial spell 7");
    }

    @Test
    void detailReturnsCompleteSourceWithStrongRevisionOnlyWhenEveryPublicationIsInScope() throws Exception {
        var detail = exchange("GET", SPELLS + "/" + spell(6), Map.of(), aAndB(), null, null);
        assertThat(detail.getStatus()).isEqualTo(200);
        assertThat(detail.getHeader("ETag")).matches("\"[^\"]+\"");
        assertThat(detail.getHeader("Cache-Control")).contains("no-store");
        assertThat(values(detail)).containsEntry("text",
                "Draft. <IF:" + B + ">Owned passage.</IF><IF:!" + B + ">Alternative.</IF>");
        assertThat(values(detail).get("publications")).asInstanceOf(InstanceOfAssertFactories.LIST)
                .containsExactlyInAnyOrder(A, B);

        var hidden = exchange("GET", SPELLS + "/" + spell(6), Map.of(), aOnly(), null, null);
        var missing = exchange("GET", SPELLS + "/" + UUID.randomUUID(), Map.of(), aOnly(), null, null);
        assertThat(hidden.getStatus()).isEqualTo(404);
        assertThat(hidden.getContentAsString()).isEqualTo(missing.getContentAsString()).doesNotContain("Draft");
        assertThat(exchange("GET", SPELLS + "/" + spell(7), Map.of(), aOnly(), null, null).getStatus()).isEqualTo(404);
        assertThat(exchange("GET", SPELLS + "/" + spell(4), Map.of(), aOnly(), null, null).getStatus()).isEqualTo(200);
        assertThat(exchange("GET", SPELLS + "/" + spell(8), Map.of(), chief(), null, null).getStatus()).isEqualTo(200);
    }

    @Test
    @SuppressWarnings("unchecked")
    void fieldDescriptorsExposeTheEditableSpellShape() throws Exception {
        var fields = exchange("GET", SPELLS + "/fields", Map.of("record", spell(4).toString()), aOnly(), null, null);
        assertThat(fields.getStatus()).isEqualTo(200);
        Map<String, Map<String, Object>> byKey = new LinkedHashMap<>();
        JsonParserFactory.getJsonParser().parseList(fields.getContentAsString())
                .forEach(field -> byKey.put((String) ((Map<?, ?>) field).get("key"), (Map<String, Object>) field));
        assertThat(byKey).containsKeys("name", "publications", "text", "castingTime", "dn", "requiredSkills");
        assertThat(byKey.get("text")).containsEntry("kind", "markdown").containsEntry("mutable", true);
        assertThat(byKey.get("name")).containsEntry("mutable", true);
        assertThat(exchange("GET", SPELLS + "/fields", Map.of("record", spell(6).toString()), aOnly(), null, null)
                .getStatus()).isEqualTo(404);
    }

    @Test
    void updateRequiresTheCurrentStrongRevision() throws Exception {
        String path = SPELLS + "/" + spell(5);
        String change = "{\"values\":{\"castingTime\":\"1 round\"}}";
        var read = exchange("GET", path, Map.of(), aAndB(), null, null);
        String etag = read.getHeader("ETag");

        assertThat(exchange("PATCH", path, Map.of(), aAndB(), change, null).getStatus()).isEqualTo(428);
        assertThat(exchange("PATCH", path, Map.of(), aAndB(), change, "\"999\"").getStatus()).isEqualTo(412);
        assertThat(exchange("PATCH", path, Map.of(), aAndB(), change, "*").getStatus()).isEqualTo(412);
        assertThat(exchange("PATCH", path, Map.of(), aAndB(), change, "W/" + etag).getStatus()).isEqualTo(412);

        var updated = exchange("PATCH", path, Map.of(), aAndB(), change, etag);
        assertThat(updated.getStatus()).isEqualTo(200);
        assertThat(updated.getHeader("ETag")).isNotEqualTo(etag).matches("\"[^\"]+\"");
        assertThat(values(updated)).containsEntry("castingTime", "1 round").containsEntry("text", "Plain draft.");

        var stale = exchange("PATCH", path, Map.of(), aAndB(), "{\"values\":{\"castingTime\":\"2 rounds\"}}", etag);
        assertThat(stale.getStatus()).isEqualTo(412);
        assertThat(values(exchange("GET", path, Map.of(), aAndB(), null, null))).containsEntry("castingTime", "1 round");

        var invalid = exchange("PATCH", path, Map.of(), aAndB(), "{\"values\":{\"unknown\":\"x\",\"publications\":[]}}",
                updated.getHeader("ETag"));
        assertThat(invalid.getStatus()).isEqualTo(422);
        assertThat(invalid.getContentAsString()).contains("\"unknown\"").contains("\"publications\"");
        assertThat(exchange("PATCH", SPELLS + "/" + spell(6), Map.of(), aOnly(), change, etag).getStatus()).isEqualTo(404);
    }

    @Test
    void draftValidationAcceptsWithoutRenderingOrPersistingAndRejectsSafely() throws Exception {
        String path = SPELLS + "/" + spell(4);
        var before = exchange("GET", path, Map.of(), aOnly(), null, null);
        String drafts = SPELLS + "/drafts";

        var valid = exchange("POST", drafts, Map.of(), aOnly(), draft(spell(4), "## Heading\n\n**Bold** <IF:" + A
                + ">Owner text.</IF>"), null);
        assertThat(valid.getStatus()).isEqualTo(200);
        assertThat(valid.getContentAsString()).isEqualTo("{\"valid\":true}");

        String secret = "Confidential draft words";
        var malformed = exchange("POST", drafts, Map.of(), aOnly(), draft(spell(4), secret + " <IF:" + A + ">open"), null);
        assertThat(malformed.getStatus()).isEqualTo(422);
        assertThat(malformed.getContentAsString()).contains("\"text\"").doesNotContain(secret).doesNotContain("<");

        var unknown = exchange("POST", drafts, Map.of(), aOnly(), draft(spell(4), "<IF:api-unknown>x</IF>"), null);
        assertThat(unknown.getStatus()).isEqualTo(422);
        var unresolved = exchange("POST", drafts, Map.of(), aOnly(), draft(spell(4), "See <spell:no-such-spell>."), null);
        assertThat(unresolved.getStatus()).isEqualTo(422);
        var linked = exchange("POST", drafts, Map.of(), aOnly(), draft(spell(4), "See <spell:editorial-spell-7>."), null);
        assertThat(linked.getStatus()).isEqualTo(200);

        var foreign = exchange("POST", drafts, Map.of(), aOnly(), draft(spell(4), "<IF:" + B + ">x</IF>"), null);
        assertThat(foreign.getStatus()).isEqualTo(403);
        assertThat(exchange("POST", drafts, Map.of(), aOnly(), draft(spell(6), "x"), null).getStatus()).isEqualTo(404);

        var scenario = exchange("POST", drafts, Map.of(), aOnly(),
                "{\"record\":\"" + spell(4) + "\",\"change\":{\"values\":{\"text\":\"x\"}},\"scenario\":[\"" + B + "\"]}",
                null);
        assertThat(scenario.getStatus()).isEqualTo(422);

        var after = exchange("GET", path, Map.of(), aOnly(), null, null);
        assertThat(after.getHeader("ETag")).isEqualTo(before.getHeader("ETag"));
        assertThat(after.getContentAsString()).isEqualTo(before.getContentAsString());
    }

    @Test
    void responsesUseOnlyTheNegotiatedVendorMediaType() throws Exception {
        var json = mvc.perform(request(HttpMethod.GET, SPELLS)
                .header("Authorization", "Bearer " + chief()).accept("application/json")).andReturn().getResponse();
        assertThat(json.getStatus()).isEqualTo(406);
        var vendor = exchange("GET", SPELLS, Map.of(), chief(), null, null);
        assertThat(vendor.getContentType()).isEqualTo(MEDIA_TYPE);
    }

    @Test
    void creationReturnsLocationAndStrongRevision() throws Exception {
        var created = exchange("POST", SPELLS, Map.of(), aOnly(),
                "{\"values\":{\"name\":\"api Created spell\",\"publications\":[\"" + A + "\"],\"text\":\"Created.\","
                        + "\"dn\":{\"level\":\"hard\",\"text\":\"Mind\"},\"requiredSkills\":[{\"skill\":\"alteration\","
                        + "\"value\":2}]}}", null);
        assertThat(created.getStatus()).as(created.getContentAsString()).isEqualTo(201);
        assertThat(created.getHeader("ETag")).isEqualTo("\"0\"");
        assertThat(created.getHeader("Cache-Control")).contains("no-store");
        String location = created.getHeader("Location");
        @SuppressWarnings("unchecked")
        String id = (String) ((Map<String, Object>) json(created).get("record")).get("id");
        assertThat(location).isEqualTo(SPELLS + "/" + id);
        var read = exchange("GET", location, Map.of(), aOnly(), null, null);
        assertThat(read.getStatus()).isEqualTo(200);
        assertThat(read.getHeader("ETag")).isEqualTo("\"0\"");
        assertThat(values(read)).containsEntry("name", "api Created spell").containsEntry("text", "Created.")
                .containsEntry("publications", List.of(A));
        assertThat(values(read).get("dn")).isEqualTo(Map.of("level", "hard", "text", "Mind"));

        var updated = exchange("PATCH", location, Map.of(), aOnly(), "{\"values\":{\"name\":\"api Renamed spell\"}}",
                "\"0\"");
        assertThat(updated.getStatus()).isEqualTo(200);
        assertThat(updated.getHeader("ETag")).isEqualTo("\"1\"");
    }

    @Test
    @SuppressWarnings("unchecked")
    void fieldDescriptorsDependOnOperationAndAuthority() throws Exception {
        var create = fields("/api/admin/catalog/publications/fields", Map.of(), chief());
        assertThat(create.get("codexId")).containsEntry("mutable", true).containsEntry("required", true);
        assertThat(create.get("primaryProductId")).containsEntry("mutable", true).containsEntry("kind", "integer");
        assertThat(create.get("productIds")).containsEntry("repeated", true);

        var scopedUpdate = fields("/api/admin/catalog/publications/fields",
                Map.of("record", fixtureId(SUITE, 1).toString()), aOnly());
        assertThat(scopedUpdate.get("codexId")).containsEntry("mutable", false);
        assertThat(scopedUpdate.get("primaryProductId")).containsEntry("mutable", false);
        assertThat(scopedUpdate.get("name")).containsEntry("mutable", true);
        var chiefUpdate = fields("/api/admin/catalog/publications/fields",
                Map.of("record", fixtureId(SUITE, 1).toString()), chief());
        assertThat(chiefUpdate.get("codexId")).containsEntry("mutable", false);
        assertThat(chiefUpdate.get("primaryProductId")).containsEntry("mutable", true);
        assertThat(exchange("GET", "/api/admin/catalog/publications/fields", Map.of(), aOnly(), null, null).getStatus())
                .isEqualTo(403);

        var spellCreate = fields(SPELLS + "/fields", Map.of(), aOnly());
        assertThat(spellCreate.get("publications")).containsEntry("mutable", true).containsEntry("required", true)
                .containsEntry("targetArea", "publications").containsEntry("repeated", true);
        var cosmCreate = fields("/api/admin/catalog/cosms/fields", Map.of(), chief());
        assertThat(cosmCreate.get("slug")).containsEntry("mutable", true);
        assertThat((List<Map<String, Object>>) cosmCreate.get("axioms").get("children")).extracting(c -> c.get("key"))
                .containsExactly("axiom", "value");
        var threat = fields("/api/admin/catalog/threats/fields", Map.of(), chief());
        assertThat(threat.get("specialAbilities")).containsEntry("kind", "record").containsEntry("repeated", true);
        assertThat(threat.get("equipment")).containsEntry("kind", "text").containsEntry("repeated", true);
        assertThat(fields("/api/admin/catalog/spell-lists/fields", Map.of(), chief()).get("unlockingPerks"))
                .containsEntry("mutable", true).containsEntry("relationship", true);
    }

    @Test
    @SuppressWarnings("unchecked")
    void relationshipLookupsOfferOnlyEligibleTypedTargets() throws Exception {
        String lists = "/api/admin/catalog/spell-lists";
        var listFields = fields(lists + "/fields", Map.of("record", fixtureId(SUITE, 11).toString()), aOnly());
        assertThat(listFields.get("spells")).containsEntry("kind", "reference").containsEntry("repeated", true)
                .containsEntry("mutable", true).containsEntry("relationship", true).containsEntry("targetArea", "spells");
        assertThat(listFields.get("unlockingPerks")).containsEntry("targetArea", "perks");
        assertThat(listFields.get("name")).containsEntry("relationship", false);
        assertThat(fields("/api/admin/catalog/groups/fields", Map.of(), chief()).get("perks"))
                .containsEntry("relationship", true).containsEntry("targetArea", "perks");
        assertThat(fields("/api/admin/catalog/miracle-lists/fields", Map.of(), chief()).get("miracles"))
                .containsEntry("targetArea", "miracles");
        assertThat(fields("/api/admin/catalog/power-lists/fields", Map.of(), chief()).get("powers"))
                .containsEntry("targetArea", "powers");

        UUID list = createdId(exchange("POST", lists, Map.of(), chief(), "{\"values\":{\"name\":\"api Lookup list\","
                + "\"publications\":[\"" + A + "\"]}," + delta("spells", List.of(spell(4)), List.of()).substring(1), null));
        var record = values(exchange("GET", lists + "/" + list, Map.of(), chief(), null, null));
        assertThat((List<Map<String, Object>>) record.get("spells")).containsExactly(
                Map.of("id", spell(4).toString(), "name", "Editorial spell 4", "editable", true));

        Map<String, String> spells = Map.of("purpose", "relationship", "field", "spells", "record", list.toString(),
                "q", "Editorial spell");
        var both = exchange("GET", lists + "/choices", spells, aAndB(), null, null);
        assertThat(both.getStatus()).isEqualTo(200);
        assertThat(names(both)).containsExactly("Editorial spell 5", "Editorial spell 6", "Editorial spell 7");
        assertThat((List<Map<String, Object>>) json(both).get("items")).extracting(item -> item.get("area"))
                .containsOnly("spells");
        assertThat(names(exchange("GET", lists + "/choices", spells, aOnly(), null, null))).isEmpty();
        var paged = exchange("GET", lists + "/choices", Map.of("purpose", "relationship", "field", "spells",
                "q", "Editorial spell", "limit", "2", "offset", "1"), chief(), null, null);
        assertThat(names(paged)).containsExactly("Editorial spell 4", "Editorial spell 5");
        assertThat(((Number) json(paged).get("nextOffset")).intValue()).isEqualTo(3);
        assertThat(names(exchange("GET", lists + "/choices", Map.of("purpose", "relationship", "field", "unlockingPerks",
                "record", fixtureId(SUITE, 11).toString(), "q", "Editorial perk"), aOnly(), null, null)))
                .containsExactly("Editorial perk");

        String groups = "/api/admin/catalog/groups";
        String perks = "/api/admin/catalog/perks";
        createdId(exchange("POST", perks, Map.of(), chief(),
                "{\"values\":{\"name\":\"api Lookup perk\",\"publications\":[\"" + A + "\"]}}", null));
        UUID grouped = createdId(exchange("POST", perks, Map.of(), chief(),
                "{\"values\":{\"name\":\"api Lookup member\",\"publications\":[\"" + A + "\"]}}", null));
        UUID elsewhere = createdId(exchange("POST", perks, Map.of(), chief(),
                "{\"values\":{\"name\":\"api Lookup elsewhere\",\"publications\":[\"" + A + "\"]}}", null));
        UUID group = createdId(exchange("POST", groups, Map.of(), chief(), "{\"values\":{\"name\":\"api Lookup group\","
                + "\"publications\":[\"" + A + "\"]}," + delta("perks", List.of(grouped), List.of()).substring(1), null));
        createdId(exchange("POST", groups, Map.of(), chief(), "{\"values\":{\"name\":\"api Lookup B group\","
                + "\"publications\":[\"" + B + "\"]}," + delta("perks", List.of(elsewhere), List.of()).substring(1), null));
        Map<String, String> candidates = Map.of("purpose", "relationship", "field", "perks", "record", group.toString(),
                "q", "api Lookup");
        assertThat(names(exchange("GET", groups + "/choices", candidates, aOnly(), null, null)))
                .containsExactly("api Lookup perk");
        assertThat(names(exchange("GET", groups + "/choices", candidates, aAndB(), null, null)))
                .containsExactly("api Lookup elsewhere", "api Lookup perk");
        assertThat(exchange("GET", lists + "/choices", Map.of("purpose", "relationship", "field", "perks"), chief(),
                null, null).getStatus()).isEqualTo(422);
        assertThat(exchange("GET", lists + "/choices", Map.of("purpose", "relationship", "field", "spells",
                "record", fixtureId(SUITE, 13).toString()), chief(), null, null).getStatus()).isEqualTo(404);
        assertThat(exchange("GET", lists + "/choices", Map.of("purpose", "relationship", "field", "spells",
                "record", list.toString()), aAndB(), null, null).getContentAsString()).doesNotContain("Plain draft")
                .doesNotContain("<IF:");
    }

    @Test
    @SuppressWarnings("unchecked")
    void memberSideListsAndPerkGroupsChangeWithTheRulesOfTheBrowser() throws Exception {
        String lists = "/api/admin/catalog/spell-lists";
        UUID member = createdId(exchange("POST", SPELLS, Map.of(), chief(),
                "{\"values\":{\"name\":\"api Member spell\",\"publications\":[\"" + A + "\"]}}", null));
        UUID listA = createdId(exchange("POST", lists, Map.of(), chief(), "{\"values\":{\"name\":\"api Member list a\","
                + "\"publications\":[\"" + A + "\"]}," + delta("spells", List.of(member), List.of()).substring(1), null));
        UUID listA2 = createdId(exchange("POST", lists, Map.of(), chief(),
                "{\"values\":{\"name\":\"api Member list a2\",\"publications\":[\"" + A + "\"]}}", null));
        UUID listB = createdId(exchange("POST", lists, Map.of(), chief(), "{\"values\":{\"name\":\"api Member list b\","
                + "\"publications\":[\"" + B + "\"]}," + delta("spells", List.of(member), List.of()).substring(1), null));
        String path = SPELLS + "/" + member;

        assertThat(fields(SPELLS + "/fields", Map.of("record", member.toString()), aOnly()).get("lists"))
                .containsEntry("kind", "reference").containsEntry("repeated", true).containsEntry("mutable", true)
                .containsEntry("relationship", true).containsEntry("targetArea", "spell-lists");
        assertThat(fields("/api/admin/catalog/perks/fields", Map.of(), chief()).get("group"))
                .containsEntry("kind", "reference").containsEntry("repeated", false).containsEntry("mutable", true)
                .containsEntry("relationship", true).containsEntry("targetArea", "groups");
        var scoped = exchange("GET", path, Map.of(), aOnly(), null, null);
        assertThat((List<Map<String, Object>>) values(scoped).get("lists")).containsExactly(
                Map.of("id", listA.toString(), "name", "api Member list a", "editable", true));
        assertThat(scoped.getContentAsString()).doesNotContain(listB.toString()).doesNotContain("api Member list b");
        assertThat((List<Map<String, Object>>) values(exchange("GET", path, Map.of(), readOnlyB(), null, null))
                .get("lists")).containsExactly(Map.of("id", listA.toString(), "name", "api Member list a", "editable", true),
                Map.of("id", listB.toString(), "name", "api Member list b", "editable", false));
        Map<String, String> choices = Map.of("purpose", "relationship", "field", "lists", "record", member.toString(),
                "q", "api Member list");
        assertThat(names(exchange("GET", SPELLS + "/choices", choices, aOnly(), null, null)))
                .containsExactly("api Member list a2");
        assertThat(names(exchange("GET", SPELLS + "/choices", choices, readOnlyB(), null, null)))
                .containsExactly("api Member list a2");

        var session = browserLogin(mvc, "api-member-lists", List.of(editorRole(A)));
        grantBrowserPermissions(resourceId(SUITE, 1));
        String html = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                "/admin/catalog/spells/" + member).session(session)).andReturn().getResponse().getContentAsString();
        assertThat(html).contains("<option value=\"" + listA + "\" selected>").doesNotContain(listB.toString());
        String found = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                        "/admin/catalog/spells/options/lists").session(session)
                .param("record", member.toString()).param("q", "api Member list"))
                .andReturn().getResponse().getContentAsString();
        assertThat(found).contains("<option value=\"" + listA2 + "\">").doesNotContain("<option value=\"" + listA + "\">")
                .doesNotContain(listB.toString());

        List<String> paths = List.of(path, lists + "/" + listA, lists + "/" + listA2, lists + "/" + listB);
        List<String> etags = etags(paths);
        var hidden = exchange("PATCH", path, Map.of(), readOnlyB(), delta("lists", List.of(), List.of(listB)),
                etags.getFirst());
        assertThat(hidden.getStatus()).isEqualTo(422);
        assertThat(hidden.getContentAsString()).contains("\"unavailable\"");
        assertThat(etags(paths)).isEqualTo(etags);

        var changed = exchange("PATCH", path, Map.of(), aOnly(), delta("lists", List.of(listA2), List.of(listA)),
                etags.getFirst());
        assertThat(changed.getStatus()).as(changed.getContentAsString()).isEqualTo(200);
        assertThat((List<Map<String, Object>>) values(changed).get("lists")).extracting(item -> item.get("id"))
                .containsExactly(listA2.toString());
        List<String> advanced = etags(paths);
        for (int i = 0; i < 3; i++) {
            assertThat(revision(advanced.get(i))).as(paths.get(i)).isEqualTo(revision(etags.get(i)) + 1);
        }
        assertThat(advanced.get(3)).isEqualTo(etags.get(3));
        assertThat((List<Map<String, Object>>) values(exchange("GET", paths.get(1), Map.of(), chief(), null, null))
                .get("spells")).isEmpty();
        assertThat((List<Map<String, Object>>) values(exchange("GET", paths.get(3), Map.of(), chief(), null, null))
                .get("spells")).extracting(item -> item.get("id")).containsExactly(member.toString());
        assertThat(exchange("PATCH", path, Map.of(), aOnly(), "{\"values\":{\"lists\":[\"" + listA + "\"]}}",
                advanced.getFirst()).getStatus()).isEqualTo(422);

        String groups = "/api/admin/catalog/groups";
        String perks = "/api/admin/catalog/perks";
        UUID perk = createdId(exchange("POST", perks, Map.of(), chief(),
                "{\"values\":{\"name\":\"api Member perk\",\"publications\":[\"" + A + "\"]}}", null));
        List<UUID> targets = new ArrayList<>();
        for (String name : List.of("a", "a2", "a3")) {
            targets.add(createdId(exchange("POST", groups, Map.of(), chief(), "{\"values\":{\"name\":\"api Member group "
                    + name + "\",\"publications\":[\"" + A + "\"]}}", null)));
        }
        var grouped = exchange("PATCH", perks + "/" + perk, Map.of(), aOnly(), delta("group", List.of(targets.get(0)),
                List.of()), "\"0\"");
        assertThat(grouped.getStatus()).as(grouped.getContentAsString()).isEqualTo(200);
        assertThat((List<Map<String, Object>>) values(grouped).get("group")).containsExactly(
                Map.of("id", targets.get(0).toString(), "name", "api Member group a", "editable", true));
        var two = exchange("PATCH", perks + "/" + perk, Map.of(), aOnly(), delta("group",
                List.of(targets.get(1), targets.get(2)), List.of()), grouped.getHeader("ETag"));
        assertThat(two.getStatus()).isEqualTo(422);
        assertThat(two.getContentAsString()).contains("\"single\"");
        var moved = exchange("PATCH", perks + "/" + perk, Map.of(), aOnly(), delta("group", List.of(targets.get(1)),
                List.of()), grouped.getHeader("ETag"));
        assertThat(moved.getStatus()).as(moved.getContentAsString()).isEqualTo(200);
        assertThat((List<Map<String, Object>>) values(exchange("GET", groups + "/" + targets.get(0), Map.of(), chief(),
                null, null)).get("perks")).isEmpty();
        assertThat((List<Map<String, Object>>) values(exchange("GET", groups + "/" + targets.get(1), Map.of(), chief(),
                null, null)).get("perks")).extracting(item -> item.get("id")).containsExactly(perk.toString());
        assertThat(exchange("PATCH", perks + "/" + perk, Map.of(), aOnly(), "{\"values\":{\"group\":\"x\"}}",
                moved.getHeader("ETag")).getStatus()).isEqualTo(422);
    }

    @Test
    @SuppressWarnings("unchecked")
    void relationshipDeltasEnforceTheLookupRulesOnDirectUpdates() throws Exception {
        String list = "/api/admin/catalog/spell-lists/" + fixtureId(SUITE, 11);
        var before = exchange("GET", list, Map.of(), aOnly(), null, null);
        String etag = before.getHeader("ETag");

        var outOfScope = exchange("PATCH", list, Map.of(), aOnly(), delta("spells", List.of(spell(6)), List.of()), etag);
        var missing = exchange("PATCH", list, Map.of(), aOnly(), delta("spells", List.of(UUID.randomUUID()), List.of()),
                etag);
        var wrongCategory = exchange("PATCH", list, Map.of(), aOnly(),
                delta("spells", List.of(fixtureId(SUITE, 12)), List.of()), etag);
        for (var rejected : List.of(outOfScope, missing, wrongCategory)) {
            assertThat(rejected.getStatus()).isEqualTo(422);
            assertThat(rejected.getContentAsString()).doesNotContain("Editorial spell 6").doesNotContain("miracle")
                    .doesNotContain("Draft");
        }
        assertThat(json(outOfScope).get("issues")).isEqualTo(json(missing).get("issues"))
                .isEqualTo(json(wrongCategory).get("issues"));
        assertThat(exchange("PATCH", list, Map.of(), aOnly(), delta("spells", List.of(spell(4)), List.of()), etag)
                .getContentAsString()).contains("\"duplicate\"");
        assertThat(exchange("PATCH", list, Map.of(), aAndB(), delta("spells", List.of(), List.of(spell(7))), etag)
                .getContentAsString()).contains("\"not-member\"");
        assertThat(exchange("PATCH", list, Map.of(), aOnly(), delta("members", List.of(spell(7)), List.of()), etag)
                .getStatus()).isEqualTo(422);
        assertThat(exchange("PATCH", list, Map.of(), aOnly(), "{\"values\":{\"spells\":[\"" + spell(7) + "\"]}}", etag)
                .getStatus()).isEqualTo(422);
        assertThat(exchange("PATCH", list, Map.of(), aOnly(), "{\"relationships\":{\"spells\":{\"add\":[\"" + spell(4)
                + "\",\"" + spell(4) + "\"]}}}", etag).getStatus()).isEqualTo(422);
        assertThat(exchange("POST", "/api/admin/catalog/spell-lists/drafts", Map.of(), aOnly(), "{\"record\":\""
                + fixtureId(SUITE, 11) + "\",\"change\":" + delta("spells", List.of(spell(6)), List.of()) + "}", null)
                .getStatus()).isEqualTo(422);
        var after = exchange("GET", list, Map.of(), aOnly(), null, null);
        assertThat(after.getHeader("ETag")).isEqualTo(etag);
        assertThat(after.getContentAsString()).isEqualTo(before.getContentAsString());

        var added = exchange("PATCH", list, Map.of(), aAndB(), delta("spells", List.of(spell(5)), List.of()),
                exchange("GET", list, Map.of(), aAndB(), null, null).getHeader("ETag"));
        assertThat(added.getStatus()).isEqualTo(200);
        assertThat((List<Map<String, Object>>) values(added).get("spells")).extracting(item -> item.get("id"))
                .containsExactly(spell(4).toString(), spell(5).toString());

        var scoped = exchange("GET", list, Map.of(), aOnly(), null, null);
        assertThat((List<Map<String, Object>>) values(scoped).get("spells")).extracting(item -> item.get("id"))
                .containsExactly(spell(4).toString());
        assertThat(scoped.getContentAsString()).doesNotContain(spell(5).toString()).doesNotContain("Editorial spell 5");
        var unrelated = exchange("PATCH", list, Map.of(), aOnly(), "{\"values\":{\"notes\":\"Edited.\"}}",
                scoped.getHeader("ETag"));
        assertThat(unrelated.getStatus()).isEqualTo(200);
        assertThat((List<Map<String, Object>>) values(exchange("GET", list, Map.of(), chief(), null, null)).get("spells"))
                .extracting(item -> item.get("id")).containsExactly(spell(4).toString(), spell(5).toString());
    }

    @Test
    @SuppressWarnings("unchecked")
    void aMultiRecordConflictAdvancesNoRevisionAndAppliesNoPartialMembership() throws Exception {
        String groups = "/api/admin/catalog/groups";
        String perks = "/api/admin/catalog/perks";
        UUID target = createdId(exchange("POST", groups, Map.of(), chief(),
                "{\"values\":{\"name\":\"api Target group\",\"publications\":[\"" + A + "\"]}}", null));
        UUID hidden = createdId(exchange("POST", groups, Map.of(), chief(),
                "{\"values\":{\"name\":\"api B group\",\"publications\":[\"" + B + "\"]}}", null));
        UUID moved = createdId(exchange("POST", perks, Map.of(), chief(),
                "{\"values\":{\"name\":\"api Moved perk\",\"publications\":[\"" + A + "\"]}}", null));
        assertThat(exchange("PATCH", groups + "/" + hidden, Map.of(), chief(), delta("perks", List.of(moved), List.of()),
                "\"0\"").getStatus()).isEqualTo(200);
        UUID member = fixtureId(SUITE, 10);
        UUID source = fixtureId(SUITE, 9);
        List<String> paths = List.of(groups + "/" + target, groups + "/" + hidden, groups + "/" + source,
                perks + "/" + moved, perks + "/" + member);
        List<String> etags = etags(paths);

        String move = delta("perks", List.of(member, moved), List.of());
        var partial = exchange("PATCH", paths.getFirst(), Map.of(), aOnly(), move, etags.getFirst());
        assertThat(partial.getStatus()).isEqualTo(422);
        assertThat(partial.getContentAsString()).doesNotContain("api B group");
        assertThat(etags(paths)).isEqualTo(etags);

        var renamed = exchange("PATCH", paths.getFirst(), Map.of(), chief(), "{\"values\":{\"text\":\"Target.\"}}",
                etags.getFirst());
        assertThat(renamed.getStatus()).isEqualTo(200);
        assertThat(exchange("PATCH", paths.getFirst(), Map.of(), chief(), move, etags.getFirst()).getStatus())
                .isEqualTo(412);
        assertThat(etags(paths).subList(1, paths.size())).isEqualTo(etags.subList(1, etags.size()));
        assertThat((List<Map<String, Object>>) values(exchange("GET", paths.get(2), Map.of(), chief(), null, null))
                .get("perks")).extracting(item -> item.get("id")).contains(member.toString());

        var both = exchange("PATCH", paths.getFirst(), Map.of(), aAndB(), move, renamed.getHeader("ETag"));
        assertThat(both.getStatus()).as(both.getContentAsString()).isEqualTo(200);
        assertThat((List<Map<String, Object>>) values(both).get("perks")).extracting(item -> item.get("id"))
                .containsExactlyInAnyOrder(member.toString(), moved.toString());
        List<String> advanced = etags(paths);
        for (int i = 1; i < paths.size(); i++) {
            assertThat(revision(advanced.get(i))).as(paths.get(i)).isEqualTo(revision(etags.get(i)) + 1);
        }
        assertThat((List<Map<String, Object>>) values(exchange("GET", paths.get(1), Map.of(), chief(), null, null))
                .get("perks")).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void fieldsChoicesAndScopeBeforePagingAreExposedAlikeOnBothSurfaces() throws Exception {
        var session = browserLogin(mvc, "api-parity-fields", List.of(editorRole(A)));
        grantBrowserPermissions(resourceId(SUITE, 1));
        var page = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/admin/catalog/spells/" + spell(4)).session(session)).andReturn().getResponse();
        assertThat(page.getStatus()).isEqualTo(200);
        assertThat(page.getHeader("Cache-Control")).contains("no-store");
        String html = page.getContentAsString();
        var fields = fields(SPELLS + "/fields", Map.of("record", spell(4).toString()), aOnly());
        fields.forEach((key, field) -> assertThat(html.contains(Boolean.TRUE.equals(field.get("relationship"))
                ? "name=\"relationships." + key + ".q\"" : "name=\"values." + key))
                .as("browser control of %s", key).isEqualTo(Boolean.TRUE.equals(field.get("mutable"))));

        var choices = (List<Map<String, Object>>) json(exchange("GET", SPELLS + "/choices",
                Map.of("purpose", "assignment", "record", spell(4).toString()), aOnly(), null, null)).get("items");
        assertThat(choices).extracting(choice -> choice.get("markupKey")).containsExactly(A);
        assertThat(html).contains("name=\"values.publications\"").contains("<option value=\"" + A + "\" selected>")
                .doesNotContain("value=\"" + B + "\"");

        var api = exchange("GET", SPELLS, Map.of("q", "Editorial spell", "limit", "1"), aOnly(), null, null);
        assertThat(json(api)).doesNotContainKey("nextOffset");
        assertThat(browserNames(session, "Editorial spell")).containsExactlyElementsOf(names(api))
                .containsExactly("Editorial spell 4");
        var bothSession = browserLogin(mvc, "api-parity-fields-b", List.of(editorRole(A), editorRole(B)));
        grantBrowserPermissions(resourceId(SUITE, 1), resourceId(SUITE, 2));
        assertThat(browserNames(bothSession, "Editorial spell"))
                .containsExactlyElementsOf(names(exchange("GET", SPELLS, Map.of("q", "Editorial spell"), aAndB(), null,
                        null)));
    }

    @Test
    void validationAndPreviewShareOutcomesAndNeverWrite() throws Exception {
        var session = browserLogin(mvc, "api-parity-drafts", List.of(editorRole(A)));
        grantBrowserPermissions(resourceId(SUITE, 1));
        String path = SPELLS + "/" + spell(4);
        String etag = exchange("GET", path, Map.of(), chief(), null, null).getHeader("ETag");
        int audits = reviewerAudit(spell(4)).size();

        String valid = "## Heading\n\n**Bold** <IF:" + A + ">Owner text.</IF>";
        assertThat(exchange("POST", SPELLS + "/drafts", Map.of(), aOnly(), draft(spell(4), valid), null)
                .getContentAsString()).isEqualTo("{\"valid\":true}");
        var accepted = preview(session, 4, valid);
        assertThat(accepted.getStatus()).isEqualTo(200);
        assertThat(accepted.getContentAsString()).contains("Simulated reader").doesNotContain("cannot be previewed");

        String secret = "Parity validation words";
        var malformed = exchange("POST", SPELLS + "/drafts", Map.of(), aOnly(),
                draft(spell(4), secret + " <IF:" + A + ">open"), null);
        assertThat(malformed.getStatus()).isEqualTo(422);
        @SuppressWarnings("unchecked")
        var issue = ((List<Map<String, Object>>) json(malformed).get("issues")).getFirst();
        String rejected = HtmlUtils.htmlUnescape(preview(session, 4, secret + " <IF:" + A + ">open")
                .getContentAsString());
        assertThat(rejected).contains("cannot be previewed").contains(issue.get("field") + ": " + issue.get("message"))
                .doesNotContain(secret);

        var foreign = exchange("POST", SPELLS + "/drafts", Map.of(), aOnly(), draft(spell(4), "<IF:" + B + ">x</IF>"),
                null);
        assertThat(foreign.getStatus()).isEqualTo(403);
        assertThat(preview(session, 4, "<IF:" + B + ">" + secret + "</IF>").getContentAsString())
                .contains("cannot be previewed").doesNotContain(secret);
        for (String browserOnly : List.of("scenario", "preview", "owned")) {
            assertThat(exchange("POST", SPELLS + "/drafts", Map.of(), aOnly(), "{\"record\":\"" + spell(4)
                    + "\",\"change\":{\"values\":{\"text\":\"x\"}},\"" + browserOnly + "\":[\"" + A + "\"]}", null)
                    .getStatus()).as(browserOnly).isEqualTo(422);
        }
        assertThat(exchange("GET", path, Map.of(), chief(), null, null).getHeader("ETag")).isEqualTo(etag);
        assertThat(reviewerAudit(spell(4))).hasSize(audits);
    }

    @Test
    void revisionsAndAuditAdvanceAlikeOnBothSurfaces() throws Exception {
        var session = browserLogin(mvc, "api-parity-saves", List.of(editorRole(A)));
        grantBrowserPermissions(resourceId(SUITE, 1));
        String path = SPELLS + "/" + spell(4);
        String etag = exchange("GET", path, Map.of(), aOnly(), null, null).getHeader("ETag");
        int audits = reviewerAudit(spell(4)).size();

        var saved = exchange("PATCH", path, Map.of(), aOnly(), "{\"values\":{\"castingTime\":\"api round\"}}", etag);
        assertThat(saved.getStatus()).isEqualTo(200);
        assertThat(revision(saved.getHeader("ETag"))).isEqualTo(revision(etag) + 1);
        assertThat(reviewerAudit(spell(4))).hasSize(audits + 1).last().satisfies(row -> assertThat(row)
                .containsEntry("action", "update").containsEntry("resulting_revision", revision(etag) + 1));

        String stale = String.valueOf(revision(etag));
        assertThat(exchange("PATCH", path, Map.of(), aOnly(), "{\"values\":{\"castingTime\":\"stale\"}}", etag)
                .getStatus()).isEqualTo(412);
        assertThat(browserSave(session, 4, stale, "browser stale").getStatus()).isEqualTo(412);
        assertThat(reviewerAudit(spell(4))).hasSize(audits + 1);

        var page = browserSave(session, 4, String.valueOf(revision(etag) + 1), "browser round");
        assertThat(page.getStatus()).isEqualTo(303);
        var reopened = exchange("GET", path, Map.of(), aOnly(), null, null);
        assertThat(revision(reopened.getHeader("ETag"))).isEqualTo(revision(etag) + 2);
        assertThat(values(reopened)).containsEntry("castingTime", "browser round");
        assertThat(reviewerAudit(spell(4))).hasSize(audits + 2).last().satisfies(row -> assertThat(row)
                .containsEntry("action", "update").containsEntry("resulting_revision", revision(etag) + 2));
        assertThat(exchange("PATCH", path, Map.of(), aOnly(), "{\"values\":{\"castingTime\":\"x\"}}", null)
                .getStatus()).isEqualTo(428);
    }

    @Test
    void umaChallengesAreTargetIndependentAndRptsKeepHiddenRecordsHidden() throws Exception {
        String plain = accessToken("api-plain-a", List.of(editorRole(A)), null);
        String read = "[{\"resource_id\":\"" + resourceId(SUITE, 1) + "\",\"resource_scopes\":[\"publication:read\"]}]";
        String write = read.replace("publication:read", "publication:write");
        String missing = SPELLS + "/" + UUID.randomUUID();
        List<MockHttpServletResponse> challenges = new ArrayList<>();
        List<String> requested = new ArrayList<>();
        for (String[] call : List.of(new String[] {"GET", SPELLS + "/" + spell(6), read},
                new String[] {"GET", missing, read}, new String[] {"GET", SPELLS + "/" + spell(4), read},
                new String[] {"PATCH", SPELLS + "/" + spell(6), write}, new String[] {"PATCH", missing, write})) {
            int before = permissionRequests().size();
            var challenge = exchange(call[0], call[1], Map.of(), plain,
                    "PATCH".equals(call[0]) ? "{\"values\":{\"castingTime\":\"x\"}}" : null,
                    "PATCH".equals(call[0]) ? "\"0\"" : null);
            assertThat(challenge.getStatus()).as("%s %s", call[0], call[1]).isEqualTo(401);
            assertThat(permissionRequests()).hasSize(before + 1);
            assertThat(WireMock.equalToJson(call[2]).match(permissionRequests().getLast().getBodyAsString())
                    .isExactMatch()).as("permission request of %s %s", call[0], call[1]).isTrue();
            challenges.add(challenge);
            requested.add(permissionRequests().getLast().getBodyAsString());
        }
        for (var challenge : challenges) {
            assertThat(challenge.getHeader("WWW-Authenticate")).startsWith("UMA ")
                    .isEqualTo(challenges.getFirst().getHeader("WWW-Authenticate"));
            assertThat(challenge.getContentAsString()).isEqualTo(challenges.getFirst().getContentAsString())
                    .doesNotContain(B).doesNotContain(spell(6).toString()).doesNotContain("Draft");
        }
        assertThat(requested.subList(0, 3)).containsOnly(requested.getFirst());

        String rpt = scoped("api-plain-a", List.of(A));
        var hidden = exchange("GET", SPELLS + "/" + spell(6), Map.of(), rpt, null, null);
        var absent = exchange("GET", missing, Map.of(), rpt, null, null);
        assertThat(hidden.getStatus()).isEqualTo(404);
        assertThat(hidden.getContentAsString()).isEqualTo(absent.getContentAsString()).doesNotContain("Owned passage");
        assertThat(exchange("PATCH", SPELLS + "/" + spell(6), Map.of(), rpt, "{\"values\":{\"castingTime\":\"x\"}}",
                "\"0\"").getContentAsString()).isEqualTo(absent.getContentAsString());
        assertThat(names(exchange("GET", SPELLS, Map.of("q", "Editorial spell"), rpt, null, null)))
                .containsExactly("Editorial spell 4");
    }

    @Test
    void errorsAreMachineReadableNonInteractiveAndNeverStored() throws Exception {
        String chiefToken = accessToken("api-errors", List.of(CHIEF), null);
        var outcomes = new LinkedHashMap<String, MockHttpServletResponse>();
        outcomes.put("401 none", raw(request(HttpMethod.GET, SPELLS)));
        outcomes.put("401 malformed", raw(request(HttpMethod.GET, SPELLS).header("Authorization", "Bearer not-a-token")));
        outcomes.put("401 api-key", raw(request(HttpMethod.GET, SPELLS).header("Authorization", "ApiKey reader-key")));
        outcomes.put("401 cookie-only", raw(request(HttpMethod.GET, SPELLS)
                .session(browserLogin(mvc, "api-errors-browser", List.of(CHIEF)))));
        outcomes.put("403 non-editor", raw(request(HttpMethod.GET, SPELLS).header("Authorization", "Bearer "
                + accessToken("api-errors-reader", List.of("ROLE_" + A), null))));
        outcomes.put("406 json", raw(request(HttpMethod.GET, SPELLS).header("Authorization", "Bearer " + chiefToken)
                .accept("application/json")));
        outcomes.put("415 json", raw(request(HttpMethod.PATCH, SPELLS + "/" + spell(4)).header("Authorization",
                "Bearer " + chiefToken).header("If-Match", "\"0\"").contentType("application/json").content("{}")));
        outcomes.put("405 delete", raw(request(HttpMethod.DELETE, SPELLS + "/" + spell(4)).header("Authorization",
                "Bearer " + chiefToken)));
        outcomes.put("404 unknown", raw(request(HttpMethod.GET, "/api/admin/unknown").header("Authorization",
                "Bearer " + chiefToken)));
        outcomes.put("412 weak", raw(request(HttpMethod.PATCH, SPELLS + "/" + spell(4)).header("Authorization",
                "Bearer " + chiefToken).header("If-Match", "W/\"0\"").contentType(MEDIA_TYPE).content("{}")));
        outcomes.put("428 missing", raw(request(HttpMethod.PATCH, SPELLS + "/" + spell(4)).header("Authorization",
                "Bearer " + chiefToken).contentType(MEDIA_TYPE).content("{}")));
        outcomes.forEach((label, response) -> {
            assertThat(response.getStatus()).as(label).isEqualTo(Integer.parseInt(label.substring(0, 3)));
            assertThat(response.getHeader("Location")).as(label).isNull();
            assertThat(response.getHeader("Cache-Control")).as(label).contains("no-store");
            assertThat(response.getContentType()).as(label).isEqualTo(MEDIA_TYPE);
            try {
                assertThat(json(response)).as(label).containsKeys("code", "message");
                assertThat(response.getContentAsString()).as(label).doesNotContain(chiefToken).doesNotContain("Plain draft");
            } catch (Exception ex) {
                throw new AssertionError(label, ex);
            }
        });
        assertThat(outcomes.get("401 malformed").getHeader("WWW-Authenticate")).startsWith("Bearer");
        assertThat(outcomes.get("405 delete").getHeader("Allow")).contains("PATCH");
        assertThat(json(outcomes.get("401 none")).get("code")).isEqualTo("unauthorized");
        assertThat(json(outcomes.get("403 non-editor")).get("code")).isEqualTo("denied");
    }

    @Test
    void readerResponsesLogsAndTelemetryCarryNoEditorialSourceOrCredentials(CapturedOutput output) throws Exception {
        String subject = "api-telemetry-6c1f0e";
        String secret = "Telemetry secret words";
        String rpt = scoped(subject, List.of(A, B));
        var session = browserLogin(mvc, subject, List.of(editorRole(A), editorRole(B)));
        grantBrowserPermissions(resourceId(SUITE, 1), resourceId(SUITE, 2));
        assertThat(exchange("GET", SPELLS + "/" + spell(6), Map.of(), rpt, null, null).getContentAsString())
                .contains("Owned passage");
        assertThat(exchange("POST", SPELLS + "/drafts", Map.of(), rpt, draft(spell(6), secret + " <IF:" + B + ">open"),
                null).getStatus()).isEqualTo(422);
        assertThat(exchange("POST", SPELLS + "/drafts", Map.of(), aOnly(), draft(spell(4), "<IF:" + B + ">" + secret
                + "</IF>"), null).getStatus()).isEqualTo(403);
        assertThat(preview(session, 6, secret).getContentAsString()).contains("Simulated reader");
        assertThat(exchange("GET", SPELLS + "/" + UUID.randomUUID(), Map.of(), rpt, null, null).getStatus())
                .isEqualTo(404);

        for (int slot : List.of(3, 4, 6)) {
            var anonymous = mvc.perform(request(HttpMethod.GET, "/api/spells/" + spell(slot))).andReturn().getResponse();
            for (var reader : List.of(
                    mvc.perform(request(HttpMethod.GET, "/api/spells/" + spell(slot)).header("Authorization",
                            "Bearer " + rpt)).andReturn().getResponse(),
                    mvc.perform(request(HttpMethod.GET, "/api/spells/" + spell(slot)).session(session)).andReturn()
                            .getResponse())) {
                assertThat(reader.getStatus()).as("reader %d", slot).isEqualTo(anonymous.getStatus());
                assertThat(reader.getContentAsString()).isEqualTo(anonymous.getContentAsString())
                        .doesNotContain("<IF:").doesNotContain(secret).doesNotContain(rpt);
            }
        }

        String logs = output.getAll();
        assertThat(logs).doesNotContain(secret).doesNotContain(subject).doesNotContain(rpt)
                .doesNotContain("Owned passage");
        assertThat(logs).contains("\"editorialOutcome\":\"invalid\"").contains("\"editorialOutcome\":\"denied\"")
                .contains("\"editorialOutcome\":\"not-found\"");

        var timers = meters.find(TELEMETRY).timers();
        assertThat(timers).isNotEmpty();
        Set<String> outcomes = Set.of("success", "not-found", "denied", "stale", "invalid", "conflict", "unavailable",
                "error");
        Set<String> operations = Set.of("search", "fields", "choices", "read", "create", "update", "validate", "preview");
        for (var timer : timers) {
            var id = timer.getId();
            assertThat(id.getTags()).extracting(io.micrometer.core.instrument.Tag::getKey)
                    .containsExactlyInAnyOrder("operation", "area", "outcome");
            assertThat(outcomes).contains(id.getTag("outcome"));
            assertThat(operations).contains(id.getTag("operation"));
            assertThat(id.getTag("area")).matches("[a-z-]+");
        }
        assertThat(meters.find(TELEMETRY).tags("operation", "validate", "area", "spells", "outcome", "denied").timer())
                .isNotNull();
        assertThat(meters.find(TELEMETRY).tags("operation", "preview", "area", "spells", "outcome", "success").timer())
                .isNotNull();
    }

    @Test
    void markerAndLinkChoicesOfferOnlyEligiblePublicationsAndPermittedTargets() throws Exception {
        Map<String, String> markers = Map.of("purpose", "drm-marker");
        assertThat(keys(exchange("GET", SPELLS + "/choices", markers, aOnly(), null, null))).containsExactly(A);
        assertThat(keys(exchange("GET", SPELLS + "/choices", markers, aAndB(), null, null))).containsExactly(A, B);
        assertThat(keys(exchange("GET", SPELLS + "/choices", markers, readOnlyB(), null, null))).containsExactly(A);
        assertThat(keys(exchange("GET", SPELLS + "/choices", markers, chief(), null, null))).contains(A, B)
                .doesNotContain("core-rulebook");
        assertThat(keys(exchange("GET", SPELLS + "/choices", Map.of("purpose", "drm-marker",
                "record", spell(4).toString()), aOnly(), null, null))).containsExactly(A);
        var missing = exchange("GET", SPELLS + "/choices", Map.of("purpose", "drm-marker",
                "record", UUID.randomUUID().toString()), aOnly(), null, null);
        assertThat(missing.getStatus()).isEqualTo(404);
        for (int slot : List.of(5, 6, 7)) {
            var hidden = exchange("GET", SPELLS + "/choices", Map.of("purpose", "drm-marker",
                    "record", spell(slot).toString()), aOnly(), null, null);
            assertThat(hidden.getStatus()).as("marker choices of %d", slot).isEqualTo(404);
            assertThat(hidden.getContentAsString()).isEqualTo(missing.getContentAsString());
        }

        Map<String, String> links = Map.of("purpose", "codex-link", "q", "Editorial spell");
        var scoped = exchange("GET", SPELLS + "/choices", links, aOnly(), null, null);
        assertThat(names(scoped)).containsExactly("Editorial spell 4");
        assertThat(keys(scoped)).containsExactly("<spell:editorial-spell-4>");
        assertThat(scoped.getContentAsString()).doesNotContain("Plain draft").doesNotContain("passage");
        assertThat(names(exchange("GET", SPELLS + "/choices", links, aAndB(), null, null)))
                .containsExactly("Editorial spell 4", "Editorial spell 5", "Editorial spell 6", "Editorial spell 7");
        assertThat(keys(exchange("GET", SPELLS + "/choices", links, chief(), null, null))).containsExactly(
                "<spell:editorial-spell-3>", "<spell:editorial-spell-4>", "<spell:editorial-spell-5>",
                "<spell:editorial-spell-6>", "<spell:editorial-spell-7>", "<spell:editorial-spell-8>");
        var paged = exchange("GET", SPELLS + "/choices", Map.of("purpose", "codex-link", "q", "Editorial spell",
                "limit", "2", "offset", "1"), chief(), null, null);
        assertThat(names(paged)).containsExactly("Editorial spell 4", "Editorial spell 5");
        assertThat(((Number) json(paged).get("nextOffset")).intValue()).isEqualTo(3);
        assertThat(exchange("GET", "/api/admin/catalog/publications/choices", Map.of("purpose", "codex-link"), chief(),
                null, null).getStatus()).isEqualTo(422);
        assertThat(exchange("GET", SPELLS + "/choices", Map.of("purpose", "codex-link", "record", spell(4).toString()),
                aOnly(), null, null).getStatus()).isEqualTo(422);
        assertThat(exchange("POST", SPELLS + "/drafts", Map.of(), aOnly(),
                draft(spell(4), "See " + keys(scoped).getFirst() + "."), null).getStatus()).isEqualTo(200);
    }

    @Test
    void markersAndLinksRoundTripForAuthorizedEditorsWhileForeignMarkersAndSharedRecordsAreDenied() throws Exception {
        String path = SPELLS + "/" + spell(7);
        String source = "Intro.\n\n<IF:" + B + ">Owner passage.</IF>\n\n<IF:!" + B + ">Other passage.</IF>"
                + " See <spell:editorial-spell-4>.";
        assertThat(exchange("POST", SPELLS + "/drafts", Map.of(), aAndB(), draft(spell(7), source), null)
                .getContentAsString()).isEqualTo("{\"valid\":true}");
        var saved = exchange("PATCH", path, Map.of(), aAndB(), change(source),
                exchange("GET", path, Map.of(), aAndB(), null, null).getHeader("ETag"));
        assertThat(saved.getStatus()).isEqualTo(200);
        assertThat(values(saved)).containsEntry("text", source);
        assertThat(values(exchange("GET", path, Map.of(), aAndB(), null, null))).containsEntry("text", source);

        String secret = "Foreign marker words";
        String etag = exchange("GET", SPELLS + "/" + spell(4), Map.of(), aOnly(), null, null).getHeader("ETag");
        for (String marker : List.of("<IF:" + B + ">", "<IF:!" + B + ">")) {
            String text = "Plain draft.\n" + marker + secret + "</IF>";
            for (var denied : List.of(
                    exchange("POST", SPELLS + "/drafts", Map.of(), aOnly(), draft(spell(4), text), null),
                    exchange("PATCH", SPELLS + "/" + spell(4), Map.of(), aOnly(), change(text), etag))) {
                assertThat(denied.getStatus()).as(marker).isEqualTo(403);
                assertThat(denied.getContentAsString()).doesNotContain(secret).doesNotContain(B);
                @SuppressWarnings("unchecked")
                var issue = ((List<Map<String, Object>>) json(denied).get("issues")).getFirst();
                assertThat(issue).containsEntry("field", "text").containsEntry("code", "out-of-scope");
                assertThat((String) issue.get("message")).contains("line 2, column 1");
            }
        }
        assertThat(exchange("GET", SPELLS + "/" + spell(4), Map.of(), aOnly(), null, null).getHeader("ETag"))
                .isEqualTo(etag);

        String unchanged = exchange("GET", SPELLS + "/" + spell(5), Map.of(), aAndB(), null, null).getContentAsString();
        var absent = exchange("POST", SPELLS + "/drafts", Map.of(), aOnly(), draft(UUID.randomUUID(), "x"), null);
        for (var denied : List.of(
                exchange("POST", SPELLS + "/drafts", Map.of(), aOnly(), draft(spell(5), "<IF:" + A + ">x</IF>"), null),
                exchange("PATCH", SPELLS + "/" + spell(5), Map.of(), aOnly(), change("Marker-free edit."), "\"0\""),
                exchange("GET", SPELLS + "/" + spell(5), Map.of(), aOnly(), null, null))) {
            assertThat(denied.getStatus()).isEqualTo(404);
            assertThat(denied.getContentAsString()).isEqualTo(absent.getContentAsString());
        }
        assertThat(exchange("GET", SPELLS + "/" + spell(5), Map.of(), aAndB(), null, null).getContentAsString())
                .isEqualTo(unchanged);
    }

    @Test
    void draftsRejectBrowserOnlyFieldsAndNeverRenderOrReturnRelatedProtectedContent() throws Exception {
        String path = SPELLS + "/" + spell(4);
        String etag = exchange("GET", path, Map.of(), aOnly(), null, null).getHeader("ETag");
        int audits = reviewerAudit(spell(4)).size();
        String linked = "<IF:" + A + ">See <spell:editorial-spell-7>.</IF>";

        var valid = exchange("POST", SPELLS + "/drafts", Map.of(), aOnly(), draft(spell(4), linked), null);
        assertThat(valid.getContentAsString()).isEqualTo("{\"valid\":true}");
        for (String body : List.of(
                "{\"record\":\"" + spell(4) + "\",\"change\":{\"values\":{\"text\":\"x\"}},\"preview.owned\":[\"" + A + "\"]}",
                "{\"record\":\"" + spell(4) + "\",\"change\":{\"values\":{\"text\":\"x\"},\"scenario\":[\"" + A + "\"]}}",
                "{\"record\":\"" + spell(4) + "\",\"change\":{\"values\":{\"text\":\"x\",\"preview.owned\":[\"" + A
                        + "\"]}}}")) {
            var rejected = exchange("POST", SPELLS + "/drafts", Map.of(), aOnly(), body, null);
            assertThat(rejected.getStatus()).as(body).isEqualTo(422);
            assertThat(rejected.getContentAsString()).doesNotContain("Simulated reader").doesNotContain("<");
        }
        for (var response : List.of(valid, exchange("POST", SPELLS + "/drafts", Map.of(), aAndB(),
                draft(spell(7), linked.replace(A, B)), null))) {
            assertThat(response.getContentAsString()).isEqualTo("{\"valid\":true}").doesNotContain("Owner passage")
                    .doesNotContain("Owned passage").doesNotContain("Editorial spell 7").doesNotContain("href");
        }
        assertThat(exchange("GET", path, Map.of(), aOnly(), null, null).getHeader("ETag")).isEqualTo(etag);
        assertThat(reviewerAudit(spell(4))).hasSize(audits);
    }

    private static String change(String text) {
        return "{\"values\":{\"text\":" + JsonWriter.standard().writeToString(text) + "}}";
    }

    @SuppressWarnings("unchecked")
    private static List<String> keys(MockHttpServletResponse response) throws Exception {
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
        return ((List<Map<String, Object>>) json(response).get("items")).stream()
                .map(item -> (String) item.get("markupKey")).toList();
    }

    private static List<LoggedRequest> permissionRequests() {
        return IDP.findAll(WireMock.postRequestedFor(WireMock.urlEqualTo("/realm/authz/protection/permission")));
    }

    private MockHttpServletResponse raw(MockHttpServletRequestBuilder builder) throws Exception {
        return mvc.perform(builder).andReturn().getResponse();
    }

    private MockHttpServletResponse preview(MockHttpSession session, int slot, String text) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .post("/admin/catalog/spells/" + spell(slot) + "/preview").session(session).header("HX-Request", "true")
                .param("values.text", text).with(csrf())).andReturn().getResponse();
    }

    private MockHttpServletResponse browserSave(MockHttpSession session, int slot, String revision, String castingTime)
            throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .post("/admin/catalog/spells/" + spell(slot)).session(session).param("revision", revision)
                .param("values.castingTime", castingTime).with(csrf())).andReturn().getResponse();
    }

    private List<String> browserNames(MockHttpSession session, String query) throws Exception {
        var response = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/admin/catalog/spells").param("q", query).session(session)).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).doesNotContain("More results");
        var names = new ArrayList<String>();
        var matcher = HIT.matcher(response.getContentAsString());
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        return names;
    }

    private List<Map<String, Object>> reviewerAudit(UUID target) throws java.sql.SQLException {
        try (var connection = dataSource.getConnection()) {
            try (var statement = connection.createStatement()) {
                statement.execute("set role torg_editorial_audit_reviewer");
            }
            try (var query = connection.prepareStatement("select action, resulting_revision from torg_editorial_audit_review"
                    + " where target_id = ? order by resulting_revision")) {
                query.setObject(1, target);
                var rows = new ArrayList<Map<String, Object>>();
                try (var result = query.executeQuery()) {
                    while (result.next()) {
                        rows.add(Map.of("action", result.getString(1), "resulting_revision", result.getLong(2)));
                    }
                }
                return rows;
            } finally {
                try (var statement = connection.createStatement()) {
                    statement.execute("reset role");
                }
            }
        }
    }

    private List<String> etags(List<String> paths) throws Exception {
        List<String> etags = new java.util.ArrayList<>();
        for (String path : paths) {
            etags.add(exchange("GET", path, Map.of(), chief(), null, null).getHeader("ETag"));
        }
        return etags;
    }

    private static long revision(String etag) {
        return Long.parseLong(etag.replace("\"", ""));
    }

    @SuppressWarnings("unchecked")
    private static UUID createdId(MockHttpServletResponse created) throws Exception {
        assertThat(created.getStatus()).as(created.getContentAsString()).isEqualTo(201);
        return UUID.fromString((String) ((Map<String, Object>) json(created).get("record")).get("id"));
    }

    private static String delta(String field, List<UUID> add, List<UUID> remove) {
        return "{\"relationships\":{\"" + field + "\":{\"add\":" + JsonWriter.standard().writeToString(
                add.stream().map(UUID::toString).toList()) + ",\"remove\":" + JsonWriter.standard().writeToString(
                remove.stream().map(UUID::toString).toList()) + "}}}";
    }

    @Test
    @SuppressWarnings("unchecked")
    void assignmentChoicesArePagedAndLimitedToTheEditorialScope() throws Exception {
        var scoped = exchange("GET", SPELLS + "/choices", Map.of("purpose", "assignment"), aOnly(), null, null);
        assertThat(scoped.getStatus()).isEqualTo(200);
        var items = (List<Map<String, Object>>) json(scoped).get("items");
        assertThat(items).extracting(item -> item.get("markupKey")).containsExactly(A);
        assertThat(items.getFirst()).containsEntry("area", "publications")
                .containsEntry("id", fixtureId(SUITE, 1).toString()).containsEntry("name", "Editorial 1");

        var first = exchange("GET", SPELLS + "/choices", Map.of("purpose", "assignment", "q", "editorial 1",
                "limit", "1"), aAndB(), null, null);
        assertThat(((List<Map<String, Object>>) json(first).get("items"))).extracting(item -> item.get("markupKey"))
                .containsExactly(A);
        var chiefPage = exchange("GET", SPELLS + "/choices", Map.of("purpose", "assignment", "q", "Editorial",
                "limit", "1"), chief(), null, null);
        assertThat(((Number) json(chiefPage).get("nextOffset")).intValue()).isEqualTo(1);
        var second = exchange("GET", SPELLS + "/choices", Map.of("purpose", "assignment", "q", "Editorial",
                "limit", "1", "offset", "1"), chief(), null, null);
        assertThat(((List<Map<String, Object>>) json(second).get("items"))).extracting(item -> item.get("markupKey"))
                .containsExactly(B);
        assertThat(json(second)).doesNotContainKey("nextOffset");
        assertThat(scoped.getContentAsString()).doesNotContain("Plain draft").doesNotContain("<IF:");
    }

    @Test
    void browserAndApiAgreeOnUniquenessAssignmentsAndAuthority() throws Exception {
        var session = browserLogin(mvc, "api-browser-chief", List.of(CHIEF));
        var scopedSession = browserLogin(mvc, "api-browser-a-only", List.of(editorRole(A)));
        grantBrowserPermissions(resourceId(SUITE, 1));
        String publications = "/api/admin/catalog/publications";

        var created = exchange("POST", publications, Map.of(), chief(),
                "{\"values\":{\"codexId\":\"api-unique\",\"name\":\"api Unique\"}}", null);
        assertThat(created.getStatus()).isEqualTo(201);
        var apiDuplicate = exchange("POST", publications, Map.of(), chief(),
                "{\"values\":{\"codexId\":\"api-unique\",\"name\":\"api Second\"}}", null);
        assertThat(apiDuplicate.getStatus()).isEqualTo(409);
        assertThat(apiDuplicate.getContentAsString()).contains("\"codexId\"");
        assertThat(browserCreate(session, "publications", "values.codexId", "api-unique", "values.name", "api Third")
                .getStatus()).isEqualTo(409);

        var apiUnknown = exchange("POST", SPELLS, Map.of(), chief(),
                "{\"values\":{\"name\":\"api Unknown\",\"publications\":[\"api-missing\"]}}", null);
        assertThat(apiUnknown.getStatus()).isEqualTo(422);
        assertThat(apiUnknown.getContentAsString()).contains("\"publications\"");
        assertThat(browserCreate(session, "spells", "values.name", "api Unknown", "values.publications", "api-missing")
                .getStatus()).isEqualTo(422);

        var apiForeign = exchange("POST", SPELLS, Map.of(), aOnly(),
                "{\"values\":{\"name\":\"api Foreign\",\"publications\":[\"" + A + "\",\"" + B + "\"]}}", null);
        assertThat(apiForeign.getStatus()).isEqualTo(403);
        assertThat(browserCreate(scopedSession, "spells", "values.name", "api Foreign", "values.publications", A,
                "values.publications", B).getStatus()).isEqualTo(403);

        assertThat(exchange("POST", publications, Map.of(), aOnly(),
                "{\"values\":{\"codexId\":\"api-by-editor\",\"name\":\"api By editor\"}}", null).getStatus())
                .isEqualTo(403);
        assertThat(browserCreate(scopedSession, "publications", "values.codexId", "api-by-editor",
                "values.name", "api By editor").getStatus()).isEqualTo(403);

        var apiDraft = exchange("POST", SPELLS + "/drafts", Map.of(), aOnly(),
                "{\"change\":{\"values\":{\"name\":\"api Draft\",\"publications\":[\"" + A + "\"]}}}", null);
        assertThat(apiDraft.getStatus()).isEqualTo(200);
        var searched = exchange("GET", SPELLS, Map.of("q", "api "), chief(), null, null);
        assertThat(names(searched)).doesNotContain("api Unknown", "api Foreign", "api Draft", "api By editor");
        assertThat(exchange("GET", publications, Map.of("q", "api "), chief(), null, null).getContentAsString())
                .contains("api Unique").doesNotContain("api Second").doesNotContain("api Third")
                .doesNotContain("api By editor");
    }

    private Map<String, Map<String, Object>> fields(String path, Map<String, String> query, String token)
            throws Exception {
        var response = exchange("GET", path, query, token, null, null);
        assertThat(response.getStatus()).as("fields %s", path).isEqualTo(200);
        Map<String, Map<String, Object>> byKey = new LinkedHashMap<>();
        JsonParserFactory.getJsonParser().parseList(response.getContentAsString()).forEach(field -> {
            @SuppressWarnings("unchecked")
            var map = (Map<String, Object>) field;
            byKey.put((String) map.get("key"), map);
        });
        return byKey;
    }

    private MockHttpServletResponse browserCreate(org.springframework.mock.web.MockHttpSession session, String area,
                                                  String... params) throws Exception {
        var request = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/admin/catalog/" + area)
                .session(session).with(org.springframework.security.test.web.servlet.request
                        .SecurityMockMvcRequestPostProcessors.csrf());
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        return mvc.perform(request).andReturn().getResponse();
    }

    private static String draft(UUID record, String text) {
        return "{\"record\":\"" + record + "\",\"change\":{\"values\":{\"text\":"
                + JsonWriter.standard().writeToString(text) + "}}}";
    }

    @Test
    void retiredArticleWritesAnswerGoneWithDeprecationAndSunset() throws Exception {
        for (String[] call : List.of(new String[] {"POST", "/api/admin/catalog/articles"},
                new String[] {"PATCH", "/api/admin/catalog/articles/" + UUID.randomUUID()},
                new String[] {"POST", "/api/admin/catalog/articles/drafts"})) {
            var response = exchange(call[0], call[1], Map.of(), chief(), "{}", null);

            assertThat(response.getStatus()).as("%s %s", call[0], call[1]).isEqualTo(410);
            assertThat(response.getHeader("Deprecation")).isEqualTo("@1797292800");
            assertThat(response.getHeader("Sunset")).isEqualTo("Tue, 15 Jun 2027 00:00:00 GMT");
            assertThat(response.getContentAsString()).contains("\"code\":\"gone\"");
        }
        var read = mvc.perform(request(HttpMethod.GET, "/api/admin/catalog/articles")
                .header("Authorization", "Bearer " + chief()).accept(MEDIA_TYPE)).andReturn().getResponse();
        assertThat(read.getStatus()).isEqualTo(404);
    }

    private MockHttpServletResponse exchange(String method, String path, Map<String, String> query, String token,
                                             String body, String ifMatch) throws Exception {
        MockHttpServletRequestBuilder builder = request(HttpMethod.valueOf(method), path)
                .header("Authorization", "Bearer " + token).accept(MEDIA_TYPE);
        var contractRequest = ContractRequest.builder(method, path)
                .header("Authorization", "Bearer " + token).header("Accept", MEDIA_TYPE);
        query.forEach((key, value) -> {
            builder.queryParam(key, value);
            contractRequest.queryParam(key, value);
        });
        if (body != null) {
            builder.contentType(MEDIA_TYPE).content(body);
            contractRequest.contentType(MEDIA_TYPE).body(body);
        }
        if (ifMatch != null) {
            builder.header("If-Match", ifMatch);
            contractRequest.header("If-Match", ifMatch);
        }
        var response = mvc.perform(builder).andReturn().getResponse();
        var contractResponse = ContractResponse.status(response.getStatus());
        if (response.getContentType() != null) {
            contractResponse.contentType(response.getContentType());
        }
        if (!response.getContentAsString().isEmpty()) {
            contractResponse.body(response.getContentAsString());
        }
        response.getHeaderNames().forEach(name -> contractResponse.header(name,
                response.getHeaders(name).toArray(String[]::new)));
        var report = validator.validateResponse(path, method, contractResponse.build());
        assertThat(report).as("response of %s %s: %s", method, path, response.getContentAsString()).isEmpty();
        if (response.getStatus() < 400 || response.getStatus() == 404) {
            assertThat(validator.validateRequest(contractRequest.build()))
                    .as("request %s %s", method, path).isEmpty();
        }
        return response;
    }

    private static Map<String, Object> json(MockHttpServletResponse response) throws Exception {
        return JsonParserFactory.getJsonParser().parseMap(response.getContentAsString());
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> values(MockHttpServletResponse response) throws Exception {
        return (Map<String, Object>) json(response).get("values");
    }

    @SuppressWarnings("unchecked")
    private static List<String> names(MockHttpServletResponse response) throws Exception {
        return ((List<Map<String, Object>>) json(response).get("items")).stream()
                .map(item -> (String) item.get("name")).toList();
    }
}
