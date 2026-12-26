/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.TestImages;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestUserProfiles;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import de.paladinsinn.torg.dcis.application.port.in.FactionCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.domain.model.Faction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The image form of a faction and the brand (ADR-042, ADR-043): upload, alternative text, preview, the favicon rule,
 * the refused import URL, removal, the rights of {@code ORGA} and {@code ADMIN}, and the logo and favicon of the
 * selected faction with the cosm logo as fallback. No test contacts another server. Every faction a test creates is
 * deleted again. All data is synthetic.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class FactionImageWebIT {
    private static final String LIST = "/factions";
    private static final OperativeCaller ORGA = new OperativeCaller("orga", Set.of("ORGA"));

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private FactionCommand factions;
    @Autowired
    private FactionQuery factionQuery;
    @Autowired
    private UserProfileLogin profileLogin;

    private MockMvc mvc;
    private final List<String> created = new ArrayList<>();
    private TestUserProfiles.Users users;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        users = new TestUserProfiles.Users(profileLogin);
    }

    @AfterEach
    void deleteCreatedFactions() {
        for (String slug : created) {
            try {
                factions.deleteBySlug(slug, ORGA);
            } catch (FactionNotFoundException alreadyDeleted) {
                // the test deleted it itself
            }
        }
    }

    private RequestPostProcessor login(final String name, final String... roles) {
        return users.get("faction-images-" + name).login(roles);
    }

    private String persist() {
        String slug = "test-" + UUID.randomUUID().toString().substring(0, 8);
        created.add(slug);
        factions.create(Faction.builder().slug(slug).name("Invented Order").cosm("living-land").build(), ORGA);
        return slug;
    }

    @Test
    void orgaUploadsTheImagesAndTheBrandOfTheSelectedFactionShowsThem() throws Exception {
        String slug = persist();
        mvc.perform(get(LIST + "/" + slug + "/images").with(login("orga", "ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("enctype=\"multipart/form-data\"")))
                .andExpect(content().string(containsString("accept=\"image/png\" aria-describedby=\"f-favicon-help\"")))
                .andExpect(content().string(containsString("name=\"logoAlt\"")))
                .andExpect(content().string(containsString("Symbol image")));

        mvc.perform(multipart(LIST + "/" + slug + "/images").with(login("orga", "ORGA")).with(csrf())
                        .file(new MockMultipartFile("logoFile", "logo.png", "image/png",
                                TestImages.png(48, 16)))
                        .file(new MockMultipartFile("faviconFile", "icon.png", "image/png",
                                TestImages.png(32, 32)))
                        .param("logoAlt", "SYN logo text").param("historyEntry", "SYN images"))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl(LIST + "/" + slug));
        Faction stored = factionQuery.findBySlug(slug).orElseThrow();
        assertThat(stored.getLogo().alt()).isEqualTo("SYN logo text");
        assertThat(stored.getLogo().sourceUrl()).isNull();
        String logo = "/images/" + stored.getLogo().imageId();
        String favicon = "/images/" + stored.getFavicon().imageId();

        mvc.perform(get(LIST + "/" + slug).with(login("orga", "ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("src=\"" + logo + "\" alt=\"SYN logo text\"")))
                .andExpect(content().string(containsString("href=\"/factions/" + slug + "/images\"")));
        mvc.perform(get(logo)).andExpect(status().isOk());

        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/faction").session(session).param("faction", slug)).andExpect(status().isSeeOther());
        mvc.perform(get(LIST).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<link rel=\"icon\" type=\"image/png\" href=\"" + favicon
                        + "\">")))
                .andExpect(content().string(containsString("src=\"" + logo + "\" alt=\"\"")))
                .andExpect(content().string(not(containsString("cosm_living_land.webp\" alt"))));

        // Removing the logo brings the cosm logo back; the favicon stays.
        mvc.perform(multipart(LIST + "/" + slug + "/images").with(login("orga", "ORGA")).with(csrf())
                        .param("logoRemove", "true"))
                .andExpect(status().isSeeOther());
        mvc.perform(get(LIST).session(session))
                .andExpect(content().string(containsString("src=\"/themes/dcis/icons/cosm_living_land.webp\" alt=\"\"")))
                .andExpect(content().string(containsString("href=\"" + favicon + "\"")));
        mvc.perform(get(logo)).andExpect(status().isNotFound());
    }

    @Test
    void aWideFaviconAndAnImportFromAPrivateAddressAreShownAsErrorsAtTheirImage() throws Exception {
        String faction = persist();
        String id = factionQuery.findBySlug(faction).orElseThrow().getId().toString();

        mvc.perform(multipart(LIST + "/" + id + "/images").with(login("admin", "ADMIN")).with(csrf())
                        .file(new MockMultipartFile("faviconFile", "icon.png", "image/png",
                                TestImages.png(48, 16)))
                        .param("symbolUrl", "https://10.0.0.1/symbol.png").param("symbolAlt", "SYN kept"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("must be a square PNG image")))
                .andExpect(content().string(containsString("is no https URL of a public server")))
                .andExpect(content().string(containsString("value=\"https://10.0.0.1/symbol.png\"")))
                .andExpect(content().string(containsString("value=\"SYN kept\"")));
        assertThat(factionQuery.findBySlug(faction).orElseThrow().getFavicon()).isNull();

        mvc.perform(get(LIST + "/" + id + "/images").with(login("admin", "ADMIN"))).andExpect(status().isOk());
    }

    @Test
    void onlyOrgaAndAdminOpenTheImageForm() throws Exception {
        String slug = persist();

        mvc.perform(get(LIST + "/" + slug + "/images").with(login("player", "PLAYER")))
                .andExpect(status().isForbidden());
        mvc.perform(multipart(LIST + "/" + slug + "/images").with(login("player", "PLAYER")).with(csrf())
                        .param("logoRemove", "true"))
                .andExpect(status().isForbidden());
        assertThat(mvc.perform(get(LIST + "/" + slug + "/images")).andReturn().getResponse().getStatus())
                .isNotEqualTo(200);
        mvc.perform(get(LIST + "/" + slug).with(login("player", "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/images\""))));
        mvc.perform(get(LIST + "/unknown-" + UUID.randomUUID().toString().substring(0, 8) + "/images")
                .with(login("orga", "ORGA"))).andExpect(status().is3xxRedirection());
    }
}
