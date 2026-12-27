/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.CenNewsData;
import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import de.paladinsinn.torg.cen.security.CenSecurityConfig;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.RequestDispatcher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The answer to a refused request in the frame of CEN (ADR-065): the filter chain forwards every refused request of a
 * signed-in user to one page with the status 403, before a page looks for its object. {@code ProfileUiIT} opens the
 * page in the browser. All data is synthetic.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AccessDeniedIT {
    private static final String MISSING = "00000000-0000-4000-8000-00000000dead";

    @Autowired
    private WebApplicationContext context;

    private MockMvc secured;
    /** The application behind the filter chain, where the forward arrives. */
    private MockMvc forwarded;

    @BeforeEach
    void setUp() {
        secured = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        forwarded = MockMvcBuilders.webAppContextSetup(context).build();
    }

    private String page(final String refused, final String language, final String faction) throws Exception {
        var request = get(CenSecurityConfig.ACCESS_DENIED).header("Accept-Language", language);
        if (refused != null) {
            request.requestAttr(RequestDispatcher.FORWARD_REQUEST_URI, refused);
        }
        if (faction != null) {
            request.param("faction", faction);
        }
        return forwarded.perform(request).andReturn().getResponse().getContentAsString();
    }

    private static String main(final String html) {
        return html.substring(html.indexOf("<main"), html.indexOf("</main>"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/editor", "/editor/articles/" + MISSING, "/admin/system-information",
        "/admin/unknown", "/user-profile/" + MISSING, "/unknown", CenSecurityConfig.ACCESS_DENIED})
    void aRefusedRequestOfASignedInUserGoesToThePageWithTheStatus403(final String path) throws Exception {
        secured.perform(get(path).with(user("syn-reader").roles("READER"))).andExpect(status().isForbidden())
                .andExpect(forwardedUrl(CenSecurityConfig.ACCESS_DENIED));
        secured.perform(post(path).with(user("syn-reader").roles("READER")).with(csrf()))
                .andExpect(status().isForbidden()).andExpect(forwardedUrl(CenSecurityConfig.ACCESS_DENIED));
        secured.perform(post(path)).andExpect(status().isForbidden())
                .andExpect(forwardedUrl(CenSecurityConfig.ACCESS_DENIED));
    }

    @Test
    void aReaderWithoutASignInDoesNotReachThePageDirectly() throws Exception {
        secured.perform(get(CenSecurityConfig.ACCESS_DENIED)).andExpect(status().isForbidden())
                .andExpect(forwardedUrl(null));
    }

    @ParameterizedTest
    @CsvSource({"/access-denied, FORWARD, 200", "/access-denied, ERROR, 403", "/editor, FORWARD, 403",
        "/unknown, FORWARD, 403"})
    void onlyTheForwardToThePagePassesTheFilterChain(final String path, final DispatcherType dispatcher,
                                                     final int expected) throws Exception {
        secured.perform(get(path).with(user("syn-reader").roles("READER")).with(request -> {
            request.setDispatcherType(dispatcher);
            return request;
        })).andExpect(status().is(expected));
    }

    @Test
    void aUserWithARoleButWithoutAProfileGetsNoLinkToAProfile() throws Exception {
        String html = secured.perform(get(CenSecurityConfig.ACCESS_DENIED).header("Accept-Language", "en-GB")
                .with(user("syn-editor").roles("EDITOR")).with(request -> {
                    request.setDispatcherType(DispatcherType.FORWARD);
                    return request;
                })).andReturn().getResponse().getContentAsString();

        assertThat(html).contains("Work list");
        assertThat(main(html)).contains("Back to the news").doesNotContain("Open your profile");
    }

    @Test
    void thePageIsTheSameForAnExistingAndAMissingObject() throws Exception {
        String existing = main(page("/editor/articles/" + CenNewsData.LEAD, "en-GB", null));

        assertThat(existing).isEqualTo(main(page("/editor/articles/" + MISSING, "en-GB", null)))
                .contains("<h1 class=\"cen-page-title\">No access</h1>", "your account does not have the role",
                        "An administrator of Core Earth News grants the roles.",
                        "href=\"/?faction=delphi-council\">Back to the news")
                .doesNotContain("Open your profile", CenNewsData.LEAD.toString(), MISSING);
    }

    @ParameterizedTest
    @CsvSource({"en, No access", "de, Kein Zugriff", "fr, Accès refusé", "es, Sin acceso"})
    void thePageSpeaksTheLanguageOfTheUserAndKeepsTheRefusedAddress(final String language, final String title)
            throws Exception {
        String html = page("/editor", language, CenNewsData.FACTION);

        assertThat(html).contains("<html lang=\"" + language, "<title>" + title + " - ",
                "cen-faction-" + CenNewsData.FACTION,
                "href=\"/editor?faction=" + CenNewsData.FACTION + "&amp;lang=es\"");
        assertThat(page(null, language, null)).contains("href=\"/?lang=es\"");
    }

    @Test
    void theLanguageBarOfARefusedFormLeadsToTheMainPage() throws Exception {
        String html = forwarded.perform(post(CenSecurityConfig.ACCESS_DENIED)
                .requestAttr(RequestDispatcher.FORWARD_REQUEST_URI, "/editor/articles")).andReturn().getResponse()
                .getContentAsString();

        assertThat(html).contains("href=\"/?lang=de\"").doesNotContain("href=\"/editor/articles");
    }
}
