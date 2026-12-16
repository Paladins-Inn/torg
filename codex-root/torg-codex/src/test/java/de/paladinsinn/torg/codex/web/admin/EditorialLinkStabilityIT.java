/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.boot.json.JsonWriter;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Reader link stability across editorial renames and creations (T025): legacy canonical and UUID paths, already
 * authored Codex links, slug-backed cosm, perk-group and unlocking-perk relations and collision-safe slugs of
 * new records. Reader states with different candidate sets prove that renames and new records never take over
 * an existing reader URL.
 */
@Sql(scripts = {"/sql/editorial-suite-links.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-catalog-seed.sql", "/sql/editorial-links-seed.sql"}, executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = {"/sql/editorial-suite-links.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-created-cleanup.sql", "/sql/editorial-catalog-cleanup.sql"}, executionPhase = AFTER_TEST_CLASS)
@lombok.RequiredArgsConstructor(onConstructor_ = @Autowired)
class EditorialLinkStabilityIT extends EditorialTestSupport {
    private static final String SUITE = "links";
    private static final String A = SUITE + "-a";
    private static final String B = SUITE + "-b";
    private static final Pattern LINK = Pattern.compile("<a\\b[^>]*href=\"(/[a-z-]+/[^\"?#]+)\"[^>]*>\\s*([^<]+?)\\s*</a>");
    private static final RequestPostProcessor A_OWNER = owner("links-a-owner", A);
    private static final RequestPostProcessor B_OWNER = owner("links-b-owner", B);
    private static final RequestPostProcessor BOTH = owner("links-both-owner", A, B);

    private final WebApplicationContext context;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private static RequestPostProcessor owner(String name, String... codexIds) {
        return user(name).authorities(Arrays.stream(codexIds).map(id -> new SimpleGrantedAuthority("ROLE_" + id)).toList());
    }

    @Test
    void renamedRecordsKeepLegacyCanonicalUuidAndAuthoredLinks() throws Exception {
        UUID free = fixtureId(SUITE, 3);
        assertThat(rename("spells", free, "links Renamed free spell").getStatus()).isEqualTo(200);

        var canonical = reader("/spells/editorial-spell-3", null);
        assertThat(canonical.getStatus()).isEqualTo(200);
        assertThat(canonical.getContentAsString()).contains("links Renamed free spell");
        assertThat(reader("/spells/" + free, null).getContentAsString()).contains("links Renamed free spell");
        assertThat(reader("/spells/links-renamed-free-spell", null).getStatus()).isEqualTo(404);
        assertThat(links(reader("/spells", null))).containsEntry("links Renamed free spell", "/spells/editorial-spell-3");

        UUID paid = fixtureId(SUITE, 4);
        assertThat(patch("spells", paid, Map.of("text", "See <spell:editorial-spell-3>.")).getStatus()).isEqualTo(200);
        assertThat(patch("spells", paid, Map.of("text", "See <spell:links-renamed-free-spell>.")).getStatus())
                .isEqualTo(422);
        var linking = reader("/spells/editorial-spell-4", A_OWNER);
        assertThat(linking.getStatus()).isEqualTo(200);
        assertThat(linking.getContentAsString()).contains("href=\"/spells/editorial-spell-3\"");
    }

    @Test
    void slugBackedCosmGroupAndUnlockingPerkRelationsSurviveRenames() throws Exception {
        var cosms = search("cosms", "Links cosm");
        assertThat(cosms).hasSize(1);
        UUID cosm = cosms.getFirst();
        var renamedCosm = rename("cosms", cosm, "links Renamed cosm");
        assertThat(renamedCosm.getStatus()).isEqualTo(200);
        assertThat(values(renamedCosm)).containsEntry("slug", SUITE + "-cosm");
        assertThat(reader("/cosms/" + SUITE + "-cosm", null).getContentAsString()).contains("links Renamed cosm");
        var filtered = reader("/spell-lists?cosm=" + SUITE + "-cosm", A_OWNER).getContentAsString();
        assertThat(filtered).contains("Editorial spells").contains("links Renamed cosm");

        assertThat(rename("perks", fixtureId(SUITE, 10), "links Renamed perk").getStatus()).isEqualTo(200);
        assertThat(rename("groups", fixtureId(SUITE, 9), "links Renamed group").getStatus()).isEqualTo(200);
        var perk = reader("/perks/editorial-perk", A_OWNER);
        assertThat(perk.getStatus()).isEqualTo(200);
        assertThat(perk.getContentAsString()).contains("links Renamed perk");
        assertThat(reader("/spell-lists/editorial-spells", A_OWNER).getContentAsString()).contains("Editorial Perk");
        assertThat(values(read("spell-lists", fixtureId(SUITE, 11)))).containsEntry("unlockingPerks",
                List.of(Map.of("id", fixtureId(SUITE, 10).toString(), "name", "links Renamed perk", "editable", true)));
        var group = reader("/groups/" + A + "-group", A_OWNER);
        assertThat(group.getStatus()).isEqualTo(200);
        assertThat(group.getContentAsString()).contains("links Renamed group").contains("links Renamed perk");
        assertThat(links(reader("/perks?group=" + A + "-group", A_OWNER)))
                .containsEntry("links Renamed perk", "/perks/editorial-perk");
    }

    @Test
    void newRecordsNeverTakeOverExistingReaderUrlsInAnyOwnershipState() throws Exception {
        UUID legacy = fixtureId(SUITE, 7);
        assertThat(rename("spells", legacy, "links Legacy seven").getStatus()).isEqualTo(200);
        var created = create("spells", Map.of("name", "Editorial spell 7", "publications", List.of(B),
                "text", "New B record."));
        assertThat(created.getStatus()).isEqualTo(201);
        UUID fresh = UUID.fromString(String.valueOf(((Map<?, ?>) json(created).get("record")).get("id")));

        assertThat(links(reader("/spells", A_OWNER))).containsEntry("links Legacy seven", "/spells/editorial-spell-7");
        String freshPath = links(reader("/spells", B_OWNER)).get("Editorial spell 7");
        assertThat(freshPath).startsWith("/spells/editorial-spell-7-").isNotEqualTo("/spells/editorial-spell-7");
        var both = links(reader("/spells", BOTH));
        assertThat(both).containsEntry("links Legacy seven", "/spells/editorial-spell-7")
                .containsEntry("Editorial spell 7", freshPath);

        assertThat(reader("/spells/editorial-spell-7", A_OWNER).getContentAsString()).contains("links Legacy seven");
        assertThat(reader("/spells/editorial-spell-7", BOTH).getContentAsString()).contains("links Legacy seven");
        assertThat(reader(freshPath, B_OWNER).getContentAsString()).contains("New B record.");
        assertThat(reader(freshPath, BOTH).getContentAsString()).contains("New B record.");
        assertThat(reader("/spells/" + fresh, B_OWNER).getStatus()).isEqualTo(200);

        var twin = create("spells", Map.of("name", "Editorial spell 7", "publications", List.of(B), "text", "Twin."));
        assertThat(twin.getStatus()).isEqualTo(201);
        var twins = hrefs(reader("/spells", BOTH), "Editorial spell 7");
        assertThat(twins).hasSize(2).doesNotHaveDuplicates().doesNotContain("/spells/editorial-spell-7")
                .contains(freshPath);
        assertThat(reader("/spells/editorial-spell-7", BOTH).getContentAsString()).contains("links Legacy seven");
    }

    private MockHttpServletResponse reader(String path, RequestPostProcessor caller) throws Exception {
        var request = get(path);
        if (caller != null) {
            request.with(caller);
        }
        return mvc.perform(request).andReturn().getResponse();
    }

    /** Distinct detail links of a reader page keyed by link text; repeated texts join their targets with "|". */
    private static Map<String, String> links(MockHttpServletResponse page) throws Exception {
        Map<String, String> links = new LinkedHashMap<>();
        var matcher = LINK.matcher(page.getContentAsString());
        while (matcher.find()) {
            String text = matcher.group(2).strip();
            if (text.startsWith("links ") || text.startsWith("Editorial ")) {
                links.merge(text, matcher.group(1), (first, second) -> List.of(first.split("\\|")).contains(second)
                        ? first : first + "|" + second);
            }
        }
        return links;
    }

    private static List<String> hrefs(MockHttpServletResponse page, String text) throws Exception {
        String joined = links(page).get(text);
        return joined == null ? List.of() : List.of(joined.split("\\|"));
    }

    private MockHttpServletResponse rename(String area, UUID id, String name) throws Exception {
        return patch(area, id, Map.of("name", name));
    }

    private MockHttpServletResponse patch(String area, UUID id, Map<String, Object> values) throws Exception {
        String etag = read(area, id).getHeader("ETag");
        return api(HttpMethod.PATCH, "/api/admin/catalog/" + area + "/" + id,
                "{\"values\":" + JsonWriter.standard().writeToString(values) + "}", etag);
    }

    private MockHttpServletResponse create(String area, Map<String, Object> values) throws Exception {
        return api(HttpMethod.POST, "/api/admin/catalog/" + area,
                "{\"values\":" + JsonWriter.standard().writeToString(values) + "}", null);
    }

    private MockHttpServletResponse read(String area, UUID id) throws Exception {
        var response = api(HttpMethod.GET, "/api/admin/catalog/" + area + "/" + id, null, null);
        assertThat(response.getStatus()).as("read %s/%s", area, id).isEqualTo(200);
        return response;
    }

    @SuppressWarnings("unchecked")
    private List<UUID> search(String area, String query) throws Exception {
        var response = mvc.perform(request(HttpMethod.GET, "/api/admin/catalog/" + area).queryParam("q", query)
                .accept(MEDIA_TYPE).header("Authorization", "Bearer " + chief())).andReturn().getResponse();
        return ((List<Map<String, Object>>) json(response).get("items")).stream()
                .map(item -> UUID.fromString((String) item.get("id"))).toList();
    }

    private MockHttpServletResponse api(HttpMethod method, String path, String body, String ifMatch) throws Exception {
        var request = request(method, path).accept(MEDIA_TYPE).header("Authorization", "Bearer " + chief());
        if (body != null) {
            request.contentType(MEDIA_TYPE).content(body);
        }
        if (ifMatch != null) {
            request.header("If-Match", ifMatch);
        }
        return mvc.perform(request).andReturn().getResponse();
    }

    private static String chief() {
        return accessToken("links-chief", List.of(CHIEF), null);
    }

    private static Map<String, Object> json(MockHttpServletResponse response) throws Exception {
        return JsonParserFactory.getJsonParser().parseMap(response.getContentAsString());
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> values(MockHttpServletResponse response) throws Exception {
        return (Map<String, Object>) json(response).get("values");
    }
}
