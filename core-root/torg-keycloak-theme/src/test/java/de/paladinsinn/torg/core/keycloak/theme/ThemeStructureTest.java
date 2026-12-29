/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.keycloak.theme;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks the structure of the Keycloak theme {@code torganized-play} (ADR-063): the manifest that Keycloak reads from
 * a theme jar, the base themes, and the files that the theme references. Keycloak itself renders the theme in the
 * smoke test of the workflow {@code keycloak-theme-image.yml}.
 */
class ThemeStructureTest {
    private static final String THEME = "torganized-play";
    private static final List<String> CONSOLES = List.of("account", "admin");
    private static final Pattern CSS_URL = Pattern.compile("url\\(\"([^\"]+)\"\\)");
    private static final String APACHE_HEADER = "SPDX-License-Identifier: Apache-2.0";

    @Test
    void shouldListTheThemeWithAllItsTypesInTheManifest() throws IOException {
        JsonNode manifest;
        try (InputStream in = resource("/META-INF/keycloak-themes.json").openStream()) {
            manifest = JsonMapper.builder().build().readTree(in);
        }

        assertThat(manifest.path("themes")).hasSize(1);
        JsonNode theme = manifest.path("themes").get(0);
        assertThat(theme.path("name").asString()).isEqualTo(THEME);
        List<String> types = new ArrayList<>();
        theme.path("types").forEach(type -> types.add(type.asString()));
        assertThat(types).containsExactly("login", "email", "account", "admin");
        for (String type : types) {
            assertThat(themeDir().resolve(type).resolve("theme.properties")).isRegularFile();
        }
    }

    @Test
    void shouldExtendKeycloakV2WithTheTorgStylesheetAndNoDarkMode() throws IOException {
        Properties login = properties("login");

        assertThat(login.getProperty("parent")).isEqualTo("keycloak.v2");
        assertThat(login.getProperty("styles").split(" ")).containsExactly("css/styles.css", "css/torg.css");
        assertThat(login.getProperty("darkMode")).isEqualTo("false");
        assertThat(themeDir().resolve("login/resources/css/torg.css")).isRegularFile();
        // css/styles.css comes from keycloak.v2, so the theme MUST NOT shadow it.
        assertThat(themeDir().resolve("login/resources/css/styles.css")).doesNotExist();
    }

    @Test
    void shouldFindEveryImageThatTheStylesheetReferences() throws IOException {
        Path css = themeDir().resolve("login/resources/css/torg.css");
        Matcher matcher = CSS_URL.matcher(Files.readString(css, StandardCharsets.UTF_8));
        List<String> urls = new ArrayList<>();
        while (matcher.find()) {
            urls.add(matcher.group(1));
        }

        assertThat(urls).contains("../img/marble.png", "../img/thunder.png", "../img/paper.png", "../img/torg_logo.webp");
        for (String url : urls) {
            assertThat(css.getParent().resolve(url).normalize()).isRegularFile();
        }
        // The template of keycloak.v2 links img/favicon.ico of the theme.
        assertThat(themeDir().resolve("login/resources/img/favicon.ico")).isRegularFile();
    }

    @Test
    void shouldExtendTheAccountThemeKeycloakV3AndTheAdminThemeKeycloakV2() throws IOException {
        assertThat(properties("account").getProperty("parent")).isEqualTo("keycloak.v3");
        assertThat(properties("admin").getProperty("parent")).isEqualTo("keycloak.v2");
    }

    @Test
    void shouldGiveBothConsolesTheTorgStylesheetTheLogoAndTheFaviconAndNoDarkMode() throws IOException {
        for (String type : CONSOLES) {
            Properties console = properties(type);
            Path resources = themeDir().resolve(type).resolve("resources");

            assertThat(console.getProperty("darkMode")).as(type).isEqualTo("false");
            assertThat(console.getProperty("styles")).as(type).isEqualTo("css/torg-console.css");
            assertThat(resources.resolve(console.getProperty("styles"))).isRegularFile();
            assertThat(resources.resolve(console.getProperty("logo"))).isRegularFile();
            // The base template appends favIcon to the resource URL without a separator.
            assertThat(console.getProperty("favIcon")).as(type).startsWith("/");
            assertThat(resources.resolve(console.getProperty("favIcon").substring(1))).isRegularFile();
        }
    }

    @Test
    void shouldFindEveryImageThatTheConsoleStylesheetReferences() throws IOException {
        for (String type : CONSOLES) {
            Path css = themeDir().resolve(type).resolve("resources/css/torg-console.css");
            List<String> urls = CSS_URL.matcher(Files.readString(css, StandardCharsets.UTF_8)).results()
                    .map(match -> match.group(1)).toList();

            assertThat(urls).as(type).contains("../img/thunder.png", "../img/paper.png");
            for (String url : urls) {
                assertThat(css.getParent().resolve(url).normalize()).isRegularFile();
            }
        }
    }

    @Test
    void shouldUseTheSameStylesheetInBothConsoles() {
        // A theme type serves only its own resources, so each console has a copy.
        assertThat(themeDir().resolve("admin/resources/css/torg-console.css"))
                .hasSameBinaryContentAs(themeDir().resolve("account/resources/css/torg-console.css"));
    }

    @Test
    void shouldExtendTheKeycloakEmailThemeWithAnHtmlAndATextTemplateForEveryMessage() throws IOException {
        assertThat(properties("email").getProperty("parent")).isEqualTo("keycloak");

        Set<String> html = templateNames("email/html");
        Set<String> text = templateNames("email/text");
        assertThat(html).contains("template.ftl", "password-reset.ftl", "email-verification.ftl", "executeActions.ftl");
        html.remove("template.ftl");
        assertThat(text).isEqualTo(html);
    }

    @Test
    void shouldCarryTheLicenceOfKeycloakInEveryEmailTemplate() throws IOException {
        for (String dir : List.of("email/html", "email/text")) {
            for (String name : templateNames(dir)) {
                String content = Files.readString(themeDir().resolve(dir).resolve(name), StandardCharsets.UTF_8);
                assertThat(content).as(dir + "/" + name).contains(APACHE_HEADER).contains("Keycloak 26.6.4");
            }
        }
    }

    @Test
    void shouldWrapEveryHtmlEmailInTheTorgLayout() throws IOException {
        String layout = Files.readString(themeDir().resolve("email/html/template.ftl"), StandardCharsets.UTF_8);

        assertThat(layout).contains("<#macro emailLayout>", "<#nested>", "${realmName}", "#efe7d4");
        // Email clients often block remote images, so the layout loads none.
        assertThat(layout).doesNotContain("<img");
    }

    private static Set<String> templateNames(String dir) throws IOException {
        try (Stream<Path> files = Files.list(themeDir().resolve(dir))) {
            return files.map(file -> file.getFileName().toString())
                    .filter(name -> name.endsWith(".ftl"))
                    .collect(TreeSet::new, Set::add, Set::addAll);
        }
    }

    private static Properties properties(String type) throws IOException {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(themeDir().resolve(type).resolve("theme.properties"))) {
            properties.load(reader);
        }
        return properties;
    }

    private static Path themeDir() {
        try {
            return Path.of(resource("/theme/" + THEME).toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private static URL resource(String name) {
        URL url = ThemeStructureTest.class.getResource(name);
        assertThat(url).as(name).isNotNull();
        return url;
    }
}
