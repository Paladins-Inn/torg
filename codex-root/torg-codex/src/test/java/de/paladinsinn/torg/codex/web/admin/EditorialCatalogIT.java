package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.application.port.out.EditorialIdentityPort;
import de.paladinsinn.torg.codex.data.repository.SpellRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Transactional editorial writes through the browser surface (T017): saved and proposed scope, markup
 * validation of changed constructs only, revision conflicts, loss of grants and metadata-only audit that is
 * visible solely through the restricted reviewer view. T024 adds the create/update matrix of all 17 categories,
 * publication registration with the Keycloak Protection API, explicit assignments and the resulting reader
 * views for owners and non-owners.
 */
@Sql(scripts = {"/sql/editorial-suite-catalog.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-catalog-seed.sql", "/sql/editorial-resource-seed.sql"}, executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = {"/sql/editorial-suite-catalog.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-created-cleanup.sql", "/sql/editorial-resource-cleanup.sql",
        "/sql/editorial-catalog-cleanup.sql"}, executionPhase = AFTER_TEST_CLASS)
@lombok.RequiredArgsConstructor(onConstructor_ = @Autowired)
class EditorialCatalogIT extends EditorialTestSupport {
    private static final String SUITE = "catalog";
    private static final String A = SUITE + "-a";
    private static final String B = SUITE + "-b";
    private static final Pattern REVISION = Pattern.compile("name=\"revision\" value=\"([^\"]+)\"");

    private final WebApplicationContext context;
    private final SpellRepository spells;
    private final EditorialIdentityPort identities;
    private final DataSource dataSource;
    private final TransactionTemplate transactions;
    private final EntityManager entities;
    private MockMvc mvc;

    @BeforeAll
    static void provisionReviewer(@Autowired DataSource dataSource) throws Exception {
        try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
            statement.execute(new ClassPathResource("operations/postgresql/provision-audit-reviewer.sql")
                    .getContentAsString(StandardCharsets.UTF_8));
        }
    }

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        grantBrowserPermissions(resourceId(SUITE, 1), resourceId(SUITE, 2));
    }

    private static UUID spell(int slot) {
        return fixtureId(SUITE, slot);
    }

    private static String path(int slot) {
        return "/admin/catalog/spells/" + spell(slot);
    }

    private MockHttpSession chief(String subject) throws Exception {
        return browserLogin(mvc, subject, List.of(CHIEF));
    }

    private MockHttpSession scoped(String subject, String... codexIds) throws Exception {
        return browserLogin(mvc, subject, java.util.Arrays.stream(codexIds).map(EditorialTestSupport::editorRole).toList());
    }

    @Test
    void chiefSaveCommitsChangeRevisionAndMetadataOnlyAudit() throws Exception {
        var session = chief("catalog-chief");
        Instant before = Instant.now().minusSeconds(1);
        String revision = revision(open(session, 3));
        var saved = save(session, 3, revision, Map.of("values.text", "## Heading\n\nDraft. <IF:" + B
                + ">Owned passage.</IF><IF:!" + B + ">Alternative.</IF>"));
        assertThat(saved.getStatus()).isEqualTo(303);
        assertThat(saved.getRedirectedUrl()).startsWith(path(3));
        assertThat(text(3)).startsWith("## Heading\n\nDraft. <IF:" + B + ">");
        assertThat(revision(open(session, 3))).isNotEqualTo(revision);

        UUID actor = identities.resolveActive(issuer(), "catalog-chief", null).orElseThrow();
        var audit = reviewerAudit(spell(3));
        assertThat(audit).hasSize(1);
        assertThat(audit.getFirst()).containsEntry("actor_id", actor).containsEntry("target_category", "spell")
                .containsEntry("target_id", spell(3)).containsEntry("action", "update").containsEntry("resulting_revision", 1L)
                .containsOnlyKeys("actor_id", "target_category", "target_id", "occurred_at", "action", "resulting_revision");
        assertThat((Instant) audit.getFirst().get("occurred_at")).isAfter(before);

        assertThat(mvc.perform(get("/admin/audit").session(session)).andReturn().getResponse().getStatus()).isEqualTo(404);
        assertThat(mvc.perform(get("/api/admin/audit").header("Authorization", "Bearer "
                + accessToken("catalog-chief", List.of(CHIEF), null))).andReturn().getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    void omittedFieldsArePreservedAndScopedEditorsNeedEveryPublication() throws Exception {
        var both = scoped("catalog-a-b", A, B);
        var saved = save(both, 6, revision(open(both, 6)), Map.of("values.castingTime", "1 action"));
        assertThat(saved.getStatus()).isEqualTo(303);
        assertThat(text(6)).isEqualTo("Draft. <IF:" + B + ">Owned passage.</IF><IF:!" + B + ">Alternative.</IF>");

        var aOnly = scoped("catalog-a-only", A);
        for (int slot : new int[]{5, 6, 7, 3, 8}) {
            assertThat(mvc.perform(get(path(slot)).session(aOnly)).andReturn().getResponse().getStatus())
                    .as("read slot %s", slot).isEqualTo(404);
            var denied = save(aOnly, slot, "0", Map.of("values.text", "Overwritten by A"));
            assertThat(denied.getStatus()).as("save slot %s", slot).isEqualTo(404);
            assertThat(denied.getContentAsString()).doesNotContain("Overwritten by A");
        }
        assertThat(text(5)).isEqualTo("Plain draft.");

        var own = save(aOnly, 4, revision(open(aOnly, 4)), Map.of("values.text", "A-only correction."));
        assertThat(own.getStatus()).isEqualTo(303);
        assertThat(text(4)).isEqualTo("A-only correction.");
    }

    @Test
    void proposedScopeAndChangedMarkupAreValidatedWithoutTouchingTheSavedRecord() throws Exception {
        var aOnly = scoped("catalog-a-only-2", A);
        String revision = revision(open(aOnly, 4));
        int audits = reviewerAudit(spell(4)).size();
        String current = text(4);

        var foreign = save(aOnly, 4, revision, Map.of("values.text", "Mine. <IF:" + B + ">Foreign.</IF>"));
        assertThat(foreign.getStatus()).isEqualTo(403);
        assertThat(foreign.getContentAsString()).contains("Foreign.");
        var malformed = save(aOnly, 4, revision, Map.of("values.text", "Mine. <IF:" + A + ">unclosed"));
        assertThat(malformed.getStatus()).isEqualTo(422);
        assertThat(malformed.getContentAsString()).contains("unclosed");
        var unknown = save(aOnly, 4, revision, Map.of("values.text", "<IF:catalog-unknown>x</IF>"));
        assertThat(unknown.getStatus()).isEqualTo(422);
        var unresolved = save(aOnly, 4, revision, Map.of("values.text", "See <spell:missing-target>."));
        assertThat(unresolved.getStatus()).isEqualTo(422);

        assertThat(text(4)).isEqualTo(current);
        assertThat(reviewerAudit(spell(4))).hasSize(audits);
        assertThat(save(aOnly, 4, revision, Map.of("values.text", current + " See <spell:editorial-spell-5>."))
                .getStatus()).isEqualTo(303);
    }

    @Test
    void untouchedLegacyMarkupIsPreservedForChiefRepairs() throws Exception {
        String legacy = "Legacy <IF:legacy-x>open and <spell:gone-target> link";
        transactions.executeWithoutResult(tx -> spells.findById(spell(8)).orElseThrow().setText(legacy));
        var session = chief("catalog-chief-legacy");
        String revision = revision(open(session, 8));

        var unrelated = save(session, 8, revision, Map.of("values.castingTime", "Instant", "values.text", legacy));
        assertThat(unrelated.getStatus()).isEqualTo(303);
        assertThat(text(8)).isEqualTo(legacy);

        String prose = legacy.replace("Legacy", "Corrected legacy");
        var proseOnly = save(session, 8, revision(open(session, 8)), Map.of("values.text", prose));
        assertThat(proseOnly.getStatus()).isEqualTo(303);
        assertThat(text(8)).isEqualTo(prose);

        var newBroken = save(session, 8, revision(open(session, 8)), Map.of("values.text", prose + " <IF:" + A + ">nested"));
        assertThat(newBroken.getStatus()).isEqualTo(422);
        assertThat(text(8)).isEqualTo(prose);
    }

    @Test
    void twoEditorConflictNeverOverwritesSilently() throws Exception {
        var first = chief("catalog-chief-first");
        var second = chief("catalog-chief-second");
        String revision = revision(open(first, 7));
        assertThat(revision(open(second, 7))).isEqualTo(revision);
        int audits = reviewerAudit(spell(7)).size();

        assertThat(save(first, 7, revision, Map.of("values.duration", "First wins")).getStatus()).isEqualTo(303);
        var stale = save(second, 7, revision, Map.of("values.duration", "Second draft kept"));
        assertThat(stale.getStatus()).isEqualTo(412);
        assertThat(stale.getContentAsString()).contains("Second draft kept");
        assertThat(spells.findById(spell(7)).orElseThrow().getDuration()).isEqualTo("First wins");
        assertThat(reviewerAudit(spell(7))).hasSize(audits + 1);
    }

    @Test
    void submitIsDeniedWhenEffectiveGrantsNoLongerCoverTheRecord() throws Exception {
        var both = scoped("catalog-a-b-lost", A, B);
        String revision = revision(open(both, 5));
        grantBrowserPermissions(resourceId(SUITE, 1));
        var lost = save(both, 5, revision, Map.of("values.text", "Draft after losing B"));
        assertThat(lost.getStatus()).isEqualTo(404);
        assertThat(lost.getContentAsString()).doesNotContain("Draft after losing B").doesNotContain("Plain draft.");
        assertThat(text(5)).isEqualTo("Plain draft.");
    }

    @Test
    void failedWritesRollBackWithoutAudit() throws Exception {
        var session = chief("catalog-chief-rollback");
        String revision = revision(open(session, 3));
        String current = text(3);
        int audits = reviewerAudit(spell(3)).size();
        var rejected = save(session, 3, revision, Map.of("values.text", "Never committed",
                "values.axiom", "x".repeat(40)));
        assertThat(rejected.getStatus()).isEqualTo(422);
        assertThat(text(3)).isEqualTo(current);
        assertThat(reviewerAudit(spell(3))).hasSize(audits);
        assertThat(revision(open(session, 3))).isEqualTo(revision);
    }

    @Test
    void rejectedInputsAreMarkedWithTheirMessageBelowThemAndTheSummaryKept() throws Exception {
        var session = chief("catalog-chief-fields");
        var opened = open(session, 7);
        assertThat(opened.getHeader("Cache-Control")).contains("no-store");
        String revision = revision(opened);
        String current = text(7);

        var markup = save(session, 7, revision, Map.of("values.text", "Fine.\n<IF:" + A + ">unclosed"));
        assertThat(markup.getStatus()).isEqualTo(422);
        String page = markup.getContentAsString();
        assertThat(page).containsPattern("<div class=\"alert alert-danger\"[^>]*>\\s*[^<]+\\s*<ul class=\"mb-0\">")
                .contains("<li>text: A publication condition is malformed");
        assertThat(page).containsPattern("<textarea class=\"form-control font-monospace is-invalid\" id=\"field-text\""
                + "[^>]*aria-describedby=\"field-text-problem field-text-help\"");
        assertThat(page).containsPattern("<div class=\"invalid-feedback d-block\" id=\"field-text-problem\""
                + " data-field-problem=\"field-text\">\\s*<span class=\"d-block\">A publication condition is malformed,"
                + " unclosed or nested \\(line 2, column 1\\)\\.</span>");
        assertThat(page.indexOf("</textarea>")).isLessThan(page.indexOf("id=\"field-text-problem\""));
        assertThat(page.indexOf("id=\"field-text-problem\"")).isLessThan(page.indexOf("id=\"field-text-help\""));
        assertThat(page).doesNotContain("id=\"field-castingTime-problem\"").doesNotContain("id=\"relation-lists-problem\"")
                .doesNotContain("id=\"field-name-problem\"");

        var name = save(session, 7, revision, Map.of("values.name", ""));
        assertThat(name.getStatus()).isEqualTo(422);
        assertThat(name.getContentAsString()).contains("<li>name: ")
                .containsPattern("<input class=\"form-control is-invalid\" id=\"field-name\"\\s+name=\"values.name\""
                        + "\\s+value=\"\"\\s+aria-describedby=\"field-name-problem\">\\s*<div class=\"invalid-feedback d-block\""
                        + " id=\"field-name-problem\" data-field-problem=\"field-name\">");

        var relationship = save(session, 7, revision, Map.of("relationships.lists.add", UUID.randomUUID().toString()));
        assertThat(relationship.getStatus()).isEqualTo(422);
        String related = relationship.getContentAsString();
        assertThat(related).contains("<li>lists: A selected record does not exist")
                .containsPattern("<select class=\"form-select is-invalid\" id=\"relation-lists\""
                        + " name=\"relationships.lists.selected\"\\s+multiple"
                        + "\\s+aria-describedby=\"relation-lists-problem relation-lists-help\"")
                .containsPattern("id=\"relation-lists-problem\" data-field-problem=\"relation-lists\">\\s*"
                        + "<span class=\"d-block\">A selected record does not exist");
        assertThat(related.indexOf("id=\"relation-lists\"")).isLessThan(related.indexOf("id=\"relation-lists-problem\""));
        assertThat(related.indexOf("id=\"relation-lists-problem\"")).isLessThan(related.indexOf("id=\"relation-lists-help\""));
        assertThat(related).doesNotContain("id=\"field-text-problem\"");

        var store = save(session, 7, revision, Map.of("values.axiom", "x".repeat(40)));
        assertThat(store.getStatus()).isEqualTo(422);
        assertThat(store.getContentAsString()).contains("The catalog store rejected a value")
                .doesNotContain("is-invalid").doesNotContain("invalid-feedback");

        var preview = mvc.perform(post(path(7) + "/preview").session(session).with(csrf()).header("HX-Request", "true")
                .param("revision", revision).param("values.text", "See <spell:catalog-missing-target>."))
                .andReturn().getResponse();
        assertThat(preview.getStatus()).isEqualTo(422);
        assertThat(preview.getHeader("Cache-Control")).contains("no-store");
        assertThat(preview.getContentAsString()).contains("cannot be previewed")
                .containsPattern("<li data-input=\"field-text\">A Codex reference points to no existing entry"
                        + " \\(line 1, column 5\\)\\.</li>")
                .doesNotContain("catalog-missing-target");
        var nativePreview = mvc.perform(post(path(7) + "/preview").session(session).with(csrf())
                .param("revision", revision).param("values.text", "See <spell:catalog-missing-target>."))
                .andReturn().getResponse();
        assertThat(nativePreview.getContentAsString()).contains("id=\"field-text-problem\"")
                .containsPattern("class=\"form-control font-monospace is-invalid\" id=\"field-text\"");
        assertThat(text(7)).isEqualTo(current);
    }

    @Test
    void chiefCreatesAndUpdatesEveryCategoryWithTypedFields() throws Exception {
        var session = chief("catalog-chief-matrix");
        Map<String, UUID> created = new java.util.LinkedHashMap<>();
        for (AreaCase pending : matrix()) {
            AreaCase area = resolve(pending, created);
            var response = create(session, area.area(), area.create());
            assertThat(response.getStatus()).as("create %s: %s", area.area(), response.getContentAsString())
                    .isEqualTo(303);
            UUID id = createdId(area.area(), response);
            created.put(area.area(), id);
            var values = apiValues(area.area(), id);
            area.created().forEach((key, expected) -> assertThat(values.get(key))
                    .as("created %s.%s", area.area(), key).isEqualTo(expected));

            var page = mvc.perform(get("/admin/catalog/" + area.area() + "/" + id).session(session)).andReturn().getResponse();
            assertThat(page.getStatus()).as("open created %s", area.area()).isEqualTo(200);
            var update = post("/admin/catalog/" + area.area() + "/" + id).session(session).with(csrf())
                    .param("revision", revision(page));
            area.update().forEach((key, value) -> update.param(key, value.toArray(String[]::new)));
            var updated = mvc.perform(update).andReturn().getResponse();
            assertThat(updated.getStatus()).as("update %s: %s", area.area(), updated.getContentAsString())
                    .isEqualTo(303);
            var after = apiValues(area.area(), id);
            area.updated().forEach((key, expected) -> assertThat(after.get(key))
                    .as("updated %s.%s", area.area(), key).isEqualTo(expected));
            area.created().keySet().stream().filter(key -> !area.updated().containsKey(key))
                    .forEach(key -> assertThat(after.get(key)).as("preserved %s.%s", area.area(), key)
                            .isEqualTo(values.get(key)));
            assertThat(reviewerAudit(id)).extracting(row -> row.get("action")).containsExactly("create", "update");
        }
        assertThat(created).hasSize(17);
    }

    @Test
    void publicationsAreRegisteredWithAndWithoutStorefrontAndPaidEntriesFollowReaderOwnership() throws Exception {
        var session = chief("catalog-chief-publications");
        var withoutStore = create(session, "publications", form("values.codexId", "catalog-new-paid",
                "values.name", "catalog New paid publication"));
        assertThat(withoutStore.getStatus()).as(withoutStore.getContentAsString()).isEqualTo(303);
        UUID paid = createdId("publications", withoutStore);
        assertThat(apiValues("publications", paid)).containsEntry("codexId", "catalog-new-paid")
                .containsEntry("primaryProductId", null).containsEntry("productIds", List.of());
        var withStore = create(session, "publications", form("values.codexId", "catalog-new-store",
                "values.name", "catalog Stored publication", "values.primaryProductId", "4711",
                "values.productIds", "4711", "values.productIds", "4712"));
        assertThat(withStore.getStatus()).isEqualTo(303);
        assertThat(apiValues("publications", createdId("publications", withStore)))
                .containsEntry("primaryProductId", 4711).containsEntry("productIds", List.of(4711, 4712));

        var duplicate = create(session, "publications", form("values.codexId", "catalog-new-paid",
                "values.name", "catalog Duplicate"));
        assertThat(duplicate.getStatus()).isEqualTo(409);
        assertThat(duplicate.getContentAsString()).contains("codexId").contains("catalog Duplicate");
        var missing = create(session, "publications", form("values.codexId", "catalog-no-title"));
        assertThat(missing.getStatus()).isEqualTo(422);
        assertThat(missing.getContentAsString()).contains("name");
        var unassigned = create(session, "spells", form("values.name", "catalog Unassigned spell"));
        assertThat(unassigned.getStatus()).isEqualTo(422);
        assertThat(unassigned.getContentAsString()).contains("publications");
        var unknown = create(session, "spells", form("values.name", "catalog Unknown assignment",
                "values.publications", "catalog-no-such-publication"));
        assertThat(unknown.getStatus()).isEqualTo(422);
        assertThat(publicationCount("catalog-no-title") + spellCount("catalog Unassigned spell")
                + spellCount("catalog Unknown assignment") + publicationCount("catalog-no-such-publication")).isZero();

        var spell = create(session, "spells", form("values.name", "catalog Paid spell",
                "values.publications", "catalog-new-paid", "values.text", "Paid secret text."));
        assertThat(spell.getStatus()).isEqualTo(303);
        UUID spellId = createdId("spells", spell);

        var owner = user("catalog-paid-owner").authorities(new SimpleGrantedAuthority("ROLE_catalog-new-paid"));
        var nonOwner = user("catalog-non-owner").authorities(new SimpleGrantedAuthority("ROLE_DRIVETHRU_USER"));
        var ownerDetail = mvc.perform(get("/spells/" + spellId).with(owner)).andReturn().getResponse();
        assertThat(ownerDetail.getStatus()).isEqualTo(200);
        assertThat(ownerDetail.getContentAsString()).contains("Paid secret text.");
        var teaser = mvc.perform(get("/spells/" + spellId).with(nonOwner)).andReturn().getResponse();
        assertThat(teaser.getStatus()).isEqualTo(403);
        assertThat(teaser.getContentAsString()).doesNotContain("Paid secret text.");
        assertThat(mvc.perform(get("/spells").param("publication", paid.toString()).with(owner)).andReturn()
                .getResponse().getContentAsString()).contains("catalog Paid spell");
        assertThat(mvc.perform(get("/spells").param("publication", paid.toString()).with(nonOwner)).andReturn()
                .getResponse().getContentAsString()).doesNotContain("catalog Paid spell");
        String ownerTiles = mvc.perform(get("/publications/catalog-new-paid").with(owner)).andReturn().getResponse()
                .getContentAsString();
        assertThat(ownerTiles).contains("/spells?publication=" + paid);
        String nonOwnerTiles = mvc.perform(get("/publications/catalog-new-paid").with(nonOwner)).andReturn().getResponse()
                .getContentAsString();
        assertThat(nonOwnerTiles).contains("catalog New paid publication").doesNotContain("/spells?publication=" + paid);
    }

    @Test
    void scopedEditorsCreateAndAssignOnlyWithinTheirPublications() throws Exception {
        var aOnly = scoped("catalog-a-only-create", A);
        var own = create(aOnly, "spells", form("values.name", "catalog A spell", "values.publications", A,
                "values.text", "Created by A."));
        assertThat(own.getStatus()).as(own.getContentAsString()).isEqualTo(303);
        UUID ownId = createdId("spells", own);
        assertThat(apiValues("spells", ownId)).containsEntry("publications", List.of(A));

        var shared = create(aOnly, "spells", form("values.name", "catalog Shared spell", "values.publications", A,
                "values.publications", B));
        assertThat(shared.getStatus()).isEqualTo(403);
        assertThat(create(aOnly, "publications", form("values.codexId", "catalog-by-editor",
                "values.name", "catalog By editor")).getStatus()).isEqualTo(403);
        assertThat(create(aOnly, "articles", form("values.name", "catalog Article by editor")).getStatus())
                .isEqualTo(403);
        assertThat(mvc.perform(get("/admin/catalog/publications/new").session(aOnly)).andReturn().getResponse()
                .getStatus()).isEqualTo(403);
        assertThat(spellCount("catalog Shared spell") + publicationCount("catalog-by-editor")).isZero();

        UUID publicationA = fixtureId(SUITE, 1);
        var publication = mvc.perform(get("/admin/catalog/publications/" + publicationA).session(aOnly)).andReturn()
                .getResponse();
        assertThat(publication.getStatus()).isEqualTo(200);
        String revision = revision(publication);
        var storefront = savePath(aOnly, "/admin/catalog/publications/" + publicationA, revision,
                form("values.primaryProductId", "999"));
        assertThat(storefront.getStatus()).isEqualTo(403);
        var title = savePath(aOnly, "/admin/catalog/publications/" + publicationA, revision,
                form("values.name", "Editorial 1 corrected"));
        assertThat(title.getStatus()).as(title.getContentAsString()).isEqualTo(303);
        assertThat(apiValues("publications", publicationA)).containsEntry("name", "Editorial 1 corrected")
                .containsEntry("codexId", A).containsEntry("primaryProductId", 800001);
        assertThat(mvc.perform(get("/admin/catalog/publications/" + fixtureId(SUITE, 2)).session(aOnly)).andReturn()
                .getResponse().getStatus()).isEqualTo(404);

        var ownPage = mvc.perform(get("/admin/catalog/spells/" + ownId).session(aOnly)).andReturn().getResponse();
        var moved = savePath(aOnly, "/admin/catalog/spells/" + ownId, revision(ownPage), form("values.publications", B));
        assertThat(moved.getStatus()).isEqualTo(403);
        var emptied = savePath(aOnly, "/admin/catalog/spells/" + ownId, revision(ownPage), form("values.publications", ""));
        assertThat(emptied.getStatus()).isEqualTo(422);
        assertThat(apiValues("spells", ownId)).containsEntry("publications", List.of(A));

        var chiefSession = chief("catalog-chief-storefront");
        var chiefPage = mvc.perform(get("/admin/catalog/publications/" + publicationA).session(chiefSession)).andReturn()
                .getResponse();
        assertThat(savePath(chiefSession, "/admin/catalog/publications/" + publicationA, revision(chiefPage),
                form("values.primaryProductId", "800101", "values.codexId", A)).getStatus()).isEqualTo(303);
        assertThat(apiValues("publications", publicationA)).containsEntry("primaryProductId", 800101)
                .containsEntry("codexId", A);
        var renamedId = savePath(chiefSession, "/admin/catalog/publications/" + publicationA,
                revision(mvc.perform(get("/admin/catalog/publications/" + publicationA).session(chiefSession))
                        .andReturn().getResponse()), form("values.codexId", "catalog-renamed"));
        assertThat(renamedId.getStatus()).isEqualTo(422);
        assertThat(apiValues("publications", publicationA)).containsEntry("codexId", A);
    }

    @Test
    void publicationRegistrationIsRetrySafeAndGrantsNothingByItself() throws Exception {
        var session = chief("catalog-chief-registry");
        UUID registered = createdId("publications", create(session, "publications",
                form("values.codexId", "catalog-reg-ok", "values.name", "catalog Registered")));
        assertThat(resourceOf(registered)).isEqualTo("res-publication:catalog-reg-ok");
        UUID existing = createdId("publications", create(session, "publications",
                form("values.codexId", "catalog-reg-existing", "values.name", "catalog Existing resource")));
        assertThat(resourceOf(existing)).isEqualTo("res-existing-catalog-reg");

        var failing = create(session, "publications", form("values.codexId", "catalog-reg-failing",
                "values.name", "catalog Failing registration"));
        assertThat(failing.getStatus()).isEqualTo(303);
        UUID unmapped = createdId("publications", failing);
        assertThat(resourceOf(unmapped)).isNull();
        UUID spell = createdId("spells", create(session, "spells", form("values.name", "catalog Failing spell",
                "values.publications", "catalog-reg-failing", "values.text", "Unmapped.")));
        var editor = browserLogin(mvc, "catalog-failing-editor", List.of(editorRole("catalog-reg-failing")));
        grantBrowserPermissions("res-publication:catalog-reg-failing");
        assertThat(mvc.perform(get("/admin/catalog/spells/" + spell).session(editor)).andReturn().getResponse()
                .getStatus()).isNotEqualTo(200);

        IDP.stubFor(com.github.tomakehurst.wiremock.client.WireMock.post(
                        com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo("/realm/authz/protection/resource_set"))
                .atPriority(1).withRequestBody(com.github.tomakehurst.wiremock.client.WireMock.containing(
                        "\"publication:catalog-reg-failing\""))
                .willReturn(com.github.tomakehurst.wiremock.client.WireMock.okJson(
                        "{\"_id\":\"res-publication:catalog-reg-failing\"}").withStatus(201)));
        for (int attempt = 0; attempt < 2; attempt++) {
            var page = mvc.perform(get("/admin/catalog/publications/" + unmapped).session(session)).andReturn()
                    .getResponse();
            assertThat(savePath(session, "/admin/catalog/publications/" + unmapped, revision(page),
                    form("values.thirdParty", "Retry " + attempt)).getStatus()).isEqualTo(303);
            assertThat(resourceOf(unmapped)).isEqualTo("res-publication:catalog-reg-failing");
        }
        assertThat(IDP.findAll(com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor(
                        com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo("/realm/authz/protection/resource_set"))
                .withRequestBody(com.github.tomakehurst.wiremock.client.WireMock.containing(
                        "\"publication:catalog-reg-failing\"")))).hasSize(2);
        grantBrowserPermissions(resourceId(SUITE, 1), resourceId(SUITE, 2), "res-publication:catalog-reg-failing");
        var renewed = browserLogin(mvc, "catalog-failing-editor-renewed", List.of(editorRole("catalog-reg-failing")));
        assertThat(mvc.perform(get("/admin/catalog/spells/" + spell).session(renewed)).andReturn().getResponse()
                .getStatus()).isEqualTo(200);

        assertThat(IDP.findAll(com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor(
                com.github.tomakehurst.wiremock.client.WireMock.urlMatching("/admin/.*")))).isEmpty();
        var aOnly = scoped("catalog-a-only-registry", A);
        assertThat(mvc.perform(get("/admin/catalog/spells/" + spell).session(aOnly)).andReturn().getResponse()
                .getStatus()).isEqualTo(404);
        var reader = user("catalog-registry-reader").authorities(new SimpleGrantedAuthority("ROLE_DRIVETHRU_USER"));
        assertThat(mvc.perform(get("/spells/" + spell).with(reader)).andReturn().getResponse().getStatus())
                .isEqualTo(403);
    }

    /**
     * One category of the create/update matrix.
     * @param area admin area path segment
     * @param create form parameters of the creation
     * @param created expected typed values after creation
     * @param update form parameters of the update
     * @param updated expected typed values after the update
     */
    private record AreaCase(String area, MultiValueMap<String, String> create, Map<String, Object> created,
                            MultiValueMap<String, String> update, Map<String, Object> updated) {
    }

    private List<AreaCase> matrix() {
        String cosm = "catalog-matrix-cosm";
        String p = "catalog matrix ";
        var cases = new ArrayList<AreaCase>();
        cases.add(new AreaCase("cosms", form("values.name", p + "cosm", "values.slug", cosm, "values.publications", A,
                "values.clearanceLevel", "alpha", "values.axioms", "", "values.axioms.axiom", "magic",
                "values.axioms.value", "7", "values.text", "Cosm **text**.", "values.worldLaws", "Law."),
                expected("slug", cosm, "publications", List.of(A), "clearanceLevel", "alpha",
                        "axioms", List.of(row("axiom", "magic", "value", 7)), "worldLaws", "Law."),
                form("values.name", p + "cosm renamed", "values.worldLaws", "New law."),
                expected("name", p + "cosm renamed", "worldLaws", "New law.", "slug", cosm)));
        cases.add(new AreaCase("races", form("values.name", p + "race", "values.publications", A,
                "values.major", "false", "values.major", "true", "values.attributeLimits", "",
                "values.attributeLimits.attribute", "strength", "values.attributeLimits.value", "13",
                "values.abilities", "Abilities.", "values.text", "Race.", "values.perkText", "Perks."),
                expected("major", true, "attributeLimits", List.of(row("attribute", "strength", "value", 13)),
                        "perkText", "Perks."),
                form("values.major", "false"), expected("major", false)));
        cases.add(new AreaCase("perks", form("values.name", p + "perk", "values.publications", A,
                "values.contradiction", "false", "values.contradiction", "true", "values.cosms", "", "values.cosms", cosm,
                "values.prerequisites", "Novice", "values.text", "Perk."),
                expected("contradiction", true, "cosms", List.of(cosm), "prerequisites", "Novice", "group", List.of()),
                form("values.prerequisites", "Veteran"), expected("prerequisites", "Veteran")));
        cases.add(new AreaCase("groups", form("values.name", p + "group", "values.publications", A,
                "values.text", "Group.", "values.infos", "Infos."), expected("infos", "Infos."),
                form("values.infos", "More infos."), expected("infos", "More infos.")));
        cases.add(new AreaCase("spells", form("values.name", p + "spell", "values.publications", A,
                "values.axiom", "12", "values.requiredSkills", "", "values.requiredSkills.skill", "alteration",
                "values.requiredSkills.value", "3", "values.castingTime", "1 action", "values.dn.level", "standard",
                "values.dn.text", "Target's Mind", "values.range", "10 m", "values.duration", "1 minute",
                "values.text", "Spell."),
                expected("requiredSkills", List.of(row("skill", "alteration", "value", 3)),
                        "dn", Map.of("level", "standard", "text", "Target's Mind"), "range", "10 m"),
                form("values.range", "20 m"), expected("range", "20 m")));
        cases.add(new AreaCase("spell-lists", form("values.name", p + "spell list", "values.publications", A,
                "values.cosms", cosm, "values.text", "List.", "values.notes", "Notes.", "values.disableIf", "never"),
                expected("cosms", List.of(cosm), "notes", "Notes.", "disableIf", "never", "unlockingPerks", List.of()),
                form("values.notes", "Updated notes."), expected("notes", "Updated notes.")));
        cases.add(new AreaCase("miracles", form("values.name", p + "miracle", "values.publications", A,
                "values.axiom", "9", "values.requiredSkills", "", "values.requiredSkills.skill", "faith",
                "values.requiredSkills.value", "2", "values.text", "Miracle."),
                expected("axiom", "9", "requiredSkills", List.of(row("skill", "faith", "value", 2))),
                form("values.duration", "Permanent"), expected("duration", "Permanent")));
        cases.add(new AreaCase("miracle-lists", form("values.name", p + "miracle list", "values.publications", A,
                "values.text", "List."), expected("text", "List."),
                form("values.disableIf", "dark"), expected("disableIf", "dark")));
        cases.add(new AreaCase("powers", form("values.name", p + "power", "values.publications", A,
                "values.text", "Power.", "values.enhancements", "More.", "values.limitations", "Less."),
                expected("enhancements", "More.", "limitations", "Less."),
                form("values.limitations", "None."), expected("limitations", "None.")));
        cases.add(new AreaCase("power-lists", form("values.name", p + "power list", "values.publications", A,
                "values.notes", "Notes."), expected("notes", "Notes."),
                form("values.text", "Power list."), expected("text", "Power list.")));
        cases.add(new AreaCase("items", form("values.name", p + "item", "values.publications", A,
                "values.type", "melee", "values.cosms", cosm, "values.axiomTech", "7", "values.price.money", "100",
                "values.price.influence", "12", "values.bonus", "+2", "values.features", "Sharp.", "values.text", "Item."),
                expected("type", "melee", "cosms", List.of(cosm), "bonus", "+2", "features", "Sharp.",
                        "price", Map.of("money", 100, "influence", 12)),
                form("values.price.money", "200", "values.price.influence", "12"),
                expected("price", Map.of("money", 200, "influence", 12))));
        cases.add(new AreaCase("tags", form("values.name", p + "tag parent", "values.clearanceLevel", "beta"),
                expected("clearanceLevel", "beta", "parent", null),
                form("values.name", p + "tag parent renamed"), expected("name", p + "tag parent renamed")));
        cases.add(new AreaCase("vehicles", form("values.name", p + "vehicle", "values.publications", A,
                "values.unique", "false", "values.speed", "100", "values.tough", "15", "values.weaponry", "",
                "values.weaponry.weapon", "ITEM", "values.weaponry.ammo", "10", "values.weaponry.amount", "2",
                "values.text", "Vehicle."),
                expected("unique", false, "speed", "100", "weaponry", List.of(row("weapon", "ITEM", "ammo", "10",
                        "amount", "2"))),
                form("values.unique", "false", "values.unique", "true"), expected("unique", true)));
        cases.add(new AreaCase("shards", form("values.name", p + "shard", "values.publications", A,
                "values.cosms", cosm, "values.possibilities", "3", "values.purpose", "Purpose.", "values.powers", "Powers.",
                "values.restrictions", "Restrictions.", "values.text", "Shard."),
                expected("possibilities", "3", "purpose", "Purpose.", "restrictions", "Restrictions."),
                form("values.powers", "More powers."), expected("powers", "More powers.")));
        cases.add(new AreaCase("threats", form("values.name", p + "threat", "values.publications", A,
                "values.cosms", cosm, "values.unique", "false", "values.subName", "Sub", "values.quote", "Quote.",
                "values.charisma", "8", "values.skills", "", "values.skills.skill", "fire combat",
                "values.skills.value", "11", "values.equipment", "", "values.equipment", "Sword",
                "values.equipment", "Shield", "values.perks", "", "values.perks", "Tough",
                "values.specialAbilities", "", "values.specialAbilities.name", "Bite",
                "values.specialAbilities.text", "Damage **12**.", "values.text", "Threat."),
                expected("subName", "Sub", "skills", List.of(row("skill", "fire combat", "value", "11")),
                        "equipment", List.of("Sword", "Shield"), "perks", List.of("Tough"),
                        "specialAbilities", List.of(row("name", "Bite", "text", "Damage **12**."))),
                form("values.equipment", "", "values.equipment", "Axe"), expected("equipment", List.of("Axe"))));
        cases.add(new AreaCase("publications", form("values.codexId", "catalog-matrix-pub",
                "values.name", p + "publication", "values.thirdParty", "Infiniverse"),
                expected("codexId", "catalog-matrix-pub", "thirdParty", "Infiniverse", "primaryProductId", null),
                form("values.thirdParty", "Third"), expected("thirdParty", "Third")));
        cases.add(new AreaCase("articles", form("values.name", p + "article", "values.text", "# Article"),
                expected("text", "# Article"), form("values.text", "# Article 2"), expected("text", "# Article 2")));
        return cases;
    }

    /** Replaces placeholders with records created earlier in the matrix. */
    private static AreaCase resolve(AreaCase area, Map<String, UUID> created) {
        if (!"vehicles".equals(area.area()) && !"tags".equals(area.area())) {
            return area;
        }
        return new AreaCase(area.area(), replace(area.create(), created), replace(area.created(), created),
                area.update(), area.updated());
    }

    private static MultiValueMap<String, String> replace(MultiValueMap<String, String> params, Map<String, UUID> created) {
        var copy = new LinkedMultiValueMap<String, String>();
        params.forEach((key, values) -> values.forEach(value -> copy.add(key, placeholder(value, created))));
        return copy;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> replace(Map<String, Object> expected, Map<String, UUID> created) {
        Map<String, Object> copy = new java.util.LinkedHashMap<>();
        expected.forEach((key, value) -> copy.put(key, value instanceof List<?> list
                ? list.stream().map(item -> item instanceof Map<?, ?> map ? replaceRow((Map<String, Object>) map, created)
                        : item).toList() : value));
        return copy;
    }

    private static Map<String, Object> replaceRow(Map<String, Object> row, Map<String, UUID> created) {
        Map<String, Object> copy = new java.util.LinkedHashMap<>();
        row.forEach((key, value) -> copy.put(key, value instanceof String text ? placeholder(text, created) : value));
        return copy;
    }

    private static String placeholder(String value, Map<String, UUID> created) {
        return "ITEM".equals(value) ? String.valueOf(created.get("items")) : value;
    }

    private static MultiValueMap<String, String> form(String... pairs) {
        var params = new LinkedMultiValueMap<String, String>();
        for (int i = 0; i < pairs.length; i += 2) {
            params.add(pairs[i], pairs[i + 1]);
        }
        return params;
    }

    private static Map<String, Object> expected(Object... pairs) {
        Map<String, Object> values = new java.util.LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            values.put((String) pairs[i], pairs[i + 1]);
        }
        return values;
    }

    private static Map<String, Object> row(Object... pairs) {
        return expected(pairs);
    }

    private MockHttpServletResponse create(MockHttpSession session, String area, MultiValueMap<String, String> params)
            throws Exception {
        var request = post("/admin/catalog/" + area).session(session).with(csrf());
        params.forEach((key, values) -> request.param(key, values.toArray(String[]::new)));
        return mvc.perform(request).andReturn().getResponse();
    }

    private MockHttpServletResponse savePath(MockHttpSession session, String path, String revision,
                                             MultiValueMap<String, String> params) throws Exception {
        var request = post(path).session(session).with(csrf()).param("revision", revision);
        params.forEach((key, values) -> request.param(key, values.toArray(String[]::new)));
        return mvc.perform(request).andReturn().getResponse();
    }

    private static UUID createdId(String area, MockHttpServletResponse response) {
        assertThat(response.getStatus()).as("create %s", area).isEqualTo(303);
        var matcher = Pattern.compile("^/admin/catalog/" + Pattern.quote(area) + "/([0-9a-f-]{36})\\?saved=1$")
                .matcher(response.getRedirectedUrl());
        assertThat(matcher.matches()).as("redirect %s", response.getRedirectedUrl()).isTrue();
        return UUID.fromString(matcher.group(1));
    }

    private Map<String, Object> apiValues(String area, UUID id) throws Exception {
        var response = mvc.perform(get("/api/admin/catalog/" + area + "/" + id).accept(MEDIA_TYPE)
                .header("Authorization", "Bearer " + accessToken("catalog-chief-api", List.of(CHIEF), null)))
                .andReturn().getResponse();
        assertThat(response.getStatus()).as("api read %s/%s", area, id).isEqualTo(200);
        @SuppressWarnings("unchecked")
        var values = (Map<String, Object>) JsonParserFactory.getJsonParser().parseMap(response.getContentAsString())
                .get("values");
        return normalizeNumbers(values);
    }

    @SuppressWarnings("unchecked")
    private static <T> T normalizeNumbers(T value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> copy = new java.util.LinkedHashMap<>();
            map.forEach((key, item) -> copy.put(String.valueOf(key), normalizeNumbers(item)));
            return (T) copy;
        }
        if (value instanceof List<?> list) {
            return (T) list.stream().map(EditorialCatalogIT::normalizeNumbers).toList();
        }
        if (value instanceof Number number && number.doubleValue() == number.intValue()) {
            return (T) Integer.valueOf(number.intValue());
        }
        return value;
    }

    private String resourceOf(UUID publication) {
        return transactions.execute(tx -> entities.createQuery(
                "SELECT r.resourceId FROM EditorialPublicationResource r WHERE r.publication.id = :id", String.class)
                .setParameter("id", publication).getResultStream().findFirst().orElse(null));
    }

    private long publicationCount(String codexId) {
        return transactions.execute(tx -> entities.createQuery(
                "SELECT count(p) FROM Publication p WHERE p.codexId = :id", Long.class)
                .setParameter("id", codexId).getSingleResult());
    }

    private long spellCount(String name) {
        return transactions.execute(tx -> entities.createQuery("SELECT count(s) FROM Spell s WHERE s.name = :name",
                Long.class).setParameter("name", name).getSingleResult());
    }

    private MockHttpServletResponse open(MockHttpSession session, int slot) throws Exception {
        var response = mvc.perform(get(path(slot)).session(session)).andReturn().getResponse();
        assertThat(response.getStatus()).as("open slot %s", slot).isEqualTo(200);
        return response;
    }

    private MockHttpServletResponse save(MockHttpSession session, int slot, String revision, Map<String, String> values)
            throws Exception {
        MockHttpServletRequestBuilder request = post(path(slot)).session(session).with(csrf()).param("revision", revision);
        values.forEach(request::param);
        return mvc.perform(request).andReturn().getResponse();
    }

    private static String revision(MockHttpServletResponse page) throws Exception {
        var matcher = REVISION.matcher(page.getContentAsString());
        assertThat(matcher.find()).as("revision field").isTrue();
        return matcher.group(1);
    }

    private String text(int slot) {
        return transactions.execute(tx -> spells.findById(spell(slot)).orElseThrow().getRawText());
    }

    private List<Map<String, Object>> reviewerAudit(UUID target) throws SQLException {
        try (var connection = dataSource.getConnection()) {
            try (var statement = connection.createStatement()) {
                statement.execute("set role torg_editorial_audit_reviewer");
            }
            try (var query = connection.prepareStatement(
                    "select * from torg_editorial_audit_review where target_id = ? order by resulting_revision")) {
                query.setObject(1, target);
                var rows = new ArrayList<Map<String, Object>>();
                try (var result = query.executeQuery()) {
                    while (result.next()) {
                        var row = new java.util.LinkedHashMap<String, Object>();
                        for (int i = 1; i <= result.getMetaData().getColumnCount(); i++) {
                            String column = result.getMetaData().getColumnName(i);
                            row.put(column, "occurred_at".equals(column)
                                    ? result.getTimestamp(i).toInstant() : result.getObject(i));
                        }
                        rows.add(row);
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
}
