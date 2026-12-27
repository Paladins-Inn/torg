/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Every form of the DCIS names its errors at the fields (concept accessability.adoc, A11Y-16): the entries of the error
 * summary link to the fields, the fields are marked and described by the error text, and the title starts with
 * "Error:". The forms are refused, so the test changes no data.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class RefusedFormsWebIT {
    private static final String HOME = "delphi-council";
    private static final String DEBRIEF_ID = "50000000-0000-4000-8000-000000000001";
    private static final String LONG = "x".repeat(5001);

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserProfileLogin profileLogin;

    private MockMvc mvc;
    private TestUserProfiles.Users users;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        users = new TestUserProfiles.Users(profileLogin);
    }

    static Stream<Arguments> forms() {
        return Stream.of(
                arguments("/operative/new", Map.of("faction", HOME, "name", "", "occupation", "x".repeat(300),
                                "portraitUrl", "no-url"),
                        List.of("f-name", "f-occupation", "f-portrait-url")),
                arguments("/operative/new", Map.of("faction", HOME, "name", "SYN", "xp", "many"), List.of("f-xp")),
                arguments("/missions/new", Map.of("name", "", "start", "", "periodDays", "1", "description", LONG,
                                "successCriteria", LONG, "goodSuccessCriteria", LONG, "outstandingSuccessCriteria",
                                LONG, "driveThruUrl", "no-url", "imageUrl", "no-url"),
                        List.of("f-name", "f-start", "f-factions", "f-description", "f-success", "f-good",
                                "f-outstanding", "f-drivethru", "f-image-url")),
                arguments("/missions/new", Map.of("start", "tomorrow", "periodDays", "1"), List.of("f-start")),
                arguments("/briefings/new", Map.of("mission", "", "date", "", "hour", "25", "minute", "3",
                                "timeZone", "Nowhere/Land", "maxOperatives", "", "reservedPlaces", "many"),
                        List.of("f-mission", "f-date", "f-hour", "f-minute", "f-time-zone", "f-max-operatives",
                                "f-reserved-places")),
                arguments("/briefings/new", Map.of("mission", "30000000-0000-4000-8000-000000000001", "faction", "",
                                "date", "", "maxOperatives", "0", "reservedPlaces", "0"),
                        List.of("f-faction", "f-date", "f-location", "f-max-operatives")),
                arguments("/reports/new", Map.of("shownFor", HOME, "name", "", "date", "", "note", "no-id"),
                        List.of("f-date", "f-note")),
                arguments("/reports/new", Map.of("shownFor", HOME, "name", "", "date", "2026-02-01", "imageUrl",
                        "no-url"), List.of("f-name", "f-image-url")),
                arguments("/notes-to-operatives/new", Map.of("publishDate", "x", "start", "y", "period", "z"),
                        List.of("f-publish", "f-start", "f-period")),
                arguments("/notes-to-operatives/new", Map.of("publishDate", "2026-02-01", "start", "2026-02-01",
                                "period", "P1M", "factions", "NO FACTION", "internalNote", LONG, "imageUrl", "no-url"),
                        List.of("f-name", "f-description", "f-internal", "f-factions", "f-image-url")),
                arguments("/factions/new", Map.of("slug", "", "name", "", "systemName", "x".repeat(300),
                                "description", LONG),
                        List.of("f-slug", "f-name", "f-system-name", "f-description")),
                arguments("/factions/new", Map.of("slug", "syn-refused", "name", "SYN", "cosm", "no-cosm"),
                        List.of("f-cosm")),
                arguments("/history/new", Map.of("earliestStart", "x", "target", "y", "image", "no-image"),
                        List.of("f-earliest-start", "f-target", "f-image-url")),
                arguments("/history/new", Map.of("earliestStart", "", "target", "", "factions", "NO FACTION",
                                "longText", "x".repeat(20_001)),
                        List.of("f-name", "f-short-description", "f-earliest-start", "f-target", "f-long-text",
                                "f-factions")),
                arguments("/debriefs/" + DEBRIEF_ID + "/edit", Map.of("success", "", "description", ""),
                        List.of("f-success", "f-description")),
                arguments("/factions/" + HOME + "/xp", Map.of("balance", "many"), List.of("f-xp-balance")),
                arguments("/factions/" + HOME + "/images", Map.of("logoAlt", "x".repeat(300), "symbolAlt",
                        "x".repeat(300)), List.of("f-logo-alt", "f-symbol-alt")));
    }

    @ParameterizedTest(name = "{0} {2}")
    @MethodSource("forms")
    void aRefusedFormLinksItsErrorsToTheFieldsAndMarksThem(final String path, final Map<String, String> fields,
                                                          final List<String> ids) throws Exception {
        var request = multipart(path).with(users.get("refused-forms").login("ORGA", "ADMIN", "COMMANDER", "HANDLER"))
                .with(csrf());
        fields.forEach(request::param);

        String html = mvc.perform(request).andExpect(status().isUnprocessableContent()).andReturn().getResponse()
                .getContentAsString();

        assertThat(RefusedForms.fields(html)).containsAll(ids);
    }

    static Stream<Arguments> uploads() {
        return Stream.of(arguments("/operative/new", "portraitFile", "f-portrait-file"),
                arguments("/missions/new", "imageFile", "f-image-file"),
                arguments("/reports/new", "imageFile", "f-image-file"),
                arguments("/notes-to-operatives/new", "imageFile", "f-image-file"),
                arguments("/history/new", "imageFile", "f-image-file"),
                arguments("/factions/" + HOME + "/images", "logoFile", "f-logo-file"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("uploads")
    void aRefusedUploadIsNamedAtTheFileInput(final String path, final String input, final String id) throws Exception {
        String html = mvc.perform(multipart(path)
                        .file(new MockMultipartFile(input, "a.png", "image/png",
                                "no image".getBytes(StandardCharsets.UTF_8)))
                        .param("faction", HOME).param("shownFor", HOME)
                        .param("date", "2026-02-01").param("publishDate", "2026-02-01").param("start", "2026-02-01")
                        .param("period", "P1M").param("periodDays", "1")
                        .with(users.get("refused-forms").login("ORGA", "ADMIN", "COMMANDER", "HANDLER"))
                        .with(csrf()))
                .andExpect(status().isUnprocessableContent()).andReturn().getResponse().getContentAsString();

        assertThat(RefusedForms.fields(html)).contains(id);
    }

    @Test
    void aFormThatIsNotRefusedMarksNothing() throws Exception {
        String html = mvc.perform(get("/history/new").with(users.get("refused-forms").login("ORGA")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(html).doesNotContain("dcis-error-summary", "<title>Error:")
                .contains("<span class=\"dcis-required\" aria-hidden=\"true\">(required)</span>",
                        "aria-describedby=\"f-target-hint\"");
    }
}
