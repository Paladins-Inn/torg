/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api;

import com.jayway.jsonpath.JsonPath;
import de.paladinsinn.torg.dcis.OperativeRace;
import de.paladinsinn.torg.dcis.api.newsconsent.NewsConsentJob;
import de.paladinsinn.torg.core.test.contract.OpenApiContract;
import de.paladinsinn.torg.core.test.contract.OpenApiContract.ContractResponse;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.context.WebApplicationContext;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * The consent to the naming of an operative in Core Earth News and its evidences in the REST API, against the OpenAPI
 * contract (ADR-041). All users are synthetic and created by their first request (ADR-056).
 */
class NewsConsentApiContractIT extends BearerTokenApiTestSupport {
    private static final Path SPECIFICATION = Path.of("src", "test", "resources", "contracts",
            "operatives-api.openapi.yaml").toAbsolutePath().normalize();
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String BASE = "/api/operative";
    private static final String EVIDENCE = "/api/news-consent-evidence";
    private static final String REALM = "newsconsent";
    private static final String CONSENT = "{\"declaration\":\"2026-12-28\",\"language\":\"fr\",\"confirmed\":true}";
    private static OpenApiContract contract;

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private NewsConsentJob newsConsentEvidenceDeletionJob;
    @Autowired
    private PlatformTransactionManager transactions;
    private MockMvc mvc;
    private String alice;
    private String admin;
    private String run;

    @BeforeAll
    static void loadContract() {
        contract = OpenApiContract.load(SPECIFICATION);
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        run = UUID.randomUUID().toString().substring(0, 8);
        alice = "alice" + run;
        admin = "admin" + run;
    }

    private static <B extends AbstractMockHttpServletRequestBuilder<B>> B bearer(
            final B request, final String user, final String group) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + user + "_" + group + "_" + REALM);
    }

    /** The id of the user profile that the first request of the user created (ADR-056). */
    private String profileId(final String user) {
        return jdbc.queryForObject("select id from torg_user_profile where issuer = ? and subject = ?", UUID.class,
                ISSUER_PREFIX + REALM, "sub-" + user).toString();
    }

    private MockHttpServletResponse call(final RequestBuilder request, final int status) throws Exception {
        var result = mvc.perform(request).andReturn();
        MockHttpServletResponse response = result.getResponse();
        String path = result.getRequest().getRequestURI();
        assertThat(response.getStatus()).as("status of %s: %s", path, response.getContentAsString()).isEqualTo(status);

        ContractResponse.Builder builder = ContractResponse.status(response.getStatus());
        if (response.getContentType() != null) {
            builder.contentType(response.getContentType());
        }
        if (!response.getContentAsString().isEmpty()) {
            builder.body(response.getContentAsString());
        }
        for (String header : response.getHeaderNames()) {
            builder.header(header, response.getHeaders(header).toArray(String[]::new));
        }
        List<String> violations = contract.validateResponse(path, result.getRequest().getMethod(), builder.build());
        assertThat(violations).as("contract violations of %s %s", path, response.getContentAsString()).isEmpty();
        return response;
    }

    private String operative() throws Exception {
        String body = "{\"name\":\"Op-" + UUID.randomUUID().toString().substring(0, 8) + "\",\"newsConsent\":true}";
        MockHttpServletResponse response = call(bearer(post(BASE), alice, "handler").contentType(MEDIA_TYPE)
                .accept(MEDIA_TYPE).content(body), 201);
        assertThat(JsonPath.<Boolean>read(response.getContentAsString(), "$.newsConsent"))
                .as("a request never sets the consent").isFalse();
        return JsonPath.read(response.getContentAsString(), "$.id");
    }

    private String consentUrl(final String id) {
        return BASE + "/" + id + "/news-consent";
    }

    private void grant(final String id, final String user, final String group, final String body, final int status)
            throws Exception {
        call(bearer(put(consentUrl(id)), user, group).contentType(MEDIA_TYPE).accept(MEDIA_TYPE).content(body), status);
    }

    @Test
    void theHandlerGrantsReadsAndWithdrawsTheConsent() throws Exception {
        String id = operative();
        String before = call(bearer(get(consentUrl(id)), alice, "handler").accept(MEDIA_TYPE)
                .header("Accept-Language", "de"), 200).getContentAsString();
        assertThat(JsonPath.<Boolean>read(before, "$.granted")).isFalse();
        assertThat(JsonPath.<String>read(before, "$.presentDeclaration.text")).contains("Ich bin mindestens 16 Jahre alt.");
        grant(id, alice, "handler", CONSENT, 204);
        grant(id, alice, "handler", CONSENT, 204);
        String after = call(bearer(get(consentUrl(id)), alice, "handler").accept(MEDIA_TYPE), 200).getContentAsString();
        assertThat(JsonPath.<Boolean>read(after, "$.granted")).isTrue();
        assertThat(JsonPath.<String>read(after, "$.declaration")).isEqualTo("2026-12-28");
        call(bearer(put(BASE + "/" + id), alice, "handler").contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content("{\"name\":\"Op-" + run + "\",\"newsConsent\":false}"), 200);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM dcis_operative WHERE id = ? AND news_consent_since IS NOT NULL",
                Integer.class, UUID.fromString(id))).as("an update never changes it").isOne();
        call(bearer(delete(consentUrl(id)), alice, "handler"), 204);
        call(bearer(delete(consentUrl(id)), alice, "handler"), 204);
        assertThat(jdbc.queryForList("SELECT data FROM history_entry WHERE owner_id = ? AND legal ORDER BY created",
                String.class, UUID.fromString(id))).containsExactly(
                        "Granted the consent to be named in Core Earth News, declaration 2026-12-28",
                        "Withdrew the consent to be named in Core Earth News");
    }

    @Test
    void aRequestWithoutThePresentConfirmedDeclarationIsRefused() throws Exception {
        String id = operative();
        for (String body : List.of(CONSENT.replace("true", "false"), "{\"language\":\"fr\",\"confirmed\":true}",
                CONSENT.replace("\"fr\"", "\"xx\""))) {
            grant(id, alice, "handler", body, 422);
        }
        MockHttpServletResponse changed = call(bearer(put(consentUrl(id)), alice, "handler").contentType(MEDIA_TYPE)
                .accept(MEDIA_TYPE).content(CONSENT.replace("2026-12-28", "2020-01-01")), 409);
        assertThat(JsonPath.<String>read(changed.getContentAsString(), "$.presentVersion")).isEqualTo("2026-12-28");
        call(bearer(delete(BASE + "/" + id), alice, "handler"), 204);
        grant(id, alice, "handler", CONSENT, 409);
        grant(UUID.randomUUID().toString(), alice, "handler", CONSENT, 404);
        call(bearer(delete(consentUrl(UUID.randomUUID().toString())), alice, "handler"), 404);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM dcis_news_consent_evidence WHERE operative_id = ?",
                Integer.class, UUID.fromString(id))).isZero();
    }

    /** "Only the handler consents, and only the handler and an admin withdraw" and "Who sees ...". */
    @ParameterizedTest
    @CsvSource({"admin, 403, 204, true", "orga, 403, 403, true", "judge, 403, 403, true", "handler, 403, 403, false",
            "commander, 403, 403, false"})
    void theRolesDecide(final String group, final int granted, final int withdrawn, final boolean sees)
            throws Exception {
        String id = operative();
        grant(id, alice, "handler", CONSENT, 204);
        String other = group + "x" + run;
        grant(id, other, group, CONSENT, granted);
        String detail = call(bearer(get(BASE + "/" + id), other, group).accept(MEDIA_TYPE), 200).getContentAsString();
        assertThat(detail.contains("\"newsConsent\":true")).isEqualTo(sees);
        call(bearer(get(consentUrl(id)), other, group).accept(MEDIA_TYPE), sees ? 200 : 403);
        if (withdrawn == 204) {
            call(bearer(delete(consentUrl(id)), other, group), 422);
        }
        call(bearer(delete(consentUrl(id)).queryParam("requestedByHandler", "true"), other, group), withdrawn);
        call(bearer(get(EVIDENCE), other, group).accept(MEDIA_TYPE), "admin".equals(group) ? 200 : 403);
        call(bearer(put(EVIDENCE + "/" + UUID.randomUUID() + "/hold"), other, group),
                "admin".equals(group) ? 404 : 403);
    }

    @Test
    void withoutALoginNothingIsShownOrChanged() throws Exception {
        String id = operative();
        assertThat(call(get(BASE + "/" + id).accept(MEDIA_TYPE), 200).getContentAsString())
                .doesNotContain("newsConsent");
        call(get(consentUrl(id)), 401);
        call(put(consentUrl(id)).contentType(MEDIA_TYPE).content(CONSENT), 401);
        call(delete(consentUrl(id)), 401);
        call(get(EVIDENCE), 401);
    }

    @Test
    void anAdminReadsTheEvidenceAndHoldsItsDeletion() throws Exception {
        String id = operative();
        jdbc.update("UPDATE torg_user_profile SET name = 'SYN Alice' WHERE id = ?::uuid", profileId(alice));
        grant(id, alice, "handler", CONSENT, 204);
        jdbc.update("UPDATE torg_user_profile SET name = 'SYN Renamed' WHERE id = ?::uuid", profileId(alice));
        String page = call(bearer(get(EVIDENCE).queryParam("operative", id), admin, "admin").accept(MEDIA_TYPE), 200)
                .getContentAsString();
        assertThat(JsonPath.<List<String>>read(page, "$.content[*].handlerName")).containsExactly("SYN Alice");
        assertThat(JsonPath.<List<String>>read(page, "$.content[*].language")).containsExactly("fr");
        assertThat(JsonPath.<List<String>>read(page, "$.content[*].profile")).containsExactly(profileId(alice));
        String evidence = JsonPath.<List<String>>read(page, "$.content[*].id").getFirst();
        call(bearer(put(EVIDENCE + "/" + evidence + "/hold"), admin, "admin"), 204);
        jdbc.update("UPDATE dcis_news_consent_evidence SET delete_after = now() - interval '1 day' WHERE id = ?::uuid",
                evidence);
        newsConsentEvidenceDeletionJob.runOnce();
        assertThat(call(bearer(get(EVIDENCE).queryParam("profile", profileId(alice)), admin, "admin")
                .accept(MEDIA_TYPE), 200).getContentAsString()).as("held").contains("heldSince");
        call(bearer(delete(EVIDENCE + "/" + evidence + "/hold"), admin, "admin"), 204);
        newsConsentEvidenceDeletionJob.runOnce();
        assertThat(call(bearer(get(EVIDENCE).queryParam("operative", id), admin, "admin").accept(MEDIA_TYPE), 200)
                .getContentAsString()).contains("\"totalElements\":0");
    }

    /** Somebody edits the operative while its handler closes the account, which ends the consent. */
    @Test
    void theClosingOfTheAccountBesideAChangeOfTheOperativeIsAConflict() throws Exception {
        String id = operative();
        grant(id, alice, "handler", CONSENT, 204);
        MockHttpServletResponse answer = OperativeRace.during(transactions, jdbc, UUID.fromString(id),
                () -> mvc.perform(bearer(post("/api/user-profile/" + profileId(alice) + "/close"), alice, "handler"))
                        .andReturn().getResponse());
        assertThat(answer.getStatus()).as(answer.getContentAsString()).isEqualTo(409);
        assertThat(answer.getContentType()).isEqualTo("application/problem+json");
        assertThat(JsonPath.<String>read(answer.getContentAsString(), "$.title")).isEqualTo("Changed concurrently");
    }

    @Test
    void onlyAnAdminLetsTheConsentsBeSentAgain() throws Exception {
        String id = operative();
        grant(id, alice, "handler", CONSENT, 204);
        jdbc.update("DELETE FROM dcis_news_consent_repeat WHERE operative_id = ?", UUID.fromString(id));
        call(post(EVIDENCE + "/repetition"), 401);
        for (String group : List.of("handler", "orga", "judge", "commander")) {
            call(bearer(post(EVIDENCE + "/repetition"), group + "y" + run, group).accept(MEDIA_TYPE), 403);
        }
        String answer = call(bearer(post(EVIDENCE + "/repetition"), admin, "admin").accept(MEDIA_TYPE), 200)
                .getContentAsString();
        assertThat(JsonPath.<Integer>read(answer, "$.operatives")).isEqualTo(jdbc.queryForObject(
                "SELECT count(*) FROM dcis_operative WHERE news_consent_since IS NOT NULL", Integer.class));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM dcis_news_consent_repeat WHERE operative_id = ?",
                Integer.class, UUID.fromString(id))).isOne();
    }
}
