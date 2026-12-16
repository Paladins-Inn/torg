/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.torg.codex.application.port.out.EditorialIdentityPort;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Tags of catalog entries end to end (ADR-034, ADR-035): a scoped editor tags a paid entry with an existing tag and
 * a new one through the searchable tag select, new names reuse a tag of the same name, readers who own the entry
 * see the tag badges and filter the category by tag, and the purchase teaser shows no tags.
 */
@Sql(scripts = {"/sql/editorial-suite-tags.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-catalog-seed.sql", "/sql/editorial-resource-seed.sql", "/sql/editorial-tags-seed.sql"},
        executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = {"/sql/editorial-suite-tags.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-tags-cleanup.sql", "/sql/editorial-created-cleanup.sql", "/sql/editorial-resource-cleanup.sql",
        "/sql/editorial-catalog-cleanup.sql"}, executionPhase = AFTER_TEST_CLASS)
@lombok.RequiredArgsConstructor(onConstructor_ = @Autowired)
class EditorialTagsIT extends EditorialTestSupport {
    private static final String SUITE = "tags";
    private static final String A = SUITE + "-a";
    private static final String BASE = "/admin/catalog/";
    private static final Pattern REVISION = Pattern.compile("name=\"revision\" value=\"([^\"]+)\"");
    private static final UUID FIRE = fixtureId(SUITE, "fire");

    private final WebApplicationContext context;
    private final TransactionTemplate transactions;
    private final EntityManager entities;
    private final EditorialIdentityPort identities;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        grantBrowserPermissions(resourceId(SUITE, 1), resourceId(SUITE, 2));
    }

    @Test
    void scopedEditorsTagEntriesAndOnlyReadersOfTheEntrySeeTheTags() throws Exception {
        String subject = SUITE + "-a-editor";
        var editor = browserLogin(mvc, subject, List.of(editorRole(A)));
        UUID spell = fixtureId(SUITE, 4);

        var page = open(editor, spell);
        assertThat(page.getContentAsString()).contains("name=\"values.tags\"").contains("data-creatable=\"true\"")
                .contains("data-options-url=\"/admin/catalog/spells/options/tags?record=" + spell + "\"");
        String options = mvc.perform(get(BASE + "spells/options/tags").session(editor).param("record", spell.toString())
                .param("q", "fire")).andReturn().getResponse().getContentAsString();
        assertThat(options).contains("<option value=\"" + FIRE + "\">tags Magic › tags Fire</option>")
                .doesNotContain("<html");

        var saved = save(editor, spell, revision(page), "values.tags", "", "values.tags", FIRE.toString(),
                "values.tags", "new:tags Ice", "values.tags", "new:TAGS ICE");
        assertThat(saved.getStatus()).as(saved.getContentAsString()).isEqualTo(303);
        UUID ice = tag("tags Ice");
        assertThat(assigned(spell)).containsExactlyInAnyOrder(FIRE, ice);
        UUID actor = identities.resolveActive(issuer(), subject, null).orElseThrow();
        assertThat(created(ice, actor)).isOne();
        var reopened = open(editor, spell);
        assertThat(reopened.getContentAsString()).contains("<option value=\"" + FIRE + "\" selected>tags Magic › tags Fire")
                .contains("<option value=\"" + ice + "\" selected>tags Ice");

        assertThat(save(editor, spell, revision(reopened), "values.tags", "", "values.tags", "new:tags ice")
                .getStatus()).isEqualTo(303);
        assertThat(assigned(spell)).containsExactly(ice);
        assertThat(count("SELECT count(*) FROM torg_tag WHERE lower(name) = 'tags ice'")).isOne();

        var owner = user(SUITE + "-a-owner").authorities(new SimpleGrantedAuthority("ROLE_" + A));
        String detail = mvc.perform(get("/spells/editorial-spell-4").with(owner)).andReturn().getResponse()
                .getContentAsString();
        assertThat(detail).contains("tags Ice").contains("href=\"/spells?tag=tags-ice\"");
        String teaser = mvc.perform(get("/spells/editorial-spell-4")).andReturn().getResponse().getContentAsString();
        assertThat(teaser).contains("Editorial spell 4").doesNotContain("tags Ice");
        assertThat(mvc.perform(get("/spells").param("tag", "tags-ice").with(owner)).andReturn().getResponse()
                .getContentAsString()).contains("Editorial spell 4").contains("value=\"tags-ice\"");
        assertThat(mvc.perform(get("/spells").param("tag", "tags-unknown").with(owner)).andReturn().getResponse()
                .getContentAsString()).doesNotContain("Editorial spell 4");

        var invalid = save(editor, spell, revision(open(editor, spell)), "values.tags", UUID.randomUUID().toString());
        assertThat(invalid.getStatus()).isEqualTo(422);
        assertThat(invalid.getContentAsString()).contains("tags: A selected record does not exist");
        assertThat(save(editor, spell, revision(open(editor, spell)), "values.tags", "").getStatus()).isEqualTo(303);
        assertThat(assigned(spell)).isEmpty();
    }

    private MockHttpServletResponse open(MockHttpSession session, UUID id) throws Exception {
        var response = mvc.perform(get(BASE + "spells/" + id).session(session)).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(200);
        return response;
    }

    private MockHttpServletResponse save(MockHttpSession session, UUID id, String revision, String... params)
            throws Exception {
        var request = MockMvcRequestBuilders.post(BASE + "spells/" + id).session(session).with(csrf())
                .param("revision", revision);
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        return mvc.perform(request).andReturn().getResponse();
    }

    private static String revision(MockHttpServletResponse page) throws Exception {
        var matcher = REVISION.matcher(page.getContentAsString());
        assertThat(matcher.find()).as("revision field").isTrue();
        return matcher.group(1);
    }

    private UUID tag(String name) {
        return transactions.execute(tx -> (UUID) entities.createNativeQuery(
                "SELECT id FROM torg_tag WHERE name = :name", UUID.class).setParameter("name", name).getSingleResult());
    }

    @SuppressWarnings("unchecked")
    private List<UUID> assigned(UUID entry) {
        return transactions.execute(tx -> entities.createNativeQuery(
                "SELECT tag_id FROM torg_entry_tag WHERE entry_id = :entry AND entry_area = 'SPELL'", UUID.class)
                .setParameter("entry", entry).getResultList());
    }

    private long created(UUID tag, UUID actor) {
        return transactions.execute(tx -> ((Number) entities.createNativeQuery(
                "SELECT count(*) FROM torg_editorial_audit WHERE target_id = :tag AND actor_id = :actor"
                        + " AND action = 'create'").setParameter("tag", tag).setParameter("actor", actor)
                .getSingleResult()).longValue());
    }

    private long count(String sql) {
        return transactions.execute(tx -> ((Number) entities.createNativeQuery(sql).getSingleResult()).longValue());
    }
}
