/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.i18n.consent;

import de.paladinsinn.torg.core.i18n.TorgI18nAutoConfiguration;
import gg.jte.CodeResolver;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import gg.jte.resolve.DirectoryCodeResolver;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.FixedLocaleResolver;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** The address of the cookie settings and the dialog of a page (ADR-067). */
class CookieConsentWebTest {
    private static final CodeResolver TEMPLATES =
            new DirectoryCodeResolver(Path.of("src", "main", "resources", "torg-jte"));
    private static final TemplateEngine ENGINE = TemplateEngine.create(TEMPLATES,
            Path.of("target", "jte-test-consent"), ContentType.Html);

    private final WebApplicationContextRunner web = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(TorgI18nAutoConfiguration.class, WebMvcAutoConfiguration.class))
            .withUserConfiguration(Pages.class);

    @Configuration(proxyBeanMethods = false)
    static class Pages {
        @Bean
        PageController pageController() {
            return new PageController();
        }
    }

    @RestController
    static class PageController {
        @RequestMapping({"/page", "/articles/imprint", "/images/pic"})
        String page() {
            return dialog() + "|" + CookieConsentView.settingsUrl();
        }
    }

    static String dialog() {
        var output = new StringOutput();
        ENGINE.render("torg/cookies/notice.jte", Map.of("text", CookieTexts.forLocale(Locale.UK)), output);
        return output.toString().strip();
    }

    private void run(final Requests requests) {
        web.run(context -> requests.send(MockMvcBuilders.webAppContextSetup((WebApplicationContext) context).build()));
    }

    private static MockHttpServletResponse send(final MockMvc mvc, final MockHttpServletRequestBuilder request)
            throws Exception {
        var result = mvc.perform(request).andReturn();
        assertThat(result.getRequest().getSession(false)).as("no session").isNull();
        return result.getResponse();
    }

    private static MockHttpServletRequestBuilder choose(final String choice) {
        return post("/torg/cookies").param("choice", choice).param("returnTo", "/page?a=1&cookie-settings");
    }

    @Test
    void outsideAPageNothingIsShown() {
        assertThat(dialog()).isBlank();
        assertThat(CookieConsentView.settingsUrl()).isEqualTo("/torg/cookies");
    }

    @Test
    void aPageWithoutDecisionIsLocked() {
        run(mvc -> assertThat(send(mvc, get("/page?a=1")).getContentAsString())
                .contains("closedby=\"none\"", "data-closable=\"false\"", "Only necessary",
                        "|/torg/cookies")
                .doesNotContain("data-torg-cookies-close", " checked", "/page"));
    }

    @Test
    void aDecisionClosesTheDialogUntilTheLinkOpensItAgain() {
        run(mvc -> {
            var decided = new Cookie("TORG_CONSENT", "1.tz");
            assertThat(send(mvc, get("/page").cookie(decided)).getContentAsString()).doesNotContain("<dialog");
            assertThat(send(mvc, get("/page?cookie-settings=open").cookie(decided)).getContentAsString())
                    .contains("data-closable=\"true\"", "href=\"/page\" data-torg-cookies-close")
                    .containsOnlyOnce(" checked");
        });
    }

    @Test
    void theLegalTextsStayReadable() {
        run(mvc -> {
            assertThat(send(mvc, get("/articles/imprint")).getContentAsString()).doesNotContain("<dialog");
            assertThat(send(mvc, get("/articles/imprint?cookie-settings=open")).getContentAsString())
                    .contains("data-closable=\"true\"");
        });
    }

    @Test
    void aPageWithoutAddressReturnsToTheHomePage() {
        run(mvc -> {
            var decided = new Cookie("TORG_CONSENT", "1");
            assertThat(send(mvc, post("/page?cookie-settings=open").cookie(decided)).getContentAsString())
                    .contains("href=\"/\" data-torg-cookies-close");
            assertThat(send(mvc, get("/page?cookie-settings=open").cookie(decided).with(request -> {
                request.setDispatcherType(jakarta.servlet.DispatcherType.ERROR);
                return request;
            })).getContentAsString()).contains("href=\"/\" data-torg-cookies-close");
        });
    }

    @Test
    void excludedPathsHaveNoDialog() {
        run(mvc -> assertThat(send(mvc, get("/images/pic")).getContentAsString()).isEqualTo("|/torg/cookies"));
    }

    @Test
    void onlyNecessaryRemovesTheTimeZoneAndShortensTheLanguage() {
        run(mvc -> {
            var response = send(mvc, choose("necessary").cookie(new Cookie("TORG_LANG", "de")));
            assertThat(response.getStatus()).isEqualTo(303);
            assertThat(response.getHeader(HttpHeaders.LOCATION)).isEqualTo("/page?a=1");
            var cookies = response.getHeaders(HttpHeaders.SET_COOKIE);
            assertThat(cookies).hasSize(3);
            assertThat(cookies.get(0)).startsWith("TORG_CONSENT=1;")
                    .contains("Path=/", "Max-Age=31536000", "SameSite=Lax").doesNotContain("HttpOnly", "Secure");
            assertThat(cookies.get(1)).startsWith("TORG_TZ=;").contains("Max-Age=0");
            assertThat(cookies.get(2)).startsWith("TORG_LANG=de;").doesNotContain("Max-Age");
        });
    }

    @Test
    void allLetsTheLanguageLast() {
        run(mvc -> {
            var cookies = send(mvc, choose("all").secure(true).cookie(new Cookie("TORG_LANG", "de")))
                    .getHeaders(HttpHeaders.SET_COOKIE);
            assertThat(cookies).hasSize(2);
            assertThat(cookies.get(0)).startsWith("TORG_CONSENT=1.lang.tz;").contains("Secure");
            assertThat(cookies.get(1)).startsWith("TORG_LANG=de;").contains("Max-Age=31536000");
        });
    }

    @Test
    void aSelectionStoresEachSwitchAndTheContextPath() {
        run(mvc -> {
            assertThat(send(mvc, choose("selection").param("language", "true")).getHeader(HttpHeaders.SET_COOKIE))
                    .startsWith("TORG_CONSENT=1.lang;");
            var response = send(mvc, post("/app/torg/cookies").contextPath("/app").param("choice", "selection")
                    .param("time-zone", "true").param("returnTo", "//evil.example"));
            assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).startsWith("TORG_CONSENT=1.tz;")
                    .contains("Path=/app;");
            assertThat(response.getHeader(HttpHeaders.LOCATION)).isEqualTo("/app/");
        });
    }

    @Test
    void otherSitesAndUnknownChoicesChangeNothing() {
        run(mvc -> {
            var foreign = send(mvc, choose("all").header("Sec-Fetch-Site", "cross-site"));
            assertThat(foreign.getStatus()).isEqualTo(403);
            assertThat(foreign.getHeader(HttpHeaders.SET_COOKIE)).isNull();
            var unknown = send(mvc, choose("other").header("Sec-Fetch-Site", "same-origin"));
            assertThat(unknown.getStatus()).isEqualTo(400);
            assertThat(unknown.getHeader(HttpHeaders.SET_COOKIE)).isNull();
        });
    }

    @Test
    void theLinkOpensTheDialogOrThePageOfTheUser() {
        run(mvc -> {
            assertThat(send(mvc, get("/torg/cookies")).getHeader(HttpHeaders.LOCATION))
                    .isEqualTo("/?cookie-settings=open");
            assertThat(send(mvc, get("/torg/cookies").param("returnTo", "/page?a=1"))
                    .getHeader(HttpHeaders.LOCATION)).isEqualTo("/page?a=1&cookie-settings=open");
        });
        web.withBean(CookieSettingsPage.class, () -> request -> Optional.of("/profile"))
                .run(context -> assertThat(send(MockMvcBuilders.webAppContextSetup((WebApplicationContext) context)
                        .build(), get("/torg/cookies")).getHeader(HttpHeaders.LOCATION)).isEqualTo("/profile"));
    }

    @Test
    void theChoiceReturnsToTheReferrer() {
        run(mvc -> {
            assertThat(send(mvc, post("/torg/cookies").param("choice", "all")
                    .header(HttpHeaders.REFERER, "https://torg.test/page?lang=de&a=1"))
                    .getHeader(HttpHeaders.LOCATION)).isEqualTo("/page?lang=de&a=1");
            assertThat(send(mvc, post("/torg/cookies").param("choice", "all"))
                    .getHeader(HttpHeaders.LOCATION)).isEqualTo("/");
            assertThat(send(mvc, get("/torg/cookies").header(HttpHeaders.REFERER, "https://torg.test/page"))
                    .getHeader(HttpHeaders.LOCATION)).isEqualTo("/page?cookie-settings=open");
        });
    }

    @Test
    void theLanguageOfAForeignLinkIsNotRememberedByTheRedirectOfTheChoice() {
        run(mvc -> {
            var foreign = post("/torg/cookies").param("choice", "necessary").param("returnTo", "/page?a=lang&lang=de&hl=fr");
            assertThat(send(mvc, foreign).getHeader(HttpHeaders.LOCATION))
                    .isEqualTo("/page?a=lang&page-lang=de&page-lang=fr");
            assertThat(send(mvc, foreign.cookie(new Cookie("TORG_LANG", "de"))).getHeader(HttpHeaders.LOCATION))
                    .isEqualTo("/page?a=lang&lang=de&hl=fr");
        });
    }

    @Test
    void theSettingsAreAFragmentForThePageOfTheUser() {
        web.run(context -> {
            var model = MockMvcBuilders.webAppContextSetup((WebApplicationContext) context).build()
                    .perform(get("/torg/cookies/settings").param("returnTo", "/profile?tab=cookies")
                            .cookie(new Cookie("TORG_CONSENT", "1.lang")).header("Accept-Language", "de"))
                    .andReturn().getModelAndView();
            assertThat(model.getViewName()).isEqualTo("torg/cookies/settings");
            var output = new StringOutput();
            ENGINE.render(model.getViewName() + ".jte", model.getModel(), output);
            assertThat(output.toString()).contains("value=\"/profile?tab=cookies\"", "Nur notwendige",
                    "id=\"torg-cookies-page-language\"").containsOnlyOnce(" checked").doesNotContain("<dialog");
        });
    }

    @Test
    void aForeignLocaleResolverKeepsItsLanguage() {
        web.withBean("localeResolver", LocaleResolver.class, () -> new FixedLocaleResolver(Locale.FRENCH))
                .run(context -> assertThat(send(MockMvcBuilders.webAppContextSetup((WebApplicationContext) context)
                        .build(), choose("all").cookie(new Cookie("TORG_LANG", "de")))
                        .getHeaders(HttpHeaders.SET_COOKIE)).hasSize(1));
    }

    @FunctionalInterface
    interface Requests {
        void send(MockMvc mvc) throws Exception;
    }
}
